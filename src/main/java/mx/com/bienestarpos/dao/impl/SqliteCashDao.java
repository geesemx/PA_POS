package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.CashDao;
import mx.com.bienestarpos.model.CashMovement;
import mx.com.bienestarpos.model.CashMovementType;
import mx.com.bienestarpos.model.CashSession;
import mx.com.bienestarpos.model.CashSalesSummary;
import mx.com.bienestarpos.model.CashXReport;
import mx.com.bienestarpos.model.CashCountLine;
import mx.com.bienestarpos.model.CashZReport;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class SqliteCashDao implements CashDao {
    @Override
    public CashSession openSession(long userId, String terminalCode, BigDecimal openingFund,
            String notes, LocalDateTime openedAt) {
        return openSession(userId, terminalCode, openingFund, notes, openedAt, List.of());
    }

    @Override
    public CashSession openSession(long userId, String terminalCode, BigDecimal openingFund,
            String notes, LocalDateTime openedAt, List<CashCountLine> openingCountLines) {
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                verifyActiveUser(c, userId);
                if (findOpenSession(c, terminalCode).isPresent())
                    throw new IllegalStateException("Ya existe un turno abierto en esta caja.");
                String folio = "CAJ-" + openedAt.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-"
                        + UUID.randomUUID().toString().substring(0, 6).toUpperCase(java.util.Locale.ROOT);
                long id;
                try (var s = c.prepareStatement(
                        "INSERT INTO cash_session(folio,terminal_code,opened_by,opened_at,opening_fund,opening_notes,status) VALUES(?,?,?,?,?,?,'OPEN')")) {
                    s.setString(1, folio);
                    s.setString(2, terminalCode);
                    s.setLong(3, userId);
                    s.setString(4, openedAt.toString());
                    s.setBigDecimal(5, openingFund);
                    s.setString(6, notes);
                    if (s.executeUpdate() != 1)
                        throw new SQLException("No se pudo abrir el turno.");
                }
                id = lastId(c);
                BigDecimal openingCountTotal = BigDecimal.ZERO.setScale(2);
                java.util.Set<String> openingCodes = new java.util.HashSet<>();
                if (openingCountLines != null)
                    for (CashCountLine line : openingCountLines) {
                        if (line == null || line.quantity() < 0 || line.value() == null || line.value().signum() <= 0)
                            throw new IllegalArgumentException(
                                    "El desglose de apertura contiene una denominación inválida.");
                        if (line.denominationCode() == null || line.denominationCode().isBlank() || line.label() == null
                                || line.label().isBlank() || !openingCodes.add(line.denominationCode()))
                            throw new IllegalArgumentException(
                                    "El desglose de apertura contiene códigos duplicados o descripciones vacías.");
                        openingCountTotal = openingCountTotal.add(line.subtotal());
                        try (var count = c.prepareStatement(
                                "INSERT INTO cash_opening_count_detail(session_id,denomination_code,denomination_label,denomination_value,quantity,subtotal) VALUES(?,?,?,?,?,?)")) {
                            count.setLong(1, id);
                            count.setString(2, line.denominationCode());
                            count.setString(3, line.label());
                            count.setBigDecimal(4, line.value());
                            count.setInt(5, line.quantity());
                            count.setBigDecimal(6, line.subtotal());
                            count.executeUpdate();
                        }
                    }
                if (openingCountLines != null && !openingCountLines.isEmpty()
                        && openingCountTotal.compareTo(openingFund) != 0)
                    throw new IllegalArgumentException(
                            "La suma de denominaciones no coincide con el fondo de apertura.");
                insertMovement(c, id, userId, CashMovementType.OPENING, openingFund, openedAt,
                        "Fondo inicial", "", folio, notes, true);
                String countAudit = openingCodes.isEmpty() ? ""
                        : "; desglose=" + String.join(",", openingCountLines.stream()
                                .map(line -> line.denominationCode() + "x" + line.quantity()).toList());
                insertAudit(c, id, userId, "OPEN", "cash_session", id, openedAt,
                        "Apertura de caja " + folio + "; fondo=" + openingFund.toPlainString() + countAudit);
                c.commit();
                return loadSession(c, id);
            } catch (SQLException | RuntimeException e) {
                rollback(c, e);
                throw e;
            }
        } catch (SQLException e) {
            throw failure("abrir turno de caja", e);
        }
    }

    @Override
    public Optional<CashSession> findOpenSession(String terminalCode) {
        try (var c = DatabaseConnection.getConnection()) {
            return findOpenSession(c, terminalCode);
        } catch (SQLException e) {
            throw failure("consultar turno abierto", e);
        }
    }

    @Override
    public Optional<CashSession> findSession(long sessionId) {
        try (var c = DatabaseConnection.getConnection();
                var s = c.prepareStatement("SELECT id FROM cash_session WHERE id=?")) {
            s.setLong(1, sessionId);
            try (var r = s.executeQuery()) {
                return r.next() ? Optional.of(loadSession(c, sessionId)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw failure("consultar turno", e);
        }
    }

    @Override
    public CashMovement recordMovement(long sessionId, long userId, CashMovementType type,
            BigDecimal amount, String concept, String expenseCategory, String reference, String notes,
            boolean expensePaidCash,
            LocalDateTime occurredAt) {
        if (type == CashMovementType.OPENING || type == CashMovementType.SALE || type == CashMovementType.REFUND)
            throw new IllegalArgumentException("Este tipo de movimiento se registra desde su operación de origen.");
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                verifyActiveUser(c, userId);
                requireOpen(c, sessionId);
                if (type == CashMovementType.CASH_OUT || (type == CashMovementType.EXPENSE && expensePaidCash)) {
                    BigDecimal available = availableCash(c, sessionId);
                    if (amount.compareTo(available) > 0)
                        throw new IllegalArgumentException("El importe supera el efectivo disponible en caja.");
                }
                long id = insertMovement(c, sessionId, userId, type, amount, occurredAt, concept, expenseCategory,
                        reference, notes, expensePaidCash);
                insertAudit(c, sessionId, userId, type.name(), "cash_movement", id, occurredAt,
                        "Movimiento " + type + "; importe=" + amount.toPlainString() + "; concepto=" + concept);
                c.commit();
                return loadMovement(c, id);
            } catch (SQLException | RuntimeException e) {
                rollback(c, e);
                throw e;
            }
        } catch (SQLException e) {
            throw failure("registrar movimiento de caja", e);
        }
    }

    @Override
    public List<CashMovement> findMovements(long sessionId) {
        try (var c = DatabaseConnection.getConnection();
                var s = c.prepareStatement("SELECT id FROM cash_movement WHERE session_id=? ORDER BY occurred_at,id")) {
            s.setLong(1, sessionId);
            List<CashMovement> result = new ArrayList<>();
            try (var rs = s.executeQuery()) {
                while (rs.next())
                    result.add(loadMovement(c, rs.getLong(1)));
            }
            return List.copyOf(result);
        } catch (SQLException e) {
            throw failure("consultar movimientos de caja", e);
        }
    }

    @Override
    public CashSalesSummary findSalesSummary(long sessionId) {
        String sql = "SELECT COUNT(*) sale_count,COALESCE(SUM(s.total),0) total_sales,COALESCE(SUM(p.cash_amount),0) cash_sales,COALESCE(SUM(p.card_amount),0) card_sales,COALESCE(SUM(p.transfer_amount),0) transfer_sales,COALESCE(SUM(s.discount_total),0) discounts FROM sale s JOIN sale_payment p ON p.sale_id=s.id WHERE s.cash_session_id=? AND s.status='COMPLETED'";
        try (var c = DatabaseConnection.getConnection(); var s = c.prepareStatement(sql)) {
            s.setLong(1, sessionId);
            try (var r = s.executeQuery()) {
                r.next();
                return new CashSalesSummary(r.getLong("sale_count"), decimal(r, "total_sales"),
                        decimal(r, "cash_sales"), decimal(r, "card_sales"), decimal(r, "transfer_sales"),
                        decimal(r, "discounts"));
            }
        } catch (SQLException e) {
            throw failure("consultar ventas del turno", e);
        }
    }

    @Override
    public CashXReport createXReport(long sessionId, long userId, LocalDateTime at, String snapshotJson) {
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                verifyActiveUser(c, userId);
                requireOpen(c, sessionId);
                String folio = "CX-" + at.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-"
                        + UUID.randomUUID().toString().substring(0, 6).toUpperCase(java.util.Locale.ROOT);
                try (var s = c.prepareStatement(
                        "INSERT INTO cash_x_report(folio,session_id,user_id,created_at,snapshot_json) VALUES(?,?,?,?,?)")) {
                    s.setString(1, folio);
                    s.setLong(2, sessionId);
                    s.setLong(3, userId);
                    s.setString(4, at.toString());
                    s.setString(5, snapshotJson);
                    s.executeUpdate();
                }
                long id = lastId(c);
                insertAudit(c, sessionId, userId, "CUT_X", "cash_x_report", id, at,
                        "Corte X " + folio + " guardado sin cerrar el turno.");
                c.commit();
                return new CashXReport(id, folio, sessionId, userId, at, snapshotJson);
            } catch (SQLException | RuntimeException e) {
                rollback(c, e);
                throw e;
            }
        } catch (SQLException e) {
            throw failure("guardar corte X", e);
        }
    }

    @Override
    public List<CashXReport> findXReports(long sessionId) {
        try (var c = DatabaseConnection.getConnection();
                var s = c.prepareStatement(
                        "SELECT * FROM cash_x_report WHERE session_id=? ORDER BY created_at DESC,id DESC")) {
            s.setLong(1, sessionId);
            try (var r = s.executeQuery()) {
                List<CashXReport> rows = new ArrayList<>();
                while (r.next())
                    rows.add(new CashXReport(r.getLong("id"), r.getString("folio"), r.getLong("session_id"),
                            r.getLong("user_id"), date(r.getString("created_at")), r.getString("snapshot_json")));
                return List.copyOf(rows);
            }
        } catch (SQLException e) {
            throw failure("consultar cortes X", e);
        }
    }

    @Override
    public List<CashXReport> findXReportsForUser(Long userId) {
        String sql = "SELECT x.* FROM cash_x_report x WHERE (? IS NULL OR x.user_id=?) ORDER BY x.created_at DESC,x.id DESC";
        try (var c = DatabaseConnection.getConnection(); var s = c.prepareStatement(sql)) {
            if (userId == null) {
                s.setNull(1, java.sql.Types.INTEGER);
                s.setNull(2, java.sql.Types.INTEGER);
            } else {
                s.setLong(1, userId);
                s.setLong(2, userId);
            }
            try (var r = s.executeQuery()) {
                List<CashXReport> rows = new ArrayList<>();
                while (r.next())
                    rows.add(new CashXReport(r.getLong("id"), r.getString("folio"), r.getLong("session_id"),
                            r.getLong("user_id"), date(r.getString("created_at")), r.getString("snapshot_json")));
                return List.copyOf(rows);
            }
        } catch (SQLException e) {
            throw failure("consultar historial de cortes X", e);
        }
    }

    @Override
    public CashZReport closeZ(long sessionId, long userId, LocalDateTime at, BigDecimal expectedCash,
            long expectedMovementCount,
            BigDecimal countedCash, String notes, List<CashCountLine> lines, String snapshotJson) {
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                verifyActiveUser(c, userId);
                requireOpen(c, sessionId);
                long movementCount;
                try (var s = c.prepareStatement("SELECT COUNT(*) FROM cash_movement WHERE session_id=?")) {
                    s.setLong(1, sessionId);
                    try (var r = s.executeQuery()) {
                        r.next();
                        movementCount = r.getLong(1);
                    }
                }
                if (movementCount != expectedMovementCount)
                    throw new IllegalStateException(
                            "La caja cambió durante el arqueo. Actualiza el estado y vuelve a contar.");
                BigDecimal computedExpected = expectedCash(c, sessionId);
                if (computedExpected.compareTo(expectedCash) != 0)
                    throw new IllegalStateException(
                            "El efectivo esperado cambió durante el arqueo. Vuelve a revisar el corte.");
                BigDecimal difference = countedCash.subtract(computedExpected).setScale(2);
                String folio = "CZ-" + at.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-"
                        + UUID.randomUUID().toString().substring(0, 6).toUpperCase(java.util.Locale.ROOT);
                try (var s = c.prepareStatement(
                        "INSERT INTO cash_z_report(folio,session_id,user_id,created_at,expected_cash,counted_cash,difference,snapshot_json,closing_notes) VALUES(?,?,?,?,?,?,?,?,?)")) {
                    s.setString(1, folio);
                    s.setLong(2, sessionId);
                    s.setLong(3, userId);
                    s.setString(4, at.toString());
                    s.setBigDecimal(5, computedExpected);
                    s.setBigDecimal(6, countedCash);
                    s.setBigDecimal(7, difference);
                    s.setString(8, snapshotJson);
                    s.setString(9, notes);
                    s.executeUpdate();
                }
                long reportId = lastId(c);
                for (CashCountLine line : lines)
                    try (var s = c.prepareStatement(
                            "INSERT INTO cash_count_detail(z_report_id,denomination_code,denomination_label,denomination_value,quantity,subtotal) VALUES(?,?,?,?,?,?)")) {
                        s.setLong(1, reportId);
                        s.setString(2, line.denominationCode());
                        s.setString(3, line.label());
                        s.setBigDecimal(4, line.value());
                        s.setInt(5, line.quantity());
                        s.setBigDecimal(6, line.subtotal());
                        s.executeUpdate();
                    }
                try (var s = c.prepareStatement(
                        "UPDATE cash_session SET status='CLOSED',closed_by=?,closed_at=?,expected_cash=?,counted_cash=?,difference=?,closing_notes=? WHERE id=? AND status='OPEN'")) {
                    s.setLong(1, userId);
                    s.setString(2, at.toString());
                    s.setBigDecimal(3, computedExpected);
                    s.setBigDecimal(4, countedCash);
                    s.setBigDecimal(5, difference);
                    s.setString(6, notes);
                    s.setLong(7, sessionId);
                    if (s.executeUpdate() != 1)
                        throw new IllegalStateException("El turno ya fue cerrado por otra operación.");
                }
                insertAudit(c, sessionId, userId, "CUT_Z", "cash_z_report", reportId, at,
                        "Cierre definitivo " + folio + "; esperado=" + computedExpected.toPlainString() + "; contado="
                                + countedCash.toPlainString() + "; diferencia=" + difference.toPlainString());
                c.commit();
                return loadZReport(c, reportId);
            } catch (SQLException | RuntimeException e) {
                rollback(c, e);
                throw e;
            }
        } catch (SQLException e) {
            throw failure("cerrar turno con corte Z", e);
        }
    }

    @Override
    public List<CashZReport> findZReports(Long userId) {
        try (var c = DatabaseConnection.getConnection();
                var s = c.prepareStatement(
                        "SELECT z.id FROM cash_z_report z WHERE (? IS NULL OR z.user_id=?) ORDER BY z.created_at DESC,z.id DESC")) {
            if (userId == null) {
                s.setNull(1, java.sql.Types.INTEGER);
                s.setNull(2, java.sql.Types.INTEGER);
            } else {
                s.setLong(1, userId);
                s.setLong(2, userId);
            }
            try (var r = s.executeQuery()) {
                List<CashZReport> reports = new ArrayList<>();
                while (r.next())
                    reports.add(loadZReport(c, r.getLong(1)));
                return List.copyOf(reports);
            }
        } catch (SQLException e) {
            throw failure("consultar cortes Z", e);
        }
    }

    @Override
    public void recordPosAuthorization(long sessionId, long requesterUserId, long authorizerUserId,
            String action, Long productId, LocalDateTime occurredAt, String details) {
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                requireOpen(c, sessionId);
                try (var ps = c.prepareStatement("SELECT opened_by FROM cash_session WHERE id=?")) {
                    ps.setLong(1, sessionId);
                    try (var rs = ps.executeQuery()) {
                        if (!rs.next() || rs.getLong(1) != requesterUserId)
                            throw new IllegalStateException("El turno ya no pertenece al cajero solicitante.");
                    }
                }
                verifyActiveUser(c, requesterUserId);
                verifyActiveUser(c, authorizerUserId);
                try (var ps = c.prepareStatement("SELECT role FROM app_user WHERE id=?")) {
                    ps.setLong(1, authorizerUserId);
                    try (var rs = ps.executeQuery()) {
                        if (!rs.next() || !"ADMIN".equals(rs.getString(1)))
                            throw new SecurityException("La autorización requiere una cuenta ADMIN activa.");
                        if (!rs.next() || (!"ADMIN".equals(rs.getString(1)) && !"ENCARGADO".equals(rs.getString(1))))
                            throw new SecurityException(
                                    "La autorización requiere una cuenta ADMIN o ENCARGADO activa.");
                    }
                }
                String sql = "INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?,?,?,'POS_CART_ACTION',?,?,?)";
                try (var ps = c.prepareStatement(sql)) {
                    ps.setLong(1, sessionId);
                    ps.setLong(2, requesterUserId);
                    ps.setString(3, "POS_AUTH_" + action);
                    if (productId == null)
                        ps.setNull(4, java.sql.Types.INTEGER);
                    else
                        ps.setLong(4, productId);
                    ps.setString(5, occurredAt.toString());
                    ps.setString(6, "autorizador_id=" + authorizerUserId + "; " + details);
                    if (ps.executeUpdate() != 1)
                        throw new SQLException("No se guardó la auditoría de autorización POS.");
                }
                c.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(c, failure);
                throw failure;
            }
        } catch (SQLException failure) {
            throw failure("registrar autorización POS", failure);
        }
    }

    private CashZReport loadZReport(Connection c, long id) throws SQLException {
        long reportId, session, user;
        String folio, notes, json;
        LocalDateTime at;
        BigDecimal expected, counted, difference;
        String sessionFolio, cashierName;
        LocalDateTime openedAt;
        try (var s = c.prepareStatement(
                "SELECT z.*,cs.folio AS session_folio,cs.opened_at,u.display_name FROM cash_z_report z JOIN cash_session cs ON cs.id=z.session_id JOIN app_user u ON u.id=cs.opened_by WHERE z.id=?")) {
            s.setLong(1, id);
            try (var r = s.executeQuery()) {
                if (!r.next())
                    throw new SQLException("No se encontró el corte Z.");
                reportId = r.getLong("id");
                session = r.getLong("session_id");
                user = r.getLong("user_id");
                folio = r.getString("folio");
                sessionFolio = r.getString("session_folio");
                cashierName = r.getString("display_name");
                openedAt = date(r.getString("opened_at"));
                notes = r.getString("closing_notes");
                json = r.getString("snapshot_json");
                at = date(r.getString("created_at"));
                expected = decimal(r, "expected_cash");
                counted = decimal(r, "counted_cash");
                difference = decimal(r, "difference");
            }
        }
        List<CashCountLine> lines = new ArrayList<>();
        try (var s = c.prepareStatement(
                "SELECT * FROM cash_count_detail WHERE z_report_id=? ORDER BY denomination_value DESC,denomination_code")) {
            s.setLong(1, id);
            try (var r = s.executeQuery()) {
                while (r.next())
                    lines.add(new CashCountLine(r.getString("denomination_code"), r.getString("denomination_label"),
                            decimal(r, "denomination_value"), r.getInt("quantity")));
            }
        }
        return new CashZReport(reportId, folio, session, sessionFolio, cashierName, openedAt, user, at, expected,
                counted, difference, notes, json, lines);
    }

    private Optional<CashSession> findOpenSession(Connection c, String terminal) throws SQLException {
        try (var s = c.prepareStatement("SELECT id FROM cash_session WHERE terminal_code=? AND status='OPEN'")) {
            s.setString(1, terminal);
            try (var rs = s.executeQuery()) {
                return rs.next() ? Optional.of(loadSession(c, rs.getLong(1))) : Optional.empty();
            }
        }
    }

    private CashSession loadSession(Connection c, long id) throws SQLException {
        String sql = "SELECT cs.*,u.display_name FROM cash_session cs JOIN app_user u ON u.id=cs.opened_by WHERE cs.id=?";
        try (var s = c.prepareStatement(sql)) {
            s.setLong(1, id);
            try (var r = s.executeQuery()) {
                if (!r.next())
                    throw new SQLException("No se encontró el turno.");
                return new CashSession(r.getLong("id"), r.getString("folio"), r.getString("terminal_code"),
                        r.getLong("opened_by"), r.getString("display_name"), date(r.getString("opened_at")),
                        decimal(r, "opening_fund"), r.getString("opening_notes"),
                        CashSession.Status.valueOf(r.getString("status")), nullableLong(r, "closed_by"),
                        nullableDate(r.getString("closed_at")), nullableDecimal(r, "expected_cash"),
                        nullableDecimal(r, "counted_cash"), nullableDecimal(r, "difference"),
                        r.getString("closing_notes"));
            }
        }
    }

    private CashMovement loadMovement(Connection c, long id) throws SQLException {
        String sql = "SELECT m.*,u.username FROM cash_movement m JOIN app_user u ON u.id=m.user_id WHERE m.id=?";
        try (var s = c.prepareStatement(sql)) {
            s.setLong(1, id);
            try (var r = s.executeQuery()) {
                if (!r.next())
                    throw new SQLException("No se encontró el movimiento.");
                return new CashMovement(r.getLong("id"), r.getLong("session_id"),
                        CashMovementType.valueOf(r.getString("movement_type")), decimal(r, "amount"),
                        r.getLong("user_id"), r.getString("username"), date(r.getString("occurred_at")),
                        r.getString("concept"), r.getString("expense_category"), r.getString("reference"),
                        r.getString("notes"), nullableLong(r, "sale_id"), nullableLong(r, "return_id"),
                        r.getInt("expense_paid_cash") != 0);
            }
        }
    }

    private long insertMovement(Connection c, long session, long user, CashMovementType type, BigDecimal amount,
            LocalDateTime at, String concept, String category, String reference, String notes, boolean cash)
            throws SQLException {
        try (var s = c.prepareStatement(
                "INSERT INTO cash_movement(session_id,movement_type,amount,user_id,occurred_at,concept,expense_category,reference,notes,expense_paid_cash) VALUES(?,?,?,?,?,?,?,?,?,?)")) {
            s.setLong(1, session);
            s.setString(2, type.name());
            s.setBigDecimal(3, amount);
            s.setLong(4, user);
            s.setString(5, at.toString());
            s.setString(6, concept);
            s.setString(7, category);
            s.setString(8, reference);
            s.setString(9, notes);
            s.setInt(10, cash ? 1 : 0);
            if (s.executeUpdate() != 1)
                throw new SQLException("No se insertó el movimiento de caja.");
        }
        return lastId(c);
    }

    private void insertAudit(Connection c, long session, long user, String action, String record, long id,
            LocalDateTime at, String details) throws SQLException {
        try (var s = c.prepareStatement(
                "INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?,?,?,?,?,?,?)")) {
            s.setLong(1, session);
            s.setLong(2, user);
            s.setString(3, action);
            s.setString(4, record);
            s.setLong(5, id);
            s.setString(6, at.toString());
            s.setString(7, details);
            s.executeUpdate();
        }
    }

    private void requireOpen(Connection c, long id) throws SQLException {
        try (var s = c.prepareStatement("SELECT 1 FROM cash_session WHERE id=? AND status='OPEN'")) {
            s.setLong(1, id);
            try (var r = s.executeQuery()) {
                if (!r.next())
                    throw new IllegalStateException("El turno no existe o ya está cerrado.");
            }
        }
    }

    private BigDecimal availableCash(Connection c, long sessionId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(CASE WHEN movement_type IN ('OPENING','CASH_IN','SALE','CASH_ADJUSTMENT') THEN amount WHEN movement_type='CASH_OUT' OR (movement_type='EXPENSE' AND expense_paid_cash=1) OR movement_type='REFUND' THEN -amount ELSE 0 END),0) FROM cash_movement WHERE session_id=?";
        try (var s = c.prepareStatement(sql)) {
            s.setLong(1, sessionId);
            try (var r = s.executeQuery()) {
                if (!r.next())
                    return BigDecimal.ZERO;
                return new BigDecimal(r.getString(1));
            }
        }
    }

    private BigDecimal expectedCash(Connection c, long sessionId) throws SQLException {
        return availableCash(c, sessionId);
    }

    private void verifyActiveUser(Connection c, long id) throws SQLException {
        try (var s = c.prepareStatement("SELECT 1 FROM app_user WHERE id=? AND active=1")) {
            s.setLong(1, id);
            try (var r = s.executeQuery()) {
                if (!r.next())
                    throw new IllegalStateException("El usuario no existe o está inactivo.");
            }
        }
    }

    private long lastId(Connection c) throws SQLException {
        try (var s = c.createStatement(); var r = s.executeQuery("SELECT last_insert_rowid()")) {
            if (!r.next())
                throw new SQLException("No se obtuvo el identificador.");
            return r.getLong(1);
        }
    }

    private void rollback(Connection c, Throwable e) {
        try {
            c.rollback();
        } catch (SQLException rollback) {
            e.addSuppressed(rollback);
        }
    }

    private LocalDateTime date(String v) {
        return LocalDateTime.parse(v.replace(' ', 'T'));
    }

    private LocalDateTime nullableDate(String v) {
        return v == null ? null : date(v);
    }

    private BigDecimal decimal(java.sql.ResultSet r, String col) throws SQLException {
        return new BigDecimal(r.getString(col));
    }

    private BigDecimal nullableDecimal(java.sql.ResultSet r, String col) throws SQLException {
        String v = r.getString(col);
        return v == null ? null : new BigDecimal(v);
    }

    private Long nullableLong(java.sql.ResultSet r, String col) throws SQLException {
        long v = r.getLong(col);
        return r.wasNull() ? null : v;
    }

    private IllegalStateException failure(String op, SQLException e) {
        return new IllegalStateException("No se pudo " + op + ": " + e.getMessage(), e);
    }
}

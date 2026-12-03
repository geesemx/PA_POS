package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.ReturnDao;
import mx.com.bienestarpos.model.ReturnCommand;
import mx.com.bienestarpos.model.ReturnDisposition;
import mx.com.bienestarpos.model.ReturnReceipt;
import mx.com.bienestarpos.model.ReturnReceiptLine;
import mx.com.bienestarpos.model.ReturnLineRequest;
import mx.com.bienestarpos.model.ReturnedSaleLine;
import mx.com.bienestarpos.model.RefundMethod;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public class SqliteReturnDao implements ReturnDao {
    @Override public List<ReturnedSaleLine> findReturnableLines(long saleId) {
        String sql = "SELECT l.id AS sale_line_id,l.product_id,l.product_code,l.product_name,l.quantity AS sold_quantity,l.unit_price,l.discount_percent,COALESCE(SUM(r.quantity),0) AS returned_quantity,l.total-COALESCE(SUM(r.refund_amount),0) AS remaining_refund FROM sale_line l JOIN sale s ON s.id=l.sale_id LEFT JOIN sale_return_line r ON r.sale_line_id=l.id WHERE l.sale_id=? AND s.status='COMPLETED' GROUP BY l.id ORDER BY l.id";
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, saleId);
            try (var result = statement.executeQuery()) {
                List<ReturnedSaleLine> lines = new ArrayList<>();
                while (result.next()) {
                    BigDecimal sold = decimal(result, "sold_quantity"), returned = decimal(result, "returned_quantity");
                    lines.add(new ReturnedSaleLine(result.getLong("sale_line_id"), result.getLong("product_id"), result.getString("product_code"), result.getString("product_name"), sold, returned, sold.subtract(returned), decimal(result, "unit_price"), decimal(result, "discount_percent"), decimal(result, "remaining_refund")));
                }
                return lines;
            }
        } catch (SQLException exception) { throw failure("consultar productos disponibles para devolución", exception); }
    }

    @Override public ReturnReceipt completeReturn(ReturnCommand command) {
        if (command == null) throw new IllegalArgumentException("No se recibieron datos de devolución.");
        String reason = command.reason() == null ? "" : command.reason().trim();
        if (command.saleId() <= 0 || command.userId() <= 0) throw new IllegalArgumentException("La venta y el usuario son obligatorios.");
        if (reason.length() < 3 || reason.length() > 500) throw new IllegalArgumentException("El motivo debe tener entre 3 y 500 caracteres.");
        if (command.lines() == null || command.lines().isEmpty()) throw new IllegalArgumentException("Selecciona al menos un producto para devolver.");
        try (var connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                verifySaleAndUser(connection, command.saleId(), command.userId());
                List<PreparedLine> prepared = prepareLines(connection, command.saleId(), command.lines());
                BigDecimal total = prepared.stream().map(PreparedLine::refund).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
                String saleFolio = saleFolio(connection, command.saleId());
                String folio = "DEV-" + command.returnedAt().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
                long returnId = insertHeader(connection, folio, command, reason, total);
                for (PreparedLine line : prepared) {
                    insertLine(connection, returnId, line);
                    if (line.request().disposition() == ReturnDisposition.RESTOCK) restoreStock(connection, line, command, folio, reason);
                }
                if (command.refundMethod() == RefundMethod.CASH && total.signum() > 0) {
                    recordCashRefund(connection, command, returnId, total, folio);
                }
                connection.commit();
                return loadReceipt(connection, returnId);
            } catch (SQLException | RuntimeException exception) {
                try { connection.rollback(); } catch (SQLException rollback) { exception.addSuppressed(rollback); }
                throw exception;
            }
        } catch (SQLException exception) { throw failure("registrar devolución; se revirtieron sus operaciones", exception); }
    }

    @Override public List<ReturnReceipt> findBySaleId(long saleId) {
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement("SELECT id FROM sale_return WHERE sale_id=? ORDER BY returned_at DESC,id DESC")) {
            statement.setLong(1, saleId);
            try (var result = statement.executeQuery()) {
                List<ReturnReceipt> receipts = new ArrayList<>();
                while (result.next()) receipts.add(loadReceipt(connection, result.getLong(1)));
                return receipts;
            }
        } catch (SQLException exception) { throw failure("consultar devoluciones", exception); }
    }

    @Override public List<ReturnReceipt> findRecent(Long cashierUserId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        String sql = cashierUserId == null
                ? "SELECT id FROM sale_return ORDER BY returned_at DESC, id DESC LIMIT ?"
                : "SELECT r.id FROM sale_return r JOIN sale s ON s.id = r.sale_id WHERE r.user_id = ? OR s.cashier_user_id = ? ORDER BY r.returned_at DESC, r.id DESC LIMIT ?";
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            if (cashierUserId == null) {
                statement.setInt(1, safeLimit);
            } else {
                statement.setLong(1, cashierUserId);
                statement.setLong(2, cashierUserId);
                statement.setInt(3, safeLimit);
            }
            try (var result = statement.executeQuery()) {
                List<ReturnReceipt> receipts = new ArrayList<>();
                while (result.next()) receipts.add(loadReceipt(connection, result.getLong(1)));
                return receipts;
            }
        } catch (SQLException exception) { throw failure("consultar historial reciente de devoluciones", exception); }
    }

    private record PreparedLine(ReturnLineRequest request, long productId, String code, String name,
                                BigDecimal unitPrice, BigDecimal discountPercent, BigDecimal refund) { }

    private List<PreparedLine> prepareLines(Connection connection, long saleId, List<ReturnLineRequest> requests) throws SQLException {
        HashSet<Long> unique = new HashSet<>(); List<PreparedLine> prepared = new ArrayList<>();
        for (ReturnLineRequest request : requests) {
            if (request == null || request.saleLineId() <= 0 || request.quantity() == null || request.quantity().signum() <= 0 || request.quantity().scale() > 4 || request.quantity().precision() > 14 || request.disposition() == null || !unique.add(request.saleLineId())) throw new IllegalArgumentException("La devolución contiene productos, cantidades o condiciones inválidos.");
            String sql = "SELECT l.product_id,l.product_code,l.product_name,l.quantity,l.unit_price,l.discount_percent,l.total,COALESCE((SELECT SUM(r.quantity) FROM sale_return_line r WHERE r.sale_line_id=l.id),0) AS returned_qty,COALESCE((SELECT SUM(r.refund_amount) FROM sale_return_line r WHERE r.sale_line_id=l.id),0) AS refunded_amount FROM sale_line l WHERE l.id=? AND l.sale_id=?";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setLong(1, request.saleLineId()); statement.setLong(2, saleId);
                try (var result = statement.executeQuery()) {
                    if (!result.next()) throw new IllegalArgumentException("Uno de los productos no pertenece a la venta seleccionada.");
                    BigDecimal sold = decimal(result, "quantity"), alreadyReturned = decimal(result, "returned_qty");
                    BigDecimal remainingQuantity = sold.subtract(alreadyReturned);
                    if (request.quantity().compareTo(remainingQuantity) > 0) throw new IllegalArgumentException("La cantidad solicitada supera el saldo pendiente de devolución para " + result.getString("product_name") + ".");
                    BigDecimal price = decimal(result, "unit_price"), discount = decimal(result, "discount_percent");
                    BigDecimal refund;
                    BigDecimal remainingRefund = decimal(result, "total").subtract(decimal(result, "refunded_amount")).setScale(2, RoundingMode.HALF_UP);
                    if (request.quantity().compareTo(remainingQuantity) == 0) refund = remainingRefund;
                    else {
                        refund = price.multiply(request.quantity()).setScale(2, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100).subtract(discount)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                        if (refund.compareTo(remainingRefund) > 0) refund = remainingRefund;
                    }
                    prepared.add(new PreparedLine(request, result.getLong("product_id"), result.getString("product_code"), result.getString("product_name"), price, discount, refund));
                }
            }
        }
        return prepared;
    }

    private void verifySaleAndUser(Connection connection, long saleId, long userId) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT 1 FROM sale WHERE id=? AND status='COMPLETED'")) {
            statement.setLong(1, saleId); try (var result = statement.executeQuery()) { if (!result.next()) throw new IllegalArgumentException("La venta no existe o no es válida para devolución."); }
        }
        try (var statement = connection.prepareStatement("SELECT 1 FROM app_user WHERE id=? AND active=1")) {
            statement.setLong(1, userId); try (var result = statement.executeQuery()) { if (!result.next()) throw new IllegalArgumentException("El usuario responsable no existe o está inactivo."); }
        }
    }

    private long insertHeader(Connection c, String folio, ReturnCommand cmd, String reason, BigDecimal total) throws SQLException {
        try (var statement = c.prepareStatement("INSERT INTO sale_return(folio,sale_id,returned_at,user_id,reason,total_refund,refund_method) VALUES(?,?,?,?,?,?,?)")) {
            statement.setString(1, folio); statement.setLong(2, cmd.saleId()); statement.setString(3, cmd.returnedAt().toString()); statement.setLong(4, cmd.userId()); statement.setString(5, reason); statement.setBigDecimal(6, total); statement.setString(7,cmd.refundMethod().name());
            if (statement.executeUpdate() != 1) throw new SQLException("No se pudo registrar la devolución.");
        }
        try (var statement = c.createStatement(); var result = statement.executeQuery("SELECT last_insert_rowid()")) { if (!result.next()) throw new SQLException("No se obtuvo el folio interno de devolución."); return result.getLong(1); }
    }

    private void recordCashRefund(Connection c,ReturnCommand cmd,long returnId,BigDecimal amount,String folio)throws SQLException{
        long sessionId;
        try(var s=c.prepareStatement("SELECT id FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN'")){try(var r=s.executeQuery()){if(!r.next())throw new IllegalStateException("Abre la caja antes de reembolsar en efectivo.");sessionId=r.getLong(1);}}
        BigDecimal available;
        String balanceSql="SELECT COALESCE(SUM(CASE WHEN movement_type IN ('OPENING','CASH_IN','SALE','CASH_ADJUSTMENT') THEN amount WHEN movement_type IN ('CASH_OUT','REFUND') OR (movement_type='EXPENSE' AND expense_paid_cash=1) THEN -amount ELSE 0 END),0) FROM cash_movement WHERE session_id=?";
        try(var s=c.prepareStatement(balanceSql)){s.setLong(1,sessionId);try(var r=s.executeQuery()){r.next();available=new BigDecimal(r.getString(1));}}
        if(amount.compareTo(available)>0)throw new IllegalStateException("El reembolso supera el efectivo disponible en caja.");
        try(var s=c.prepareStatement("INSERT INTO cash_movement(session_id,movement_type,amount,user_id,occurred_at,concept,reference,return_id) VALUES(?,'REFUND',?,?,?,?,?,?)")){
            s.setLong(1,sessionId);s.setBigDecimal(2,amount);s.setLong(3,cmd.userId());s.setString(4,cmd.returnedAt().toString());s.setString(5,"Reembolso en efectivo");s.setString(6,folio);s.setLong(7,returnId);if(s.executeUpdate()!=1)throw new SQLException("No se registró el reembolso de caja.");
        }
        try(var s=c.prepareStatement("INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?,?,'REFUND','cash_movement',?,?,?)")){
            s.setLong(1,sessionId);s.setLong(2,cmd.userId());s.setLong(3,lastId(c));s.setString(4,cmd.returnedAt().toString());s.setString(5,"Salida de efectivo por devolución "+folio+"; importe="+amount.toPlainString());s.executeUpdate();
        }
    }

    private void insertLine(Connection c, long returnId, PreparedLine line) throws SQLException {
        try (var statement = c.prepareStatement("INSERT INTO sale_return_line(return_id,sale_line_id,quantity,disposition,refund_amount) VALUES(?,?,?,?,?)")) {
            statement.setLong(1, returnId); statement.setLong(2, line.request().saleLineId()); statement.setBigDecimal(3, line.request().quantity()); statement.setString(4, line.request().disposition().name()); statement.setBigDecimal(5, line.refund());
            if (statement.executeUpdate() != 1) throw new SQLException("No se pudo registrar un renglón de devolución.");
        }
    }

    private void restoreStock(Connection c, PreparedLine line, ReturnCommand command, String folio, String reason) throws SQLException {
        BigDecimal before;
        try (var statement = c.prepareStatement("SELECT stock FROM product WHERE id=?")) {
            statement.setLong(1, line.productId()); try (var result = statement.executeQuery()) { if (!result.next()) throw new SQLException("El producto asociado ya no está disponible para inventario."); before = decimal(result, "stock"); }
        }
        BigDecimal after = before.add(line.request().quantity());
        try (var statement = c.prepareStatement("UPDATE product SET stock=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND stock=?")) {
            statement.setBigDecimal(1, after); statement.setLong(2, line.productId()); statement.setBigDecimal(3, before);
            if (statement.executeUpdate() != 1) throw new SQLException("El inventario cambió durante la devolución.");
        }
        String sql = "INSERT INTO inventory_movement(product_id,movement_type,quantity,previous_stock,new_stock,user_id,reason,reference) VALUES(?,'RETURN',?,?,?,?,?,?)";
        try (var statement = c.prepareStatement(sql)) {
            statement.setLong(1, line.productId()); statement.setBigDecimal(2, line.request().quantity()); statement.setBigDecimal(3, before); statement.setBigDecimal(4, after); statement.setLong(5, command.userId()); statement.setString(6, "Devolución reintegrada: " + reason); statement.setString(7, folio);
            if (statement.executeUpdate() != 1) throw new SQLException("No se pudo registrar el movimiento de devolución.");
        }
    }

    private String saleFolio(Connection c, long saleId) throws SQLException {
        try (var statement = c.prepareStatement("SELECT folio FROM sale WHERE id=?")) { statement.setLong(1, saleId); try (var result = statement.executeQuery()) { if (!result.next()) throw new SQLException("No existe la venta original."); return result.getString(1); } }
    }

    private ReturnReceipt loadReceipt(Connection c, long returnId) throws SQLException {
        String folio, saleFolio, username, displayName, reason; java.time.LocalDateTime date; BigDecimal total; long id; List<ReturnReceiptLine> lines = new ArrayList<>();
        try (var statement = c.prepareStatement("SELECT r.*,s.folio AS sale_folio,u.username,u.display_name FROM sale_return r JOIN sale s ON s.id=r.sale_id JOIN app_user u ON u.id=r.user_id WHERE r.id=?")) {
            statement.setLong(1, returnId); try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("No se pudo recuperar el comprobante de devolución.");
                id = result.getLong("id"); folio = result.getString("folio"); saleFolio = result.getString("sale_folio"); username = result.getString("username"); displayName = result.getString("display_name"); reason = result.getString("reason"); date = java.time.LocalDateTime.parse(result.getString("returned_at").replace(' ', 'T')); total = decimal(result, "total_refund");
            }
        }
        String sql = "SELECT l.product_code,l.product_name,rl.quantity,l.unit_price,l.discount_percent,rl.refund_amount,rl.disposition FROM sale_return_line rl JOIN sale_line l ON l.id=rl.sale_line_id WHERE rl.return_id=? ORDER BY rl.id";
        try (var statement = c.prepareStatement(sql)) { statement.setLong(1, returnId); try (var result = statement.executeQuery()) { while (result.next()) lines.add(new ReturnReceiptLine(result.getString("product_code"), result.getString("product_name"), decimal(result, "quantity"), decimal(result, "unit_price"), decimal(result, "discount_percent"), decimal(result, "refund_amount"), ReturnDisposition.valueOf(result.getString("disposition")))); } }
        return new ReturnReceipt(id, folio, saleFolio, date, username, displayName, reason, lines, total);
    }

    private BigDecimal decimal(java.sql.ResultSet result, String column) throws SQLException { return new BigDecimal(result.getString(column)); }
    private long lastId(Connection c)throws SQLException{try(var s=c.createStatement();var r=s.executeQuery("SELECT last_insert_rowid()")){if(!r.next())throw new SQLException("No se obtuvo el identificador del movimiento.");return r.getLong(1);}}
    private IllegalStateException failure(String message, SQLException cause) { return new IllegalStateException(message + ": " + cause.getMessage(), cause); }
}

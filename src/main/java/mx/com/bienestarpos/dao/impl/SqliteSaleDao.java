package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.SaleDao;
import mx.com.bienestarpos.model.PaymentMethod;
import mx.com.bienestarpos.model.PricedSaleLine;
import mx.com.bienestarpos.model.SaleCommand;
import mx.com.bienestarpos.model.SaleListItem;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.model.SaleSearchFilter;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class SqliteSaleDao implements SaleDao {
    @Override public List<SaleListItem> findSales(SaleSearchFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT s.id,s.folio,s.sold_at,COALESCE(NULLIF(s.cashier_username_snapshot,''),u.username) AS cashier_username,COALESCE(NULLIF(s.cashier_name_snapshot,''),u.display_name) AS cashier_name,s.total,p.payment_method,s.status,COUNT(l.id) AS item_count FROM sale s JOIN app_user u ON u.id=s.cashier_user_id JOIN sale_payment p ON p.sale_id=s.id LEFT JOIN sale_line l ON l.sale_id=s.id WHERE 1=1");
        if (filter != null && filter.query() != null && !filter.query().isBlank()) sql.append(" AND (s.folio LIKE ? ESCAPE '\\' OR COALESCE(NULLIF(s.cashier_username_snapshot,''),u.username) LIKE ? ESCAPE '\\' OR COALESCE(NULLIF(s.cashier_name_snapshot,''),u.display_name) LIKE ? ESCAPE '\\')");
        if (filter != null && filter.fromDate() != null) sql.append(" AND substr(s.sold_at,1,10)>=?");
        if (filter != null && filter.toDate() != null) sql.append(" AND substr(s.sold_at,1,10)<=?");
        if (filter != null && filter.paymentMethod() != null) sql.append(" AND CASE ? WHEN 'CASH' THEN p.cash_amount>0 WHEN 'CARD' THEN p.card_amount>0 WHEN 'TRANSFER' THEN p.transfer_amount>0 ELSE p.payment_method=? END");
        if (filter != null && filter.cashierUserId() != null) sql.append(" AND s.cashier_user_id=?");
        sql.append(" GROUP BY s.id ORDER BY s.sold_at DESC,s.id DESC");
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement(sql.toString())) {
            int index = 1;
            if (filter != null && filter.query() != null && !filter.query().isBlank()) {
                String term = "%" + escapeLike(filter.query().trim()) + "%";
                statement.setString(index++, term); statement.setString(index++, term); statement.setString(index++, term);
            }
            if (filter != null && filter.fromDate() != null) statement.setString(index++, filter.fromDate().toString());
            if (filter != null && filter.toDate() != null) statement.setString(index++, filter.toDate().toString());
            if (filter != null && filter.paymentMethod() != null) { statement.setString(index++, filter.paymentMethod().name()); statement.setString(index++, filter.paymentMethod().name()); }
            if (filter != null && filter.cashierUserId() != null) statement.setLong(index, filter.cashierUserId());
            try (var result = statement.executeQuery()) {
                List<SaleListItem> items = new ArrayList<>();
                while (result.next()) items.add(new SaleListItem(result.getLong("id"), result.getString("folio"), java.time.LocalDateTime.parse(result.getString("sold_at").replace(' ', 'T')), result.getString("cashier_username"), result.getString("cashier_name"), new BigDecimal(result.getString("total")), PaymentMethod.valueOf(result.getString("payment_method")), result.getInt("item_count"), result.getString("status")));
                return items;
            }
        } catch (SQLException exception) { throw failure("consultar historial de ventas", exception); }
    }

    @Override public Optional<SaleReceipt> findSaleById(long saleId) {
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement("SELECT id FROM sale WHERE id=?")) {
            statement.setLong(1, saleId);
            try (var result = statement.executeQuery()) { return result.next() ? Optional.of(loadReceipt(connection, saleId)) : Optional.empty(); }
        } catch (SQLException exception) { throw failure("consultar detalle de venta", exception); }
    }

    @Override
    public SaleReceipt completeSale(SaleCommand command) {
        try (var connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Optional<SaleReceipt> duplicate = findByIdempotencyKey(connection, command.idempotencyKey());
                if (duplicate.isPresent()) { connection.commit(); return duplicate.get(); }
                verifyCashier(connection, command.cashierUserId());
                long cashSessionId = requireOpenCashSession(connection, command.cashierUserId());
                String folio = "BPOS-" + command.soldAt().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
                long saleId = insertSale(connection, command, folio, cashSessionId);
                for (PricedSaleLine line : command.lines()) {
                    StockBalance balance = readStock(connection, line);
                    BigDecimal after = balance.stock().subtract(line.quantity());
                    if (after.signum() < 0) throw new SQLException("Existencias insuficientes para " + line.productName() + ".");
                    updateStock(connection, line, balance.stock(), after);
                    insertSaleLine(connection, saleId, line);
                    insertSaleMovement(connection, line, command, balance.stock(), after, folio);
                }
                insertPayment(connection, saleId, command);
                insertCashSaleMovement(connection, cashSessionId, saleId, command, folio);
                connection.commit();
                return loadReceipt(connection, saleId);
            } catch (SQLException | RuntimeException exception) {
                try { connection.rollback(); } catch (SQLException rollback) { exception.addSuppressed(rollback); }
                throw exception;
            }
        } catch (SQLException exception) { throw failure("registrar venta; se revirtieron sus operaciones", exception); }
    }

    @Override public Optional<SaleReceipt> findByIdempotencyKey(String key) {
        try (var connection = DatabaseConnection.getConnection()) { return findByIdempotencyKey(connection, key); }
        catch (SQLException exception) { throw failure("consultar venta idempotente", exception); }
    }

    private Optional<SaleReceipt> findByIdempotencyKey(Connection connection, String key) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT id FROM sale WHERE idempotency_key=?")) {
            statement.setString(1, key);
            try (var result = statement.executeQuery()) { return result.next() ? Optional.of(loadReceipt(connection, result.getLong(1))) : Optional.empty(); }
        }
    }

    private void verifyCashier(Connection connection, long userId) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT 1 FROM app_user WHERE id=? AND active=1")) {
            statement.setLong(1, userId); try (var result = statement.executeQuery()) { if (!result.next()) throw new SQLException("El cajero responsable no existe o está inactivo."); }
        }
    }

    private long insertSale(Connection c, SaleCommand cmd, String folio, long cashSessionId) throws SQLException {
        String username, displayName;
        try (var user = c.prepareStatement("SELECT username,display_name FROM app_user WHERE id=? AND active=1")) {
            user.setLong(1, cmd.cashierUserId());
            try (var rs = user.executeQuery()) { if (!rs.next()) throw new SQLException("El cajero ya no está activo."); username = rs.getString(1); displayName = rs.getString(2); }
        }
        String sql = "INSERT INTO sale(folio,idempotency_key,sold_at,cashier_user_id,cashier_username_snapshot,cashier_name_snapshot,subtotal,discount_total,total,status,cash_session_id) VALUES(?,?,?,?,?,?,?,?,?,'COMPLETED',?)";
        try (var statement = c.prepareStatement(sql)) {
            statement.setString(1, folio); statement.setString(2, cmd.idempotencyKey()); statement.setString(3, cmd.soldAt().toString());
            statement.setLong(4, cmd.cashierUserId()); statement.setString(5, username); statement.setString(6, displayName);
            statement.setBigDecimal(7, cmd.subtotal()); statement.setBigDecimal(8, cmd.discountTotal()); statement.setBigDecimal(9, cmd.total()); statement.setLong(10, cashSessionId);
            if (statement.executeUpdate() != 1) throw new SQLException("No se pudo guardar la venta.");
        }
        try (var statement = c.createStatement(); var result = statement.executeQuery("SELECT last_insert_rowid()")) {
            if (!result.next()) throw new SQLException("No se obtuvo el ID de venta.");
            return result.getLong(1);
        }
    }

    private long requireOpenCashSession(Connection c,long cashierUserId) throws SQLException {
        try (var s=c.prepareStatement("SELECT id FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN' AND opened_by=?")) {
            s.setLong(1,cashierUserId);
            try(var r=s.executeQuery()){
                if(!r.next())throw new SQLException("Abre tu turno de caja antes de registrar una venta.");
                return r.getLong(1);
            }
        }
    }

    private void insertCashSaleMovement(Connection c,long sessionId,long saleId,SaleCommand command,String folio)throws SQLException{
        BigDecimal cashAmount=command.payments().stream().filter(p->p.method()==PaymentMethod.CASH).map(mx.com.bienestarpos.model.PaymentAllocation::amount).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(cashAmount.signum()==0)return;
        String sql="INSERT INTO cash_movement(session_id,movement_type,amount,user_id,occurred_at,concept,reference,sale_id) VALUES(?,'SALE',?,?,?,?,?,?)";
        try(var s=c.prepareStatement(sql)){s.setLong(1,sessionId);s.setBigDecimal(2,cashAmount);s.setLong(3,command.cashierUserId());s.setString(4,command.soldAt().toString());s.setString(5,"Efectivo neto de venta");s.setString(6,folio);s.setLong(7,saleId);if(s.executeUpdate()!=1)throw new SQLException("No se registró el efectivo de la venta.");}
        try(var s=c.prepareStatement("INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?,?,'SALE','cash_movement',?,?,?)")){s.setLong(1,sessionId);s.setLong(2,command.cashierUserId());s.setLong(3,lastId(c));s.setString(4,command.soldAt().toString());s.setString(5,"Efectivo neto por venta "+folio+"; importe="+cashAmount.toPlainString());s.executeUpdate();}
    }
    private long lastId(Connection c)throws SQLException{try(var s=c.createStatement();var r=s.executeQuery("SELECT last_insert_rowid()")){if(!r.next())throw new SQLException("No se obtuvo el identificador del movimiento.");return r.getLong(1);}}

    private record StockBalance(BigDecimal stock) { }
    private StockBalance readStock(Connection c, PricedSaleLine line) throws SQLException {
        try (var statement = c.prepareStatement("SELECT stock,sale_price FROM product WHERE id=? AND active=1")) {
            statement.setLong(1, line.productId());
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("El producto " + line.productName() + " ya no está activo.");
                BigDecimal currentPrice = new BigDecimal(result.getString("sale_price")).setScale(2, java.math.RoundingMode.HALF_UP);
                if (currentPrice.compareTo(line.unitPrice()) != 0) throw new SQLException("El precio de " + line.productName() + " cambió. Actualiza el carrito antes de cobrar.");
                return new StockBalance(new BigDecimal(result.getString("stock")));
            }
        }
    }

    private void updateStock(Connection c, PricedSaleLine line, BigDecimal before, BigDecimal after) throws SQLException {
        try (var statement = c.prepareStatement("UPDATE product SET stock=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND active=1 AND stock=?")) {
            statement.setBigDecimal(1, after); statement.setLong(2, line.productId()); statement.setBigDecimal(3, before);
            if (statement.executeUpdate() != 1) throw new SQLException("Las existencias de " + line.productName() + " cambiaron durante el cobro.");
        }
    }

    private void insertSaleLine(Connection c, long saleId, PricedSaleLine line) throws SQLException {
        String sql = "INSERT INTO sale_line(sale_id,product_id,product_code,product_name,quantity,unit_price,discount_percent,subtotal,discount_amount,total) VALUES(?,?,?,?,?,?,?,?,?,?)";
        try (var statement = c.prepareStatement(sql)) {
            statement.setLong(1, saleId); statement.setLong(2, line.productId()); statement.setString(3, line.productCode()); statement.setString(4, line.productName());
            statement.setBigDecimal(5, line.quantity()); statement.setBigDecimal(6, line.unitPrice()); statement.setBigDecimal(7, line.discountPercent());
            statement.setBigDecimal(8, line.subtotal()); statement.setBigDecimal(9, line.discountAmount()); statement.setBigDecimal(10, line.total());
            if (statement.executeUpdate() != 1) throw new SQLException("No se pudo guardar el detalle de venta.");
        }
    }

    private void insertSaleMovement(Connection c, PricedSaleLine line, SaleCommand cmd, BigDecimal before, BigDecimal after, String folio) throws SQLException {
        String sql = "INSERT INTO inventory_movement(product_id,movement_type,quantity,previous_stock,new_stock,user_id,reason,reference) VALUES(?,'SALE',?,?,?,?,'Venta POS',?)";
        try (var statement = c.prepareStatement(sql)) {
            statement.setLong(1, line.productId()); statement.setBigDecimal(2, line.quantity()); statement.setBigDecimal(3, before); statement.setBigDecimal(4, after);
            statement.setLong(5, cmd.cashierUserId()); statement.setString(6, folio);
            if (statement.executeUpdate() != 1) throw new SQLException("No se pudo crear el movimiento asociado a la venta.");
        }
    }

    private void insertPayment(Connection c, long saleId, SaleCommand cmd) throws SQLException {
        if(cmd.payments()==null||cmd.payments().isEmpty())throw new SQLException("La venta no contiene formas de pago.");
        BigDecimal cash=BigDecimal.ZERO,card=BigDecimal.ZERO,transfer=BigDecimal.ZERO,cashReceived=BigDecimal.ZERO;
        BigDecimal applied=BigDecimal.ZERO,receivedTotal=BigDecimal.ZERO,changeTotal=BigDecimal.ZERO;String cardReference="";int methodCount=0;PaymentMethod onlyMethod=null;
        java.util.EnumSet<PaymentMethod> seenMethods=java.util.EnumSet.noneOf(PaymentMethod.class);
        for(var payment:cmd.payments())if(payment==null||payment.method()==null||payment.amount()==null||payment.amountReceived()==null||payment.changeAmount()==null||!seenMethods.add(payment.method()))throw new SQLException("La venta contiene una asignación de pago incompleta o duplicada.");
        for(var payment:cmd.payments())switch(payment.method()){
            case CASH->{cash=cash.add(payment.amount());cashReceived=cashReceived.add(payment.amountReceived());}
            case CARD->{card=card.add(payment.amount());if(payment.reference()!=null&&!payment.reference().isBlank())cardReference=payment.reference();}
            case TRANSFER->transfer=transfer.add(payment.amount());
            case MIXED->throw new SQLException("MIXED es un resumen, no una forma de pago individual.");
        }
        for(var payment:cmd.payments()){if(payment.method()==null||payment.amount()==null||payment.amountReceived()==null||payment.changeAmount()==null)throw new SQLException("La venta contiene una asignación de pago incompleta.");applied=applied.add(payment.amount());receivedTotal=receivedTotal.add(payment.amountReceived());changeTotal=changeTotal.add(payment.changeAmount());methodCount++;onlyMethod=payment.method();}
        PaymentMethod expectedMethod=methodCount==1?onlyMethod:PaymentMethod.MIXED;
        if(applied.compareTo(cmd.total())!=0||receivedTotal.compareTo(cmd.amountReceived())!=0||changeTotal.compareTo(cmd.changeAmount())!=0||expectedMethod!=cmd.paymentMethod()||cashReceived.subtract(cash).compareTo(changeTotal)!=0)
            throw new SQLException("Los importes del pago no cuadran con el total de la venta.");
        String sql = "INSERT INTO sale_payment(sale_id,payment_method,amount_received,change_amount,cash_amount,card_amount,transfer_amount,cash_received,card_reference) VALUES(?,?,?,?,?,?,?,?,?)";
        try (var statement = c.prepareStatement(sql)) {
            statement.setLong(1, saleId); statement.setString(2, cmd.paymentMethod().name()); statement.setBigDecimal(3, cmd.amountReceived()); statement.setBigDecimal(4, cmd.changeAmount());
            statement.setBigDecimal(5,cash);statement.setBigDecimal(6,card);statement.setBigDecimal(7,transfer);statement.setBigDecimal(8,cashReceived);statement.setString(9,cardReference);
            if (statement.executeUpdate() != 1) throw new SQLException("No se pudo guardar el pago.");
        }
    }

    private SaleReceipt loadReceipt(Connection c, long saleId) throws SQLException {
        String sql = "SELECT s.*,u.username,u.display_name,p.payment_method,p.amount_received,p.change_amount,p.cash_amount,p.card_amount,p.transfer_amount,p.cash_received,p.card_reference FROM sale s JOIN app_user u ON u.id=s.cashier_user_id JOIN sale_payment p ON p.sale_id=s.id WHERE s.id=?";
        String folio; java.time.LocalDateTime soldAt; String username; String displayName; BigDecimal subtotal; BigDecimal discount; BigDecimal total; PaymentMethod method; BigDecimal received; BigDecimal change;List<mx.com.bienestarpos.model.PaymentAllocation> payments=new ArrayList<>();
        try (var statement = c.prepareStatement(sql)) {
            statement.setLong(1, saleId);
            try (var rs = statement.executeQuery()) {
                if (!rs.next()) throw new SQLException("No se pudo recuperar el comprobante de venta.");
                folio = rs.getString("folio"); soldAt = java.time.LocalDateTime.parse(rs.getString("sold_at").replace(' ', 'T'));
                username = rs.getString("cashier_username_snapshot"); if (username == null || username.isBlank()) username = rs.getString("username");
                displayName = rs.getString("cashier_name_snapshot"); if (displayName == null || displayName.isBlank()) displayName = rs.getString("display_name");
                subtotal = new BigDecimal(rs.getString("subtotal")); discount = new BigDecimal(rs.getString("discount_total")); total = new BigDecimal(rs.getString("total"));
                method = PaymentMethod.valueOf(rs.getString("payment_method")); received = new BigDecimal(rs.getString("amount_received")); change = new BigDecimal(rs.getString("change_amount"));
                BigDecimal cashAmount=new BigDecimal(rs.getString("cash_amount")),cardAmount=new BigDecimal(rs.getString("card_amount")),transferAmount=new BigDecimal(rs.getString("transfer_amount")),cashTender=new BigDecimal(rs.getString("cash_received"));
                if(cashAmount.signum()>0)payments.add(new mx.com.bienestarpos.model.PaymentAllocation(PaymentMethod.CASH,cashAmount,cashTender,cashTender.subtract(cashAmount),""));
                if(cardAmount.signum()>0)payments.add(new mx.com.bienestarpos.model.PaymentAllocation(PaymentMethod.CARD,cardAmount,cardAmount,BigDecimal.ZERO.setScale(2),rs.getString("card_reference")));
                if(transferAmount.signum()>0)payments.add(new mx.com.bienestarpos.model.PaymentAllocation(PaymentMethod.TRANSFER,transferAmount,transferAmount,BigDecimal.ZERO.setScale(2),""));
            }
        }
        List<PricedSaleLine> lines = new ArrayList<>();
        try (var statement = c.prepareStatement("SELECT * FROM sale_line WHERE sale_id=? ORDER BY id")) {
            statement.setLong(1, saleId);
            try (var rs = statement.executeQuery()) { while (rs.next()) lines.add(new PricedSaleLine(rs.getLong("product_id"), rs.getString("product_code"), rs.getString("product_name"), new BigDecimal(rs.getString("quantity")), new BigDecimal(rs.getString("unit_price")), new BigDecimal(rs.getString("discount_percent")), new BigDecimal(rs.getString("subtotal")), new BigDecimal(rs.getString("discount_amount")), new BigDecimal(rs.getString("total")))); }
        }
        long cashierUserId;
        try (var statement = c.prepareStatement("SELECT cashier_user_id FROM sale WHERE id=?")) { statement.setLong(1, saleId); try (var rs = statement.executeQuery()) { if (!rs.next()) throw new SQLException("No se encontró el usuario de la venta."); cashierUserId = rs.getLong(1); } }
        return new SaleReceipt(saleId, cashierUserId, folio, soldAt, username, displayName, lines, subtotal, discount, total, method, received, change,payments);
    }

    private IllegalStateException failure(String message, SQLException cause) { return new IllegalStateException(message + ": " + cause.getMessage(), cause); }
    private String escapeLike(String value) { return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"); }
}

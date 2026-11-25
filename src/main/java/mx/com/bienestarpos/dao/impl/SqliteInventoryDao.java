package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.InventoryDao;
import mx.com.bienestarpos.model.InventoryItem;
import mx.com.bienestarpos.model.InventoryMovement;
import mx.com.bienestarpos.model.MovementType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SqliteInventoryDao implements InventoryDao {
    private static final String MOVEMENT_SELECT = """
            SELECT m.id,m.product_id,p.internal_code AS product_code,p.name AS product_name,
                   m.movement_type,m.quantity,m.previous_stock,m.new_stock,m.occurred_at,
                   m.user_id,u.username,u.display_name,m.reason,m.reference
            FROM inventory_movement m JOIN product p ON p.id=m.product_id
            JOIN app_user u ON u.id=m.user_id
            """;

    @Override
    public List<InventoryItem> findStock(String search, InventoryItem.StockStatus status) {
        StringBuilder sql = new StringBuilder("SELECT p.id,p.internal_code,p.barcode,p.name,c.name category_name,s.name subcategory_name,p.stock,p.minimum_stock,p.unit FROM product p JOIN category c ON c.id=p.category_id LEFT JOIN subcategory s ON s.id=p.subcategory_id WHERE p.active=1");
        if (search != null && !search.isBlank()) sql.append(" AND (p.name LIKE ? ESCAPE '\\' OR p.internal_code LIKE ? ESCAPE '\\' OR p.barcode LIKE ? ESCAPE '\\')");
        if (status == InventoryItem.StockStatus.OUT_OF_STOCK) sql.append(" AND p.stock<=0");
        else if (status == InventoryItem.StockStatus.LOW_STOCK) sql.append(" AND p.stock>0 AND p.stock<=p.minimum_stock");
        else if (status == InventoryItem.StockStatus.AVAILABLE) sql.append(" AND p.stock>p.minimum_stock");
        sql.append(" ORDER BY CASE WHEN p.stock<=0 THEN 0 WHEN p.stock<=p.minimum_stock THEN 1 ELSE 2 END,p.name COLLATE NOCASE");
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql.toString())) {
            if (search != null && !search.isBlank()) {
                String term = "%" + escapeLike(search.trim()) + "%";
                ps.setString(1, term); ps.setString(2, term); ps.setString(3, term);
            }
            try (var rs = ps.executeQuery()) {
                List<InventoryItem> items = new ArrayList<>();
                while (rs.next()) items.add(mapItem(rs));
                return items;
            }
        } catch (SQLException e) { throw failure("consultar existencias", e); }
    }

    @Override
    public List<InventoryMovement> findMovements(String search, MovementType type) {
        StringBuilder sql = new StringBuilder(MOVEMENT_SELECT).append(" WHERE 1=1");
        if (type != null) sql.append(" AND m.movement_type=?");
        if (search != null && !search.isBlank()) sql.append(" AND (p.name LIKE ? ESCAPE '\\' OR p.internal_code LIKE ? ESCAPE '\\' OR m.reference LIKE ? ESCAPE '\\' OR m.reason LIKE ? ESCAPE '\\' OR u.username LIKE ? ESCAPE '\\' OR u.display_name LIKE ? ESCAPE '\\')");
        sql.append(" ORDER BY m.occurred_at DESC,m.id DESC");
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql.toString())) {
            int index = 1;
            if (type != null) ps.setString(index++, type.name());
            if (search != null && !search.isBlank()) {
                String term = "%" + escapeLike(search.trim()) + "%";
                for (int i = 0; i < 6; i++) ps.setString(index++, term);
            }
            try (var rs = ps.executeQuery()) {
                List<InventoryMovement> items = new ArrayList<>();
                while (rs.next()) items.add(mapMovement(rs));
                return items;
            }
        } catch (SQLException e) { throw failure("consultar historial de inventario", e); }
    }

    @Override
    public Optional<InventoryMovement> findMovement(long id) {
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(MOVEMENT_SELECT + " WHERE m.id=?")) {
            ps.setLong(1, id);
            try (var rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapMovement(rs)) : Optional.empty(); }
        } catch (SQLException e) { throw failure("consultar detalle del movimiento", e); }
    }

    @Override
    public InventoryMovement applyMovement(long productId, MovementType type, BigDecimal quantity, long userId, String reason, String reference) {
        if (type == null || quantity == null || quantity.signum() <= 0 || userId <= 0) throw new IllegalArgumentException("Movimiento, cantidad y usuario válidos son obligatorios.");
        long movementId;
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                BigDecimal previous;
                try (var ps = c.prepareStatement("SELECT stock FROM product WHERE id=? AND active=1")) {
                    ps.setLong(1, productId);
                    try (var rs = ps.executeQuery()) {
                        if (!rs.next()) throw new SQLException("El producto no existe o está inactivo.");
                        previous = new BigDecimal(rs.getString(1));
                    }
                }
                try (var ps = c.prepareStatement("SELECT 1 FROM app_user WHERE id=? AND active=1")) {
                    ps.setLong(1, userId);
                    try (var rs = ps.executeQuery()) { if (!rs.next()) throw new SQLException("El usuario responsable no existe o está inactivo."); }
                }
                BigDecimal next = previous.add(quantity.multiply(BigDecimal.valueOf(type.direction())));
                if (next.signum() < 0) throw new IllegalArgumentException("La operación dejaría existencias negativas.");
                try (var ps = c.prepareStatement("UPDATE product SET stock=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND active=1 AND stock=?")) {
                    ps.setBigDecimal(1, next); ps.setLong(2, productId); ps.setBigDecimal(3, previous);
                    if (ps.executeUpdate() != 1) throw new SQLException("Las existencias cambiaron durante la operación. Actualiza la pantalla e inténtalo de nuevo.");
                }
                String insert = "INSERT INTO inventory_movement(product_id,movement_type,quantity,previous_stock,new_stock,user_id,reason,reference) VALUES(?,?,?,?,?,?,?,?)";
                try (var ps = c.prepareStatement(insert)) {
                    ps.setLong(1, productId); ps.setString(2, type.name()); ps.setBigDecimal(3, quantity);
                    ps.setBigDecimal(4, previous); ps.setBigDecimal(5, next); ps.setLong(6, userId);
                    ps.setString(7, reason.trim()); ps.setString(8, reference == null ? "" : reference.trim());
                    if (ps.executeUpdate() != 1) throw new SQLException("No se pudo registrar el movimiento.");
                }
                try (var s = c.createStatement(); var rs = s.executeQuery("SELECT last_insert_rowid()")) {
                    if (!rs.next()) throw new SQLException("No se obtuvo el ID del movimiento.");
                    movementId = rs.getLong(1);
                }
                c.commit();
            } catch (SQLException | RuntimeException exception) {
                try { c.rollback(); } catch (SQLException rollback) { exception.addSuppressed(rollback); }
                throw exception;
            }
        } catch (SQLException e) { throw failure("actualizar existencias y registrar movimiento", e); }
        return findMovement(movementId).orElseThrow(() -> new IllegalStateException("El movimiento se guardó, pero no se pudo recuperar."));
    }

    private InventoryItem mapItem(ResultSet rs) throws SQLException {
        return new InventoryItem(rs.getLong("id"), rs.getString("internal_code"), rs.getString("barcode"), rs.getString("name"), rs.getString("category_name"), rs.getString("subcategory_name"), new BigDecimal(rs.getString("stock")), new BigDecimal(rs.getString("minimum_stock")), rs.getString("unit"));
    }
    private InventoryMovement mapMovement(ResultSet rs) throws SQLException {
        return new InventoryMovement(rs.getLong("id"), rs.getLong("product_id"), rs.getString("product_code"), rs.getString("product_name"), MovementType.valueOf(rs.getString("movement_type")), new BigDecimal(rs.getString("quantity")), new BigDecimal(rs.getString("previous_stock")), new BigDecimal(rs.getString("new_stock")), java.time.LocalDateTime.parse(rs.getString("occurred_at").replace(' ', 'T')), rs.getLong("user_id"), rs.getString("username"), rs.getString("display_name"), rs.getString("reason"), rs.getString("reference"));
    }
    private String escapeLike(String value) { return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"); }
    private IllegalStateException failure(String action, SQLException e) { return new IllegalStateException("Error al " + action + ". " + e.getMessage(), e); }
}

package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.ProductDao;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.Subcategory;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SqliteProductDao implements ProductDao {
    private static final String PRODUCT_SELECT = """
            SELECT p.*, c.name AS category_name, s.name AS subcategory_name
            FROM product p JOIN category c ON c.id = p.category_id
            LEFT JOIN subcategory s ON s.id = p.subcategory_id
            """;

    @Override public List<Category> findCategories(boolean activeOnly) {
        String sql = "SELECT id,name,description,active FROM category" + (activeOnly ? " WHERE active=1" : "") + " ORDER BY name COLLATE NOCASE";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql); var rs = ps.executeQuery()) {
            List<Category> rows = new ArrayList<>();
            while (rs.next()) rows.add(new Category(rs.getLong("id"), rs.getString("name"), rs.getString("description"), rs.getInt("active") == 1));
            return rows;
        } catch (SQLException e) { throw failure("consultar categorías", e); }
    }

    @Override public List<Subcategory> findSubcategories(long categoryId, boolean activeOnly) {
        String sql = "SELECT s.id,s.category_id,c.name AS category_name,s.name,s.description,s.active FROM subcategory s JOIN category c ON c.id=s.category_id WHERE s.category_id=?" + (activeOnly ? " AND s.active=1 AND c.active=1" : "") + " ORDER BY s.name COLLATE NOCASE";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql)) {
            ps.setLong(1, categoryId);
            try (var rs = ps.executeQuery()) {
                List<Subcategory> rows = new ArrayList<>();
                while (rs.next()) rows.add(mapSubcategory(rs));
                return rows;
            }
        } catch (SQLException e) { throw failure("consultar subcategorías", e); }
    }

    @Override public Category saveCategory(Category category) {
        String sql = category.id() == null
                ? "INSERT INTO category(name,description) VALUES(?,?)"
                : "UPDATE category SET name=?,description=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND active=1";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, category.name().trim()); ps.setString(2, clean(category.description()));
            if (category.id() != null) ps.setLong(3, category.id());
            if (ps.executeUpdate() != 1) throw new SQLException("La categoría ya no existe o está inactiva.");
            long id = category.id() == null ? generatedId(c) : category.id();
            return new Category(id, category.name().trim(), clean(category.description()), true);
        } catch (SQLException e) { throw failure("guardar categoría", e); }
    }

    @Override public void deactivateCategory(long id) {
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (var ps = c.prepareStatement("UPDATE category SET active=0,updated_at=CURRENT_TIMESTAMP WHERE id=? AND active=1")) { ps.setLong(1, id); if (ps.executeUpdate() == 0) throw new SQLException("La categoría ya no existe o está inactiva."); }
                try (var ps = c.prepareStatement("UPDATE subcategory SET active=0,updated_at=CURRENT_TIMESTAMP WHERE category_id=?")) { ps.setLong(1, id); ps.executeUpdate(); }
                try (var ps = c.prepareStatement("UPDATE product SET active=0,updated_at=CURRENT_TIMESTAMP WHERE category_id=?")) { ps.setLong(1, id); ps.executeUpdate(); }
                c.commit();
            } catch (SQLException e) { c.rollback(); throw e; }
        } catch (SQLException e) { throw failure("dar de baja categoría", e); }
    }

    @Override public void activateCategory(long id) { updateActiveState("category", id, true, "activar categoría"); }

    @Override public Subcategory saveSubcategory(Subcategory item) {
        String sql = item.id() == null ? "INSERT INTO subcategory(category_id,name,description) VALUES(?,?,?)" : "UPDATE subcategory SET category_id=?,name=?,description=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND active=1";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, item.categoryId()); ps.setString(2, item.name().trim()); ps.setString(3, clean(item.description()));
            if (item.id() != null) ps.setLong(4, item.id());
            if (ps.executeUpdate() != 1) throw new SQLException("La subcategoría ya no existe o está inactiva.");
            long id = item.id() == null ? generatedId(c) : item.id();
            return new Subcategory(id, item.categoryId(), item.categoryName(), item.name().trim(), clean(item.description()), true);
        } catch (SQLException e) { throw failure("guardar subcategoría", e); }
    }

    @Override public void deactivateSubcategory(long id) {
        updateActive("subcategory", id, "dar de baja subcategoría");
    }

    @Override public void activateSubcategory(long id) { updateActiveState("subcategory", id, true, "activar subcategoría"); }

    @Override public List<Product> findProducts(String search, Long categoryId, boolean activeOnly, String sortBy, boolean ascending) {
        String column = switch (sortBy == null ? "name" : sortBy) {
            case "code" -> "p.internal_code"; case "price" -> "p.sale_price"; case "stock" -> "p.stock"; case "created" -> "p.created_at"; default -> "p.name";
        };
        StringBuilder sql = new StringBuilder(PRODUCT_SELECT).append(" WHERE 1=1");
        if (activeOnly) sql.append(" AND p.active=1");
        if (search != null && !search.isBlank()) sql.append(" AND (p.name LIKE ? ESCAPE '\\' OR p.internal_code LIKE ? ESCAPE '\\' OR p.barcode LIKE ? ESCAPE '\\')");
        if (categoryId != null) sql.append(" AND p.category_id=?");
        sql.append(" ORDER BY ").append(column).append(ascending ? " ASC" : " DESC").append(",p.id ASC");
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (search != null && !search.isBlank()) {
                String term = "%" + escapeLike(search.trim()) + "%";
                ps.setString(i++, term); ps.setString(i++, term); ps.setString(i++, term);
            }
            if (categoryId != null) ps.setLong(i, categoryId);
            try (var rs = ps.executeQuery()) {
                List<Product> rows = new ArrayList<>(); while (rs.next()) rows.add(mapProduct(rs)); return rows;
            }
        } catch (SQLException e) { throw failure("buscar productos", e); }
    }

    @Override public Optional<Product> findProduct(long id) {
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(PRODUCT_SELECT + " WHERE p.id=?")) {
            ps.setLong(1, id); try (var rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapProduct(rs)) : Optional.empty(); }
        } catch (SQLException e) { throw failure("consultar producto", e); }
    }

    @Override public Product saveProduct(Product p) {
        String sql = p.id() == null
                ? "INSERT INTO product(internal_code,barcode,name,description,category_id,subcategory_id,purchase_price,sale_price,stock,minimum_stock,unit,image_path) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)"
                : "UPDATE product SET internal_code=?,barcode=?,name=?,description=?,category_id=?,subcategory_id=?,purchase_price=?,sale_price=?,stock=?,minimum_stock=?,unit=?,image_path=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND active=1";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            bindProduct(ps, p);
            if (p.id() != null) ps.setLong(13, p.id());
            if (ps.executeUpdate() != 1) throw new SQLException("El producto ya no existe o está inactivo.");
            long id = p.id() == null ? generatedId(c) : p.id();
            return findProduct(id).orElseThrow(() -> new SQLException("No se pudo recuperar el producto guardado."));
        } catch (SQLException e) { throw failure("guardar producto", e); }
    }

    @Override public void deactivateProduct(long id) { updateActive("product", id, "dar de baja producto"); }

    private void bindProduct(java.sql.PreparedStatement ps, Product p) throws SQLException {
        ps.setString(1, p.internalCode().trim()); ps.setString(2, emptyToNull(p.barcode())); ps.setString(3, p.name().trim()); ps.setString(4, clean(p.description()));
        ps.setLong(5, p.categoryId()); if (p.subcategoryId() == null) ps.setNull(6, java.sql.Types.BIGINT); else ps.setLong(6, p.subcategoryId());
        ps.setBigDecimal(7, p.purchasePrice()); ps.setBigDecimal(8, p.salePrice()); ps.setBigDecimal(9, p.stock()); ps.setBigDecimal(10, p.minimumStock());
        ps.setString(11, p.unit().trim()); ps.setString(12, emptyToNull(p.imagePath()));
    }

    private void updateActive(String table, long id, String action) {
        if (!List.of("product", "subcategory").contains(table)) throw new IllegalArgumentException("Tabla inválida.");
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement("UPDATE " + table + " SET active=0,updated_at=CURRENT_TIMESTAMP WHERE id=? AND active=1")) {
            ps.setLong(1, id); if (ps.executeUpdate() == 0) throw new SQLException("El registro ya no existe o está inactivo.");
        } catch (SQLException e) { throw failure(action, e); }
    }

    private void updateActiveState(String table, long id, boolean active, String action) {
        if (!List.of("category", "subcategory").contains(table)) throw new IllegalArgumentException("Tabla inválida.");
        String sql = "UPDATE " + table + " SET active=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND active=?";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql)) {
            ps.setInt(1, active ? 1 : 0); ps.setLong(2, id); ps.setInt(3, active ? 0 : 1);
            if (ps.executeUpdate() == 0) throw new SQLException("El registro ya no existe o ya tiene ese estado.");
        } catch (SQLException e) { throw failure(action, e); }
    }

    private Product mapProduct(ResultSet rs) throws SQLException {
        return new Product(rs.getLong("id"), rs.getString("internal_code"), rs.getString("barcode"), rs.getString("name"), rs.getString("description"),
                rs.getLong("category_id"), rs.getString("category_name"), nullableLong(rs, "subcategory_id"), rs.getString("subcategory_name"),
                new BigDecimal(rs.getString("purchase_price")), new BigDecimal(rs.getString("sale_price")), new BigDecimal(rs.getString("stock")),
                new BigDecimal(rs.getString("minimum_stock")), rs.getString("unit"), rs.getString("image_path"), rs.getInt("active") == 1,
                toLocalDateTime(rs.getString("created_at")), toLocalDateTime(rs.getString("updated_at")));
    }

    private Subcategory mapSubcategory(ResultSet rs) throws SQLException { return new Subcategory(rs.getLong("id"), rs.getLong("category_id"), rs.getString("category_name"), rs.getString("name"), rs.getString("description"), rs.getInt("active") == 1); }
    private Long nullableLong(ResultSet rs, String column) throws SQLException { long value = rs.getLong(column); return rs.wasNull() ? null : value; }
    private java.time.LocalDateTime toLocalDateTime(String value) { return value == null ? null : java.time.LocalDateTime.parse(value.replace(' ', 'T')); }
    private long generatedId(Connection c) throws SQLException { try (var s = c.createStatement(); var rs = s.executeQuery("SELECT last_insert_rowid()")) { if (!rs.next()) throw new SQLException("No se obtuvo ID generado."); return rs.getLong(1); } }
    private String clean(String value) { return value == null ? "" : value.trim(); }
    private String emptyToNull(String value) { String clean = clean(value); return clean.isEmpty() ? null : clean; }
    private String escapeLike(String value) { return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"); }
    private IllegalStateException failure(String action, SQLException e) {
        if (e.getMessage() != null && e.getMessage().toLowerCase().contains("unique constraint")) return new IllegalStateException("Ya existe un registro con ese nombre, código o código de barras.", e);
        return new IllegalStateException("Error al " + action + ".", e);
    }
}

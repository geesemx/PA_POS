package mx.com.bienestarpos.integration;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.dao.impl.SqliteDashboardDao;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.Product;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class SqliteDashboardDaoIntegrationTest {
    @TempDir Path tempDir;

    @AfterEach void clearDbPath() { System.clearProperty("bienestarpos.db.path"); }

    @Test void dashboardCountsActiveCatalogAndRealStockAlerts() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("dashboard.db").toString());
        DatabaseInitializer.initialize();
        SqliteProductDao products = new SqliteProductDao();
        Category category = products.saveCategory(new Category(null, "Abarrotes", "", true));
        Product rice = products.saveProduct(new Product(null, "DASH-001", null, "Arroz", "", category.id(), category.name(), null, null,
                new BigDecimal("10"), new BigDecimal("15"), BigDecimal.ZERO, new BigDecimal("2"), "Pieza", null, true, null, null));
        products.saveProduct(new Product(null, "DASH-002", null, "Frijol", "", category.id(), category.name(), null, null,
                new BigDecimal("12"), new BigDecimal("20"), BigDecimal.ZERO, new BigDecimal("3"), "Pieza", null, true, null, null));
        insertSale(rice.id());

        var snapshot = new SqliteDashboardDao().loadSnapshot(LocalDate.now());

        assertEquals(2L, snapshot.productCount());
        assertEquals(1L, snapshot.outOfStockCount());
        assertEquals(1L, snapshot.lowStockCount());
        assertEquals(0, new BigDecimal("30.00").compareTo(snapshot.todaySales()));
        assertEquals(1L, snapshot.saleCount());
        assertEquals("Frijol", snapshot.inventoryAlerts().getFirst().product());
        assertEquals("Arroz", snapshot.topProducts().getFirst().name());
        assertEquals("DASH-TEST", snapshot.recentSales().getFirst().ticket());
        assertEquals(1, snapshot.sales().size());
        assertEquals(2L, snapshot.topProducts().getFirst().quantity());
    }

    private void insertSale(long productId) {
        String soldAt = LocalDateTime.now().withNano(0).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        try (var connection = DatabaseConnection.getConnection()) {
            long userId;
            try (var ps = connection.prepareStatement("INSERT INTO app_user(username,password_hash,display_name,role) VALUES('dash-test','unused','Dashboard Test','ADMIN')")) { ps.executeUpdate(); }
            try (var ps = connection.prepareStatement("SELECT id FROM app_user WHERE username='dash-test'"); var rs = ps.executeQuery()) { rs.next(); userId = rs.getLong(1); }
            try (var ps = connection.prepareStatement("INSERT INTO sale(folio,idempotency_key,sold_at,cashier_user_id,subtotal,discount_total,total,status) VALUES('DASH-TEST','dash-test-key',?,?,30,0,30,'COMPLETED')")) {
                ps.setString(1, soldAt); ps.setLong(2, userId); ps.executeUpdate();
            }
            long saleId;
            try (var ps = connection.prepareStatement("SELECT id FROM sale WHERE folio='DASH-TEST'"); var rs = ps.executeQuery()) { rs.next(); saleId = rs.getLong(1); }
            try (var ps = connection.prepareStatement("INSERT INTO sale_line(sale_id,product_id,product_code,product_name,quantity,unit_price,discount_percent,subtotal,discount_amount,total) VALUES(?,?,'DASH-001','Arroz',2,15,0,30,0,30)")) { ps.setLong(1, saleId); ps.setLong(2, productId); ps.executeUpdate(); }
            try (var ps = connection.prepareStatement("INSERT INTO sale_payment(sale_id,payment_method,amount_received,change_amount) VALUES(?,'CASH',30,0)")) { ps.setLong(1, saleId); ps.executeUpdate(); }
            try (var ps = connection.prepareStatement("UPDATE product SET stock=2 WHERE id=?")) { ps.setLong(1, productId); ps.executeUpdate(); }
        } catch (java.sql.SQLException e) { throw new AssertionError(e); }
    }
}

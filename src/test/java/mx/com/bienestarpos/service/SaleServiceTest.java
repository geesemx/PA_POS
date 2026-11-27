package mx.com.bienestarpos.service;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteInventoryDao;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.MovementType;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.model.SaleLineRequest;
import mx.com.bienestarpos.model.Subcategory;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.util.CurrentSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class SaleServiceTest {
    @TempDir Path tempDir;
    private SqliteProductDao productDao;
    private SqliteSaleDao saleDao;
    private SaleService sales;
    private long productId;
    private User cashier;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("sales.db").toString());
        DatabaseInitializer.initialize();
        cashier = new AuthenticationService(new SqliteUserDao()).createFirstAdmin("cashier", "Cajera de prueba", "cajera-segura-123".toCharArray());
        CurrentSession.start(cashier);
        new mx.com.bienestarpos.service.CashService(new mx.com.bienestarpos.dao.impl.SqliteCashDao()).open(BigDecimal.ZERO, "Prueba");
        productDao = new SqliteProductDao();
        saleDao = new SqliteSaleDao();
        sales = new SaleService(productDao, saleDao);
        ProductService productService = new ProductService(productDao);
        Category category = productService.saveCategory(new Category(null, "Abarrotes", "", true));
        Subcategory subcategory = productService.saveSubcategory(new Subcategory(null, category.id(), category.name(), "Granos", "", true));
        Product product = productService.save(new Product(null, "ARR-01", "750001", "Arroz <extra>", "", category.id(), category.name(), subcategory.id(), subcategory.name(), new BigDecimal("10"), new BigDecimal("15.00"), BigDecimal.ZERO, BigDecimal.ZERO, "Pieza", null, true, null, null));
        productId = product.id();
        new InventoryService(new SqliteInventoryDao()).apply(productId, MovementType.ENTRY, new BigDecimal("10"), cashier.id(), "Saldo de prueba", "IN-1");
    }

    @AfterEach void tearDown() { CurrentSession.clear(); System.clearProperty("bienestarpos.db.path"); }

    @Test void completesSaleWithDetailsPaymentStockMovementAndReceipt() throws Exception {
        SaleReceipt receipt = sales.checkoutCashFromSession(List.of(new SaleLineRequest(productId, new BigDecimal("2"), new BigDecimal("10"))), new BigDecimal("30"), "checkout-1");
        assertTrue(receipt.folio().startsWith("BPOS-"));
        assertEquals("Cajera de prueba", receipt.cashierName());
        assertEquals(0, new BigDecimal("30.00").compareTo(receipt.subtotal()));
        assertEquals(0, new BigDecimal("3.00").compareTo(receipt.discountTotal()));
        assertEquals(0, new BigDecimal("27.00").compareTo(receipt.total()));
        assertEquals(0, new BigDecimal("3.00").compareTo(receipt.changeAmount()));
        assertEquals(0, new BigDecimal("8").compareTo(productDao.findProduct(productId).orElseThrow().stock()));
        assertEquals(2, new SqliteInventoryDao().findMovements("", null).size());
        assertEquals(MovementType.SALE, new SqliteInventoryDao().findMovements("", MovementType.SALE).getFirst().type());
        assertTrue(saleDao.findByIdempotencyKey("checkout-1").isPresent());
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
            assertEquals(1, count(statement, "sale")); assertEquals(1, count(statement, "sale_line")); assertEquals(1, count(statement, "sale_payment"));
            assertEquals(1, count(statement, "cash_movement WHERE movement_type='SALE'"));
        }
    }

    @Test void retriesWithSameIdempotencyKeyReturnOriginalSaleWithoutSecondCharge() {
        SaleReceipt first = sales.checkoutCashFromSession(List.of(new SaleLineRequest(productId, BigDecimal.ONE, BigDecimal.ZERO)), new BigDecimal("20"), "same-key");
        SaleReceipt retry = sales.checkoutCashFromSession(List.of(new SaleLineRequest(productId, BigDecimal.TEN, BigDecimal.ZERO)), BigDecimal.ZERO, "same-key");
        assertEquals(first.id(), retry.id());
        assertEquals(first.folio(), retry.folio());
        assertEquals(0, new BigDecimal("9").compareTo(productDao.findProduct(productId).orElseThrow().stock()));
    }

    @Test void rollsBackSaleStockAndMovementIfAnyPartFails() throws Exception {
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER fail_sale_line BEFORE INSERT ON sale_line BEGIN SELECT RAISE(ABORT, 'forced test failure'); END");
        }
        assertThrows(IllegalStateException.class, () -> sales.checkoutCashFromSession(List.of(new SaleLineRequest(productId, new BigDecimal("2"), BigDecimal.ZERO)), new BigDecimal("40"), "rollback-key"));
        assertEquals(0, new BigDecimal("10").compareTo(productDao.findProduct(productId).orElseThrow().stock()));
        assertEquals(1, new SqliteInventoryDao().findMovements("", null).size());
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
            assertEquals(0, count(statement, "sale")); assertEquals(0, count(statement, "sale_line")); assertEquals(0, count(statement, "sale_payment"));
            assertEquals(0, count(statement, "cash_movement WHERE movement_type='SALE'"));
        }
    }

    @Test void refusesUnderpaymentAndInsufficientStock() {
        assertThrows(IllegalArgumentException.class, () -> sales.checkoutCashFromSession(List.of(new SaleLineRequest(productId, BigDecimal.ONE, BigDecimal.ZERO)), new BigDecimal("14"), "underpay"));
        assertThrows(IllegalArgumentException.class, () -> sales.checkoutCashFromSession(List.of(new SaleLineRequest(productId, new BigDecimal("11"), BigDecimal.ZERO)), new BigDecimal("200"), "nostock"));
        assertEquals(0, new BigDecimal("10").compareTo(productDao.findProduct(productId).orElseThrow().stock()));
    }

    private int count(java.sql.Statement statement, String table) throws Exception {
        try (var result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) { assertTrue(result.next()); return result.getInt(1); }
    }
}

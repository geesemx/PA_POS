package mx.com.bienestarpos.service;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteInventoryDao;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.dao.impl.SqliteReturnDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.util.CurrentSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class SalesAndReturnServiceTest {
    @TempDir Path tempDir;
    private SqliteProductDao products;
    private SqliteSaleDao saleDao;
    private SqliteReturnDao returnDao;
    private SaleService sales;
    private ReturnService returns;
    private SalesHistoryService history;
    private User cashier;
    private long productId;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("history-returns.db").toString());
        DatabaseInitializer.initialize();
        cashier = new AuthenticationService(new SqliteUserDao()).createFirstAdmin("cashier", "Cajera de prueba", "cajera-segura-123".toCharArray());
        CurrentSession.start(cashier);
        products = new SqliteProductDao(); saleDao = new SqliteSaleDao(); returnDao = new SqliteReturnDao();
        sales = new SaleService(products, saleDao); returns = new ReturnService(returnDao); history = new SalesHistoryService(saleDao);
        ProductService catalog = new ProductService(products);
        Category category = catalog.saveCategory(new Category(null, "Abarrotes", "", true));
        Product product = catalog.save(new Product(null, "ARR-01", "750001", "Arroz", "", category.id(), category.name(), null, null, new BigDecimal("10"), new BigDecimal("15.00"), BigDecimal.ZERO, BigDecimal.ZERO, "Pieza", null, true, null, null));
        productId = product.id();
        new InventoryService(new SqliteInventoryDao()).apply(productId, MovementType.ENTRY, new BigDecimal("10"), cashier.id(), "Inventario inicial", "IN-1");
    }

    @AfterEach void tearDown() { CurrentSession.clear(); System.clearProperty("bienestarpos.db.path"); }

    private SaleReceipt createSale() { return sales.checkoutCashFromSession(List.of(new SaleLineRequest(productId, new BigDecimal("3"), BigDecimal.ZERO)), new BigDecimal("50"), "sale-for-return"); }
    private long originalLineId(long saleId) throws Exception {
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement("SELECT id FROM sale_line WHERE sale_id=?")) {
            statement.setLong(1, saleId);
            try (var result = statement.executeQuery()) { assertTrue(result.next()); return result.getLong(1); }
        }
    }

    @Test void historySearchesByFolioCashierDateAndPaymentAndLoadsOriginalDetails() {
        SaleReceipt receipt = createSale();
        var result = history.search(new SaleSearchFilter(receipt.folio(), LocalDate.now(), LocalDate.now(), PaymentMethod.CASH));
        assertEquals(1, result.size());
        assertEquals("Cajera de prueba", result.getFirst().cashierName());
        assertEquals(1, result.getFirst().itemCount());
        assertEquals(receipt.id(), history.details(result.getFirst().id()).id());
        assertEquals(1, history.search(new SaleSearchFilter("cashier", null, null, null)).size());
        assertTrue(history.search(new SaleSearchFilter("missing", null, null, null)).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> history.search(new SaleSearchFilter("", LocalDate.now(), LocalDate.now().minusDays(1), null)));
    }

    @Test void supportsPartialThenFullReturnAndOnlyRestocksAcceptedCondition() throws Exception {
        SaleReceipt sale = createSale();
        long saleLineId = originalLineId(sale.id());

        ReturnReceipt partial = returns.process(sale.id(), "Empaque íntegro", List.of(new ReturnLineRequest(saleLineId, BigDecimal.ONE, ReturnDisposition.RESTOCK)));
        assertEquals(sale.folio(), partial.originalSaleFolio()); assertEquals(0, new BigDecimal("15.00").compareTo(partial.totalRefund()));
        assertEquals(0, new BigDecimal("8").compareTo(products.findProduct(productId).orElseThrow().stock()));
        assertEquals(0, new BigDecimal("2").compareTo(returnDao.findReturnableLines(sale.id()).getFirst().returnableQuantity()));
        assertEquals(0, new BigDecimal("30.00").compareTo(returnDao.findReturnableLines(sale.id()).getFirst().remainingRefund()));

        ReturnReceipt remainder = returns.process(sale.id(), "Producto dañado", List.of(new ReturnLineRequest(saleLineId, new BigDecimal("2"), ReturnDisposition.DISCARD)));
        assertEquals(0, new BigDecimal("30.00").compareTo(remainder.totalRefund()));
        assertEquals(0, new BigDecimal("8").compareTo(products.findProduct(productId).orElseThrow().stock()), "discarded goods must not increase stock");
        assertEquals(0, BigDecimal.ZERO.compareTo(returnDao.findReturnableLines(sale.id()).getFirst().returnableQuantity()));
        assertEquals(0, BigDecimal.ZERO.compareTo(returnDao.findReturnableLines(sale.id()).getFirst().remainingRefund()));
        assertEquals(2, returns.history(sale.id()).size());
        assertEquals(3, new SqliteInventoryDao().findMovements("", null).size(), "entry + sale + one restocked return");
        assertEquals(1, returnDao.findBySaleId(sale.id()).get(1).lines().size());
        assertFalse(remainder.lines().getFirst().disposition() == ReturnDisposition.RESTOCK);
        assertThrows(IllegalArgumentException.class, () -> returns.process(sale.id(), "Duplicada", List.of(new ReturnLineRequest(saleLineId, BigDecimal.ONE, ReturnDisposition.RESTOCK))));
    }

    @Test void rejectsInvalidSaleLineQuantityAndReason() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> returns.process(999, "No existe", List.of(new ReturnLineRequest(1, BigDecimal.ONE, ReturnDisposition.RESTOCK))));
        SaleReceipt sale = createSale();
        long finalSaleLineId = originalLineId(sale.id());
        assertThrows(IllegalArgumentException.class, () -> returns.process(sale.id(), "  ", List.of(new ReturnLineRequest(finalSaleLineId, BigDecimal.ONE, ReturnDisposition.RESTOCK))));
        assertThrows(IllegalArgumentException.class, () -> returns.process(sale.id(), "Motivo válido", List.of(new ReturnLineRequest(finalSaleLineId, new BigDecimal("4"), ReturnDisposition.RESTOCK))));
    }

    @Test void rollsBackReturnHeaderLineAndStockWhenMovementInsertFails() throws Exception {
        SaleReceipt sale = createSale();
        long saleLineId = originalLineId(sale.id());
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) { statement.execute("CREATE TRIGGER fail_return_movement BEFORE INSERT ON inventory_movement WHEN NEW.movement_type='RETURN' BEGIN SELECT RAISE(ABORT,'forced return failure'); END"); }
        assertThrows(IllegalStateException.class, () -> returns.process(sale.id(), "Prueba de rollback", List.of(new ReturnLineRequest(saleLineId, BigDecimal.ONE, ReturnDisposition.RESTOCK))));
        assertEquals(0, new BigDecimal("7").compareTo(products.findProduct(productId).orElseThrow().stock()));
        assertTrue(returnDao.findBySaleId(sale.id()).isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(returnDao.findReturnableLines(sale.id()).getFirst().previouslyReturned()));
        assertEquals(2, new SqliteInventoryDao().findMovements("", null).size());
    }
}

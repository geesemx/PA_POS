package mx.com.bienestarpos.service;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteAnalyticsDao;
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
class AnalyticsServiceTest {
    @TempDir Path tempDir;
    private Product product;
    private User user;
    private AnalyticsService analytics;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("analytics.db").toString());
        DatabaseInitializer.initialize();
        user = new AuthenticationService(new SqliteUserDao()).createFirstAdmin("analyst", "Analista", "analisis-seguro-123".toCharArray());
        CurrentSession.start(user);
        new mx.com.bienestarpos.service.CashService(new mx.com.bienestarpos.dao.impl.SqliteCashDao()).open(BigDecimal.ZERO, "Prueba");
        ProductService catalog = new ProductService(new SqliteProductDao());
        Category category = catalog.saveCategory(new Category(null, "Despensa", "", true));
        product = catalog.save(new Product(null, "DES-1", "", "Frijol", "", category.id(), category.name(), null, null,
                new BigDecimal("10"), new BigDecimal("20"), BigDecimal.ZERO, new BigDecimal("3"), "pieza", null, true, null, null));
        new InventoryService(new SqliteInventoryDao()).apply(product.id(), MovementType.ENTRY, new BigDecimal("5"), user.id(), "Stock inicial", "TEST-1");
        analytics = new AnalyticsService(new SqliteAnalyticsDao());
    }

    @AfterEach void tearDown() { CurrentSession.clear(); System.clearProperty("bienestarpos.db.path"); }

    @Test void usesSalesReturnsAndStockAndComputesTransparentReplenishmentSuggestion() {
        new SaleService(new SqliteProductDao(), new SqliteSaleDao()).checkoutCashFromSession(
                List.of(new SaleLineRequest(product.id(), new BigDecimal("5"), BigDecimal.ZERO)), new BigDecimal("100"), "analytics-sale-1");
        AnalyticsSnapshot snapshot = analytics.analyze(new AnalyticsFilter(LocalDate.now().minusDays(13), LocalDate.now()));
        ProductAnalysis row = snapshot.products().getFirst();
        assertEquals(new BigDecimal("100"), snapshot.grossSales());
        assertEquals(1, snapshot.transactionCount());
        assertEquals(0, new BigDecimal("5").compareTo(row.quantitySold()));
        assertEquals(0, new BigDecimal("0.0").compareTo(row.coverageDays()));
        assertEquals(0, new BigDecimal("5").compareTo(row.suggestedPurchase()));
        assertTrue(row.recommendation().contains("Agotado"));
        assertFalse(snapshot.trend().isEmpty());

        long saleLineId;
        try (var connection = mx.com.bienestarpos.config.DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("SELECT id FROM sale_line WHERE product_id=?")) {
            statement.setLong(1, product.id());
            try (var result = statement.executeQuery()) { assertTrue(result.next()); saleLineId = result.getLong(1); }
        } catch (Exception exception) { throw new IllegalStateException(exception); }
        new ReturnService(new SqliteReturnDao()).process(1, "Devolución de prueba", List.of(new ReturnLineRequest(saleLineId, BigDecimal.ONE, ReturnDisposition.DISCARD)), mx.com.bienestarpos.model.RefundMethod.CASH);
        AnalyticsSnapshot afterReturn = analytics.analyze(new AnalyticsFilter(LocalDate.now().minusDays(13), LocalDate.now()));
        assertEquals(new BigDecimal("20"), afterReturn.returnedAmount());
        assertEquals(new BigDecimal("80"), afterReturn.netSales());
    }

    @Test void doesNotInventDemandOrCoverageWithoutACompleteDateInterval() {
        AnalyticsSnapshot snapshot = analytics.analyze(new AnalyticsFilter(null, null));
        ProductAnalysis row = snapshot.products().getFirst();
        assertNull(row.coverageDays());
        assertEquals(BigDecimal.ZERO, row.quantitySold());
        assertTrue(row.dataQuality().contains("Base limitada"));
        assertEquals(BigDecimal.ZERO, row.suggestedPurchase());
    }

    @Test void recommendsConfiguredMinimumWhenStockIsAtOrBelowThresholdWithoutSales() {
        new InventoryService(new SqliteInventoryDao()).apply(product.id(), MovementType.EXIT, new BigDecimal("2"), user.id(), "Salida", "TEST-2");
        AnalyticsSnapshot snapshot = analytics.analyze(new AnalyticsFilter(LocalDate.now().minusDays(29), LocalDate.now()));
        ProductAnalysis row = snapshot.products().getFirst();
        assertEquals(new BigDecimal("3"), row.stock());
        assertEquals(BigDecimal.ZERO, row.quantitySold());
        assertEquals(BigDecimal.ZERO, row.suggestedPurchase());
        assertTrue(row.rotation().contains("Sin ventas"));
    }

    @Test void rejectsReversedDateIntervals() {
        assertThrows(IllegalArgumentException.class, () -> analytics.analyze(new AnalyticsFilter(LocalDate.now(), LocalDate.now().minusDays(1))));
    }
}

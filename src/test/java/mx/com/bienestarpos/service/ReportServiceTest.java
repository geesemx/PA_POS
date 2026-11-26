package mx.com.bienestarpos.service;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteInventoryDao;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.dao.impl.SqliteReportDao;
import mx.com.bienestarpos.dao.impl.SqliteReturnDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.util.CurrentSession;
import mx.com.bienestarpos.util.ReportPreviewRenderer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class ReportServiceTest {
    @TempDir Path tempDir;
    private SqliteReportDao reportDao;
    private ReportService reports;
    private ReportFilter filter;
    private long categoryId;
    private long subcategoryId;
    private long userId;
    private String originalHeadless;

    @BeforeEach void setUp() {
        originalHeadless = System.getProperty("java.awt.headless");
        System.setProperty("java.awt.headless", "true");
        System.setProperty("bienestarpos.db.path", tempDir.resolve("reports.db").toString());
        DatabaseInitializer.initialize();
        User cashier = new AuthenticationService(new SqliteUserDao()).createFirstAdmin("reportuser", "Cajero Reporte", "reporte-seguro-123".toCharArray());
        CurrentSession.start(cashier); userId = cashier.id();
        var products = new SqliteProductDao(); var catalog = new ProductService(products);
        Category category = catalog.saveCategory(new Category(null, "Abarrotes", "", true)); categoryId = category.id();
        Subcategory subcategory = catalog.saveSubcategory(new Subcategory(null, categoryId, category.name(), "Granos", "", true)); subcategoryId = subcategory.id();
        Product product = catalog.save(new Product(null, "ARR-01", "750001", "Arroz", "", categoryId, category.name(), subcategoryId, subcategory.name(), new BigDecimal("10"), new BigDecimal("15.00"), BigDecimal.ZERO, new BigDecimal("5"), "Pieza", null, true, null, null));
        new InventoryService(new SqliteInventoryDao()).apply(product.id(), MovementType.ENTRY, new BigDecimal("6"), userId, "Existencia de prueba", "ENT-1");
        var saleDao = new SqliteSaleDao(); var sale = new SaleService(products, saleDao).checkoutCashFromSession(List.of(new SaleLineRequest(product.id(), new BigDecimal("2"), BigDecimal.ZERO)), new BigDecimal("40"), "report-sale");
        long saleLineId;
        try (var connection = mx.com.bienestarpos.config.DatabaseConnection.getConnection(); var statement = connection.prepareStatement("SELECT id FROM sale_line WHERE sale_id=?")) {
            statement.setLong(1, sale.id()); try (var result = statement.executeQuery()) { assertTrue(result.next()); saleLineId = result.getLong(1); }
        } catch (Exception exception) { throw new IllegalStateException(exception); }
        new ReturnService(new SqliteReturnDao()).process(sale.id(), "Cambio solicitado", List.of(new ReturnLineRequest(saleLineId, BigDecimal.ONE, ReturnDisposition.RESTOCK)));
        reportDao = new SqliteReportDao(); reports = new ReportService(reportDao);
        filter = new ReportFilter(LocalDate.now(), LocalDate.now(), categoryId, subcategoryId, userId, 10);
    }

    @AfterEach void tearDown() {
        CurrentSession.clear(); System.clearProperty("bienestarpos.db.path");
        if (originalHeadless == null) System.clearProperty("java.awt.headless"); else System.setProperty("java.awt.headless", originalHeadless);
    }

    @Test void everyReportCompilesFillsRendersAndExportsPdfFromRealSqlData() {
        assertEquals(ReportDefinition.values().length, 13);
        for (ReportDefinition definition : ReportDefinition.values()) {
            GeneratedReport generated = reports.generate(definition, filter);
            assertNotNull(generated.document(), definition.title());
            assertTrue(generated.document().getPages().size() > 0, definition.title());
            assertFalse(generated.rows().isEmpty(), definition.title() + " should have rows for this fixture");
            byte[] pdf = reports.exportPdf(generated);
            assertTrue(new String(pdf, 0, 4, StandardCharsets.US_ASCII).startsWith("%PDF"), definition.title());
        }
    }

    @Test void filtersAndLookupsAreLoadedFromTheConnectedDatabase() {
        assertTrue(reportDao.categories().stream().anyMatch(option -> option.id() == categoryId));
        assertTrue(reportDao.subcategories(categoryId).stream().anyMatch(option -> option.id() == subcategoryId));
        assertTrue(reportDao.users().stream().anyMatch(option -> option.id() == userId));
        var inventory = reports.generate(ReportDefinition.INVENTORY_GENERAL, filter);
        assertEquals(1, inventory.rows().size());
        assertEquals("Arroz", inventory.rows().getFirst().item());
        assertEquals(0, new BigDecimal("5").compareTo(inventory.rows().getFirst().quantity()));
        assertThrows(IllegalArgumentException.class, () -> reports.generate(ReportDefinition.INVENTORY_GENERAL,
                new ReportFilter(LocalDate.now(), LocalDate.now().minusDays(1), null, null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> reports.generate(ReportDefinition.TOP_PRODUCTS,
                new ReportFilter(null, null, null, null, null, 0)));
    }

    @Test void rendersJasperPrintPagesAsPngForJavaFxPreview() {
        GeneratedReport generated = reports.generate(ReportDefinition.INVENTORY_GENERAL, filter);
        List<byte[]> pages = ReportPreviewRenderer.renderPngPages(generated.document(), 0.8f);
        assertFalse(pages.isEmpty());
        assertEquals(0x89, pages.getFirst()[0] & 0xff);
        assertEquals('P', pages.getFirst()[1]);
        assertTrue(pages.getFirst().length > 1000);
    }

    @Test void emptyFilterResultsProduceAValidNoDataReportWithoutFabricatedRows() {
        ReportFilter future = new ReportFilter(LocalDate.now().plusDays(20), LocalDate.now().plusDays(30), null, null, null, 20);
        GeneratedReport generated = reports.generate(ReportDefinition.SALES_PERIOD, future);
        assertTrue(generated.rows().isEmpty());
        assertEquals(1, generated.document().getPages().size());
        assertTrue(reports.exportPdf(generated).length > 1000);
    }
}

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

    @Test void recordsCardOnlyAndMixedPaymentsWithCashNetOfChange() throws Exception {
        var mixed=sales.checkoutFromSession(List.of(new SaleLineRequest(productId,new BigDecimal("2"),BigDecimal.ZERO)),List.of(
                new mx.com.bienestarpos.model.PaymentAllocation(mx.com.bienestarpos.model.PaymentMethod.CASH,new BigDecimal("10.00"),new BigDecimal("12.00"),new BigDecimal("2.00"),""),
                new mx.com.bienestarpos.model.PaymentAllocation(mx.com.bienestarpos.model.PaymentMethod.CARD,new BigDecimal("20.00"),new BigDecimal("20.00"),BigDecimal.ZERO,"AUTH-42")),"mixed-key");
        assertEquals(mx.com.bienestarpos.model.PaymentMethod.MIXED,mixed.paymentMethod());
        assertEquals(2,mixed.payments().size());assertEquals(0,new BigDecimal("32.00").compareTo(mixed.amountReceived()));
        assertEquals(0,new BigDecimal("2.00").compareTo(mixed.changeAmount()));
        assertEquals("AUTH-42",mixed.payments().get(1).reference());
        var card=sales.checkoutFromSession(List.of(new SaleLineRequest(productId,BigDecimal.ONE,BigDecimal.ZERO)),List.of(
                new mx.com.bienestarpos.model.PaymentAllocation(mx.com.bienestarpos.model.PaymentMethod.CARD,new BigDecimal("15.00"),new BigDecimal("15.00"),BigDecimal.ZERO,"AUTH-43")),"card-key");
        assertEquals(mx.com.bienestarpos.model.PaymentMethod.CARD,card.paymentMethod());
        assertEquals(2,saleDao.findSales(new mx.com.bienestarpos.model.SaleSearchFilter("",null,null,mx.com.bienestarpos.model.PaymentMethod.CARD)).size());
        try(var connection=DatabaseConnection.getConnection();var statement=connection.createStatement();
            var result=statement.executeQuery("SELECT payment_method,cash_amount,card_amount,cash_received,change_amount FROM sale_payment WHERE sale_id="+mixed.id())){
            assertTrue(result.next());assertEquals("MIXED",result.getString(1));assertEquals(0,new BigDecimal("10.00").compareTo(result.getBigDecimal(2)));
            assertEquals(0,new BigDecimal("20.00").compareTo(result.getBigDecimal(3)));assertEquals(0,new BigDecimal("12.00").compareTo(result.getBigDecimal(4)));
            assertEquals(0,new BigDecimal("2.00").compareTo(result.getBigDecimal(5)));
        }
        assertEquals(0,new BigDecimal("10.00").compareTo(new CashService(new mx.com.bienestarpos.dao.impl.SqliteCashDao()).snapshot().orElseThrow().expectedCash()));
        var cut=new CashService(new mx.com.bienestarpos.dao.impl.SqliteCashDao()).cutX();
        assertTrue(cut.snapshotJson().contains("\"totalVentas\":45"),cut.snapshotJson());assertTrue(cut.snapshotJson().contains("\"ventasEfectivo\":10"),cut.snapshotJson());assertTrue(cut.snapshotJson().contains("\"ventasTarjeta\":35"),cut.snapshotJson());
        try(var connection=DatabaseConnection.getConnection();var statement=connection.createStatement()){
            assertEquals(1,count(statement,"cash_movement WHERE movement_type='SALE'"));
        }
    }

    @Test void rejectsPaymentAllocationsThatDoNotExactlyCoverSale() {
        assertThrows(IllegalArgumentException.class,()->sales.checkoutFromSession(List.of(new SaleLineRequest(productId,BigDecimal.ONE,BigDecimal.ZERO)),List.of(
                new mx.com.bienestarpos.model.PaymentAllocation(mx.com.bienestarpos.model.PaymentMethod.CARD,new BigDecimal("10.00"),new BigDecimal("10.00"),BigDecimal.ZERO,"")),"partial-payment"));
        assertThrows(IllegalArgumentException.class,()->sales.checkoutFromSession(List.of(new SaleLineRequest(productId,BigDecimal.ONE,BigDecimal.ZERO)),List.of(
                new mx.com.bienestarpos.model.PaymentAllocation(mx.com.bienestarpos.model.PaymentMethod.CASH,new BigDecimal("15.00"),new BigDecimal("15.00"),BigDecimal.ZERO,""),
                new mx.com.bienestarpos.model.PaymentAllocation(mx.com.bienestarpos.model.PaymentMethod.CARD,new BigDecimal("1.00"),new BigDecimal("1.00"),BigDecimal.ZERO,"")),"overpayment"));
        assertTrue(saleDao.findSales(new mx.com.bienestarpos.model.SaleSearchFilter("",null,null,null)).isEmpty());
    }

    @Test void refusesSaleWhenAuthenticatedUserDoesNotOwnTheOpenCashTurn() throws Exception {
        CurrentSession.start(new User(999,"other.cashier","Otro cajero","ADMIN"));
        assertThrows(IllegalStateException.class,()->sales.checkoutCashFromSession(
                List.of(new SaleLineRequest(productId,BigDecimal.ONE,BigDecimal.ZERO)),new BigDecimal("20"),"foreign-cash-session"));
        try(var connection=DatabaseConnection.getConnection();var statement=connection.createStatement()){
            assertEquals(0,count(statement,"sale"));
            assertEquals(0,count(statement,"cash_movement WHERE movement_type='SALE'"));
        }
    }

    private int count(java.sql.Statement statement, String table) throws Exception {
        try (var result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) { assertTrue(result.next()); return result.getInt(1); }
    }
}

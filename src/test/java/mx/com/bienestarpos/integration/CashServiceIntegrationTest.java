package mx.com.bienestarpos.integration;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteCashDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.CashMovementType;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.service.CashService;
import mx.com.bienestarpos.util.CurrentSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class CashServiceIntegrationTest {
    @TempDir Path tempDir;
    private CashService service;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("cash.db").toString());
        DatabaseInitializer.initialize();
        CurrentSession.start(new AuthenticationService(new SqliteUserDao()).createFirstAdmin("cash.admin", "Admin", "cash-admin-pass".toCharArray()));
        service = new CashService(new SqliteCashDao());
    }
    @AfterEach void tearDown() { CurrentSession.clear(); System.clearProperty("bienestarpos.db.path"); }

    @Test void openingAndMovementsPersistAndAreAuditedAndImmutable() throws Exception {
        var opened = service.open(BigDecimal.ZERO, "Fondo de apertura vacío");
        assertEquals("OPEN", opened.status().name());
        assertEquals(0, opened.openingFund().compareTo(BigDecimal.ZERO));
        assertEquals(1, service.movements(opened.id()).size());
        assertEquals(CashMovementType.OPENING, service.movements(opened.id()).getFirst().type());
        assertEquals(0, service.movements(opened.id()).getFirst().amount().compareTo(BigDecimal.ZERO));
        assertThrows(IllegalStateException.class, () -> service.open(new BigDecimal("10.00"), "Duplicada"));

        var incoming = service.cashIn(new BigDecimal("20.00"), "Reposición", "Cambio para caja");
        assertEquals(CashMovementType.CASH_IN, incoming.type());
        service.cashOut(new BigDecimal("20.00"), "Retiro", "Resguardo");
        assertThrows(IllegalArgumentException.class, () -> service.cashOut(new BigDecimal("0.01"), "Retiro", "Excede efectivo"));
        assertEquals(3, service.movements(opened.id()).size());
        try (var c = mx.com.bienestarpos.config.DatabaseConnection.getConnection(); var s = c.createStatement();
             var r = s.executeQuery("SELECT COUNT(*) FROM cash_audit WHERE session_id=" + opened.id())) {
            assertTrue(r.next()); assertEquals(3, r.getInt(1));
        }
        assertThrows(java.sql.SQLException.class, () -> {
            try (var c = mx.com.bienestarpos.config.DatabaseConnection.getConnection(); var s = c.createStatement()) {
                s.executeUpdate("DELETE FROM cash_movement WHERE id=" + incoming.id());
            }
        });
    }

    @Test void validatesMoneyAndRequiresOpenTurn() {
        assertThrows(IllegalArgumentException.class, () -> service.open(new BigDecimal("-1.00"), ""));
        assertThrows(IllegalStateException.class, () -> service.cashOut(new BigDecimal("1.00"), "Retiro", ""));
        assertThrows(IllegalArgumentException.class, () -> service.open(new BigDecimal("1.001"), ""));
    }

    @Test void openingDenominationBreakdownIsValidatedPersistedAndImmutable() throws Exception {
        var denominations=service.denominations();
        var breakdown=java.util.List.of(
                new mx.com.bienestarpos.model.CashCountLine("B100","Billete $100",new BigDecimal("100.00"),2),
                new mx.com.bienestarpos.model.CashCountLine("B50","Billete $50",new BigDecimal("50.00"),1));
        assertThrows(IllegalArgumentException.class,()->service.open(new BigDecimal("100.00"),"No coincide",breakdown));
        assertTrue(service.current().isEmpty());
        assertThrows(IllegalArgumentException.class,()->service.open(new BigDecimal("250.00"),"Código/valor no válido",
                java.util.List.of(new mx.com.bienestarpos.model.CashCountLine("B100", "Billete",new BigDecimal("20.00"),1))));

        var opened=service.open(new BigDecimal("250.00"),"Fondo contado",breakdown);
        try(var connection=mx.com.bienestarpos.config.DatabaseConnection.getConnection();
            var statement=connection.prepareStatement("SELECT denomination_code,quantity,subtotal FROM cash_opening_count_detail WHERE session_id=? ORDER BY denomination_value DESC")){
            statement.setLong(1,opened.id());try(var rows=statement.executeQuery()){
                assertTrue(rows.next());assertEquals("B100",rows.getString(1));assertEquals(2,rows.getInt(2));assertEquals(0,new BigDecimal("200.00").compareTo(rows.getBigDecimal(3)));
                assertTrue(rows.next());assertEquals("B50",rows.getString(1));assertEquals(1,rows.getInt(2));assertEquals(0,new BigDecimal("50.00").compareTo(rows.getBigDecimal(3)));
                assertFalse(rows.next());
            }
        }
        assertThrows(java.sql.SQLException.class,()->{
            try(var connection=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var statement=connection.createStatement()){
                statement.executeUpdate("UPDATE cash_opening_count_detail SET quantity=9 WHERE session_id="+opened.id());
            }
        });
        assertThrows(java.sql.SQLException.class,()->{
            try(var connection=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var statement=connection.createStatement()){
                statement.executeUpdate("DELETE FROM cash_opening_count_detail WHERE session_id="+opened.id());
            }
        });
        assertEquals(0,new BigDecimal("250.00").compareTo(service.snapshot().orElseThrow().expectedCash()));
    }

    @Test void failedOpeningAuditRollsBackSessionMovementAndDenominationBreakdown() throws Exception {
        var breakdown=java.util.List.of(new mx.com.bienestarpos.model.CashCountLine("B100","Billete $100",new BigDecimal("100.00"),1));
        try(var connection=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var statement=connection.createStatement()){
            statement.execute("CREATE TRIGGER fail_cash_open_audit BEFORE INSERT ON cash_audit WHEN NEW.action='OPEN' BEGIN SELECT RAISE(ABORT,'forced opening audit failure'); END");
        }
        assertThrows(RuntimeException.class,()->service.open(new BigDecimal("100.00"),"Fondo",breakdown));
        assertTrue(service.current().isEmpty());
        try(var connection=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var statement=connection.createStatement();
            var rows=statement.executeQuery("SELECT (SELECT COUNT(*) FROM cash_session),(SELECT COUNT(*) FROM cash_movement),(SELECT COUNT(*) FROM cash_opening_count_detail)")){
            assertTrue(rows.next());assertEquals(0,rows.getInt(1));assertEquals(0,rows.getInt(2));assertEquals(0,rows.getInt(3));
        }
    }

    @Test void multipleXReportsArePersistedWithoutClosingOrResettingCash() {
        var opened=service.open(new BigDecimal("100.00"),"Apertura");
        service.cashIn(new BigDecimal("25.00"),"Cambio","Refuerzo");
        var first=service.cutX();
        var second=service.cutX();
        assertNotEquals(first.folio(),second.folio());
        assertTrue(first.snapshotJson().contains("\"efectivoEsperado\":125.00"));
        assertEquals(2,service.xReports(opened.id()).size());
        assertEquals("OPEN",service.current().orElseThrow().status().name());
        assertEquals(0,new BigDecimal("125.00").compareTo(service.snapshot().orElseThrow().expectedCash()));
    }

    @Test void zClosePersistsDenominationCountAndPermanentlyClosesTurn() {
        var opened=service.open(new BigDecimal("100.00"),"Fondo");
        service.cashIn(new BigDecimal("25.00"),"Cambio","Reposición");
        var counts=service.denominations().stream().map(d->new mx.com.bienestarpos.model.CashCountLine(d.denominationCode(),d.label(),d.value(),switch(d.denominationCode()){case "B100"->1;case "B20"->1;case "M5"->1;default->0;})).toList();
        var report=service.closeZ(counts,"");
        assertEquals(0,new BigDecimal("125.00").compareTo(report.expectedCash()));
        assertEquals(0,new BigDecimal("125.00").compareTo(report.countedCash()));
        assertEquals(0,BigDecimal.ZERO.compareTo(report.difference()));
        assertEquals(12,report.countLines().size());
        assertTrue(service.current().isEmpty());
        assertEquals(1,service.history().zReports().size());
        assertThrows(IllegalStateException.class,()->service.cashIn(BigDecimal.ONE,"Cambio","Después del cierre"));
        assertThrows(IllegalStateException.class,()->service.closeZ(counts,""));
        try(var c=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var s=c.prepareStatement("SELECT COUNT(*) FROM cash_count_detail WHERE z_report_id=?")){
            s.setLong(1,report.id());try(var r=s.executeQuery()){assertTrue(r.next());assertEquals(12,r.getInt(1));}
        }catch(Exception e){throw new AssertionError(e);}
        try(var c=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var s=c.createStatement()){
            assertThrows(java.sql.SQLException.class,()->s.executeUpdate("UPDATE cash_session SET status='OPEN' WHERE id="+opened.id()));
            assertThrows(java.sql.SQLException.class,()->s.executeUpdate("DELETE FROM cash_z_report WHERE id="+report.id()));
            assertThrows(java.sql.SQLException.class,()->s.executeUpdate("DELETE FROM cash_count_detail WHERE z_report_id="+report.id()));
            assertThrows(java.sql.SQLException.class,()->s.executeUpdate("INSERT INTO cash_movement(session_id,movement_type,amount,user_id,occurred_at,concept) VALUES("+opened.id()+",'CASH_IN',1,"+mx.com.bienestarpos.util.CurrentSession.requireUser().id()+",'2026-11-27T10:00:00','Fuera de turno')"));
        }catch(Exception e){throw new AssertionError(e);}
    }

    @Test void zDifferenceRequiresObservationAndStoresShortageOrSurplus() {
        service.open(new BigDecimal("10.00"),"Fondo");
        var counts=service.denominations().stream().map(d->new mx.com.bienestarpos.model.CashCountLine(d.denominationCode(),d.label(),d.value(),0)).toList();
        assertThrows(IllegalArgumentException.class,()->service.closeZ(counts,""));
        var adjusted=counts.stream().map(d->d.denominationCode().equals("B10")?d:new mx.com.bienestarpos.model.CashCountLine(d.denominationCode(),d.label(),d.value(),d.denominationCode().equals("B20")?1:d.quantity())).toList();
        var report=service.closeZ(adjusted,"Sobrante contado en arqueo");
        assertEquals(0,new BigDecimal("10.00").compareTo(report.difference()));
    }

    @Test void zFailureRollsBackSessionReportCountsAndAuditTogether() throws Exception {
        var opened=service.open(new BigDecimal("10.00"),"Fondo");
        var counts=service.denominations().stream().map(d->new mx.com.bienestarpos.model.CashCountLine(d.denominationCode(),d.label(),d.value(),d.denominationCode().equals("M10")?1:0)).toList();
        try(var c=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var s=c.createStatement()){
            s.execute("CREATE TRIGGER fail_cash_z_audit BEFORE INSERT ON cash_audit WHEN NEW.action='CUT_Z' BEGIN SELECT RAISE(ABORT,'forced audit failure'); END");
        }
        assertThrows(IllegalStateException.class,()->service.closeZ(counts,""));
        assertEquals("OPEN",service.current().orElseThrow().status().name());
        assertTrue(service.history().zReports().isEmpty());
        try(var c=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var s=c.createStatement();var r=s.executeQuery("SELECT COUNT(*) FROM cash_count_detail")){
            assertTrue(r.next());assertEquals(0,r.getInt(1));
        }
    }

    @Test void concurrentOpenAttemptsCreateOnlyOneTurn() throws Exception {
        var user=mx.com.bienestarpos.util.CurrentSession.requireUser();var dao=new SqliteCashDao();
        var ready=new java.util.concurrent.CountDownLatch(2);var start=new java.util.concurrent.CountDownLatch(1);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try{
            java.util.List<java.util.concurrent.Future<Boolean>> attempts=new java.util.ArrayList<>();
            for(int i=0;i<2;i++)attempts.add(pool.submit(()->{ready.countDown();start.await();try{dao.openSession(user.id(),"CAJA-1",BigDecimal.ZERO,"Concurrente",java.time.LocalDateTime.now());return true;}catch(RuntimeException failure){return false;}}));
            assertTrue(ready.await(5,java.util.concurrent.TimeUnit.SECONDS));start.countDown();
            long opened=attempts.stream().filter(f->{try{return f.get(10,java.util.concurrent.TimeUnit.SECONDS);}catch(Exception e){return false;}}).count();
            assertEquals(1,opened);
            assertEquals(1,service.current().stream().count());
        }finally{pool.shutdownNow();}
    }

    @Test void expensesKeepCategoryReferenceAndOnlyCashPaidExpensesReduceExpected() {
        service.open(new BigDecimal("20.00"),"Fondo");
        var cashExpense=service.expense(new BigDecimal("5.00"),"Bolsas","Insumos","TCK-55","Compra menor",true);
        var recordedOnly=service.expense(new BigDecimal("3.00"),"Factura pendiente","Operación","FAC-22","No se pagó desde caja",false);
        assertEquals("Insumos",cashExpense.expenseCategory());assertEquals("TCK-55",cashExpense.reference());
        assertEquals("Operación",recordedOnly.expenseCategory());assertEquals("FAC-22",recordedOnly.reference());
        assertEquals(0,new BigDecimal("15.00").compareTo(service.snapshot().orElseThrow().expectedCash()));
    }
}

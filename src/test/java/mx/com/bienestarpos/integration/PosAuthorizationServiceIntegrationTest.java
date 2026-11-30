package mx.com.bienestarpos.integration;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteCashDao;
import mx.com.bienestarpos.dao.impl.SqliteUserAdministrationDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.UserRole;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.service.CashService;
import mx.com.bienestarpos.service.PosAuthorizationService;
import mx.com.bienestarpos.service.UserManagementService;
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
class PosAuthorizationServiceIntegrationTest {
    @TempDir Path tempDir;
    private AuthenticationService authentication;
    private UserManagementService users;
    private CashService cash;
    private PosAuthorizationService authorization;
    private long requesterId;

    @BeforeEach void setUp(){
        System.setProperty("bienestarpos.db.path",tempDir.resolve("pos-auth.db").toString());
        DatabaseInitializer.initialize();
        var userDao=new SqliteUserDao();authentication=new AuthenticationService(userDao);
        var requester=authentication.createFirstAdmin("cashier.admin","Solicitante","solicitante-seguro-123".toCharArray());
        requesterId=requester.id();CurrentSession.start(requester);
        users=new UserManagementService(new SqliteUserAdministrationDao());
        users.create("Manager","Aprobador","manager.admin",UserRole.ADMIN,"administrador-seguro-123".toCharArray(),"administrador-seguro-123".toCharArray());
        cash=new CashService(new SqliteCashDao());cash.open(BigDecimal.TEN,"Turno de prueba");
        authorization=new PosAuthorizationService(userDao,cash,new SqliteCashDao());
    }

    @AfterEach void tearDown(){CurrentSession.clear();System.clearProperty("bienestarpos.db.path");}

    @Test void verifiesSeparateAdministratorAndPersistsImmutableAuditWithBothActors() throws Exception {
        var approved=authorization.authorize("manager.admin","administrador-seguro-123".toCharArray(),"REMOVE_PRODUCT",42L,
                "solicitante=cashier.admin; producto=Galletas; cantidad_anterior=2; cantidad_nueva=0; motivo=Producto dañado");
        assertEquals("manager.admin",approved.username());
        try(var c=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var s=c.prepareStatement("SELECT user_id,action,record_type,record_id,details FROM cash_audit WHERE action='POS_AUTH_REMOVE_PRODUCT'")){
            try(var r=s.executeQuery()){
                assertTrue(r.next());assertEquals(requesterId,r.getLong("user_id"));assertEquals("POS_CART_ACTION",r.getString("record_type"));
                assertEquals(42L,r.getLong("record_id"));assertTrue(r.getString("details").contains("autorizador_id="+approved.id()));
                assertTrue(r.getString("details").contains("motivo=Producto dañado"));assertFalse(r.getString("details").contains("administrador-seguro-123"));
            }
        }
        try(var c=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var s=c.createStatement()){
            assertThrows(java.sql.SQLException.class,()->s.executeUpdate("UPDATE cash_audit SET details='alterado' WHERE action='POS_AUTH_REMOVE_PRODUCT'"));
        }
    }

    @Test void rejectsBadCredentialsCashierAndSelfAuthorizationWithoutAudit() throws Exception {
        assertThrows(SecurityException.class,()->authorization.authorize("manager.admin","incorrecta".toCharArray(),"CANCEL_SALE",null,"carrito=1 articulo"));
        users.create("Cajero","Auxiliar","cashier.aux",UserRole.CAJERO,"cajero-seguro-123".toCharArray(),"cajero-seguro-123".toCharArray());
        assertThrows(SecurityException.class,()->authorization.authorize("cashier.aux","cajero-seguro-123".toCharArray(),"CANCEL_SALE",null,"carrito=1 articulo"));
        assertThrows(SecurityException.class,()->authorization.authorize("cashier.admin","solicitante-seguro-123".toCharArray(),"CANCEL_SALE",null,"carrito=1 articulo"));
        try(var c=mx.com.bienestarpos.config.DatabaseConnection.getConnection();var s=c.createStatement();var r=s.executeQuery("SELECT COUNT(*) FROM cash_audit WHERE action LIKE 'POS_AUTH_%'")){
            assertTrue(r.next());assertEquals(0,r.getInt(1));
        }
    }

    @Test void verifiesEncargadoCanAuthorizePosOperations() {
        users.create("Encargado","Turno","encargado.turno",UserRole.ENCARGADO,"encargado-seguro-123".toCharArray(),"encargado-seguro-123".toCharArray());
        var approved=authorization.authorize("encargado.turno","encargado-seguro-123".toCharArray(),"CANCEL_SALE",null,"motivo=Cliente canceló compra");
        assertEquals("encargado.turno",approved.username());
        assertEquals("ENCARGADO",approved.role());
    }
}

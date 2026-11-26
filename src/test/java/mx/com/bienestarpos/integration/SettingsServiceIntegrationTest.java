package mx.com.bienestarpos.integration;

import mx.com.bienestarpos.config.DatabaseConfig;
import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteSettingsDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.service.SettingsService;
import mx.com.bienestarpos.service.TicketExportService;
import mx.com.bienestarpos.util.CurrentSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class SettingsServiceIntegrationTest {
    @TempDir Path tempDir;
    private SettingsService service;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path",tempDir.resolve("settings.db").toString());
        System.setProperty("bienestarpos.data.dir",tempDir.resolve("data").toString());
        DatabaseInitializer.initialize();
        User admin=new AuthenticationService(new SqliteUserDao()).createFirstAdmin("settings.admin","Admin", "settings-admin-pass".toCharArray());
        CurrentSession.start(admin);
        service=new SettingsService(new SqliteSettingsDao());
    }
    @AfterEach void tearDown() { CurrentSession.clear(); System.clearProperty("bienestarpos.db.path"); System.clearProperty("bienestarpos.data.dir"); }

    @Test void preferencesPersistAcrossServiceInstancesAndValidateBusinessFields() {
        AppSettings value=new AppSettings(new AppSettings.BusinessInfo("Abarrotes La Esquina","María López","Calle 1, Centro","+52 555 123 4567","contacto@esquina.mx","LOMA900101ABC","Gracias por apoyar el comercio local",""),
                new AppSettings.SalesPreferences(false,true),new AppSettings.TicketPreferences(false,true,true,true,false,"58mm"),new AppSettings.InventoryPreferences(false));
        assertEquals(value,service.save(value));
        assertEquals(value,new SettingsService(new SqliteSettingsDao()).load(),"Una nueva instancia debe recuperar preferencias persistidas.");
        AppSettings invalid=new AppSettings(new AppSettings.BusinessInfo("Tienda","","","","correo-invalido","","",""),value.sales(),value.ticket(),value.inventory());
        assertThrows(IllegalArgumentException.class,()->service.save(invalid));
    }

    @Test void sqliteOnlineBackupIsGeneratedValidatedAndDoesNotReplaceActiveDatabase() throws Exception {
        Path backup=service.createBackup(tempDir.resolve("exports/store-backup.db"));
        assertTrue(Files.isRegularFile(backup)); assertTrue(Files.size(backup)>0);
        try(var connection=java.sql.DriverManager.getConnection("jdbc:sqlite:"+backup); var statement=connection.createStatement(); var result=statement.executeQuery("PRAGMA quick_check")) {
            assertTrue(result.next()); assertEquals("ok",result.getString(1));
        }
        assertFalse(service.systemInfo().lastBackupAt().isBlank());
        Path active=Path.of(DatabaseConfig.jdbcUrl().substring("jdbc:sqlite:".length()));
        assertThrows(IllegalArgumentException.class,()->service.createBackup(active));
    }

    @Test void ticketExportUsesSavedBusinessBrandingAndPresentationPreferences() throws Exception {
        AppSettings saved=new AppSettings(new AppSettings.BusinessInfo("Mi Tiendita","","Av. Hidalgo 15","5550101010","","","Vuelve pronto",""),
                new AppSettings.SalesPreferences(true,true),new AppSettings.TicketPreferences(false,false,false,false,false,"80mm"),new AppSettings.InventoryPreferences(true));
        service.save(saved);
        SaleReceipt receipt=new SaleReceipt(1,"FOLIO-SENSIBLE",LocalDateTime.of(2026,11,26,10,0),"caja","Cajero",List.of(new PricedSaleLine(1,"C-1","Producto privado",BigDecimal.ONE,new BigDecimal("10.00"),BigDecimal.ZERO,new BigDecimal("10.00"),BigDecimal.ZERO,new BigDecimal("10.00"))),new BigDecimal("10.00"),BigDecimal.ZERO,new BigDecimal("10.00"),PaymentMethod.CASH,new BigDecimal("10.00"),BigDecimal.ZERO);
        Path file=new TicketExportService(service).exportHtml(receipt,tempDir.resolve("ticket.html")); String html=Files.readString(file);
        assertTrue(html.contains("Mi Tiendita")); assertTrue(html.contains("Av. Hidalgo 15")); assertTrue(html.contains("Vuelve pronto"));
        assertFalse(html.contains("FOLIO-SENSIBLE")); assertFalse(html.contains("Cajero")); assertFalse(html.contains("Producto privado"));
        assertTrue(html.contains("TOTAL"));
    }

    @Test void cashierCannotReadOrChangeAdministrativePreferences() {
        CurrentSession.start(new User(77,"cashier","Cajero","CAJERO"));
        assertThrows(SecurityException.class,service::load);
        assertThrows(SecurityException.class,()->service.save(AppSettings.defaults()));
        assertThrows(SecurityException.class,service::systemInfo);
        assertThrows(SecurityException.class,()->service.createBackup(tempDir.resolve("unauthorized.db")));
    }

    @Test void businessLogoIsCopiedInsideManagedStorageAndPersistedAsRelativePath() throws Exception {
        Path source=tempDir.resolve("logo-source.png");
        var image=new java.awt.image.BufferedImage(3,3,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        assertTrue(javax.imageio.ImageIO.write(image,"png",source.toFile()));
        String relative=service.storeBusinessLogo(source);
        assertTrue(relative.startsWith("images/business/logo-"));
        assertTrue(Files.isRegularFile(Path.of(System.getProperty("bienestarpos.data.dir")).resolve(relative)));
        AppSettings current=service.load(); var b=current.business();
        service.save(new AppSettings(new AppSettings.BusinessInfo(b.name(),b.owner(),b.address(),b.phone(),b.email(),b.taxId(),b.ticketMessage(),relative),current.sales(),current.ticket(),current.inventory()));
        assertEquals(relative,new SettingsService(new SqliteSettingsDao()).load().business().logoPath());
    }

    @Test void inventoryAlertPreferenceChangesDashboardAlertListButKeepsStockCounts() {
        AppSettings d=AppSettings.defaults();
        AppSettings withAlerts=new AppSettings(d.business(),d.sales(),d.ticket(),new AppSettings.InventoryPreferences(true));
        service.save(withAlerts);
        DashboardSnapshot snapshot=new DashboardSnapshot(BigDecimal.ZERO,0L,4L,2L,1L,List.of(),List.of(),List.of(),List.of(new DashboardSnapshot.InventoryAlert("Arroz","Bajo stock")));
        var dashboard=new mx.com.bienestarpos.service.DashboardService(date->snapshot,service);
        assertEquals(1,dashboard.loadSnapshot().inventoryAlerts().size());
        service.save(new AppSettings(d.business(),d.sales(),d.ticket(),new AppSettings.InventoryPreferences(false)));
        DashboardSnapshot hidden=dashboard.loadSnapshot();
        assertTrue(hidden.inventoryAlerts().isEmpty()); assertEquals(2L,hidden.lowStockCount()); assertEquals(1L,hidden.outOfStockCount());
    }
}

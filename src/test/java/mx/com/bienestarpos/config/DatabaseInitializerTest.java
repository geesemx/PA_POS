package mx.com.bienestarpos.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class DatabaseInitializerTest {
    @TempDir
    Path tempDir;

    @Test
    void createsInitialSchemaAndCanConnect() throws Exception {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("test.db").toString());
        try {
            DatabaseInitializer.initialize();
            try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
                try (var result = statement
                        .executeQuery("SELECT COUNT(*) FROM app_setting WHERE setting_key = 'schema_version'")) {
                    assertTrue(result.next());
                    assertEquals(1, result.getInt(1));
                }
                try (var result = statement.executeQuery("SELECT COUNT(*) FROM app_user")) {
                    assertTrue(result.next());
                    assertEquals(0, result.getInt(1));
                }
                try (var result = statement
                        .executeQuery("SELECT setting_value FROM app_setting WHERE setting_key='schema_version'")) {
                    assertTrue(result.next());
                    assertEquals("12", result.getString(1));
                }
                try (var result = statement.executeQuery(
                        "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('category','subcategory','product','inventory_movement','sale','sale_line','sale_payment','sale_return','sale_return_line','user_admin_audit','cash_session','cash_movement','cash_audit','cash_x_report','cash_z_report','cash_count_detail','cash_opening_count_detail')")) {
                    assertTrue(result.next());
                    assertEquals(17, result.getInt(1));
                }
            }
        } finally {
            System.clearProperty("bienestarpos.db.path");
        }
    }

    @Test
    void migratesLegacySaleSnapshotsWhileRestoringSaleImmutabilityTrigger() throws Exception {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("legacy-v5.db").toString());
        try {
            try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
                statement.execute(
                        "CREATE TABLE app_user(id INTEGER PRIMARY KEY,username TEXT NOT NULL UNIQUE,password_hash TEXT NOT NULL,display_name TEXT NOT NULL,role TEXT NOT NULL CHECK(role IN ('ADMIN','CAJERO')),active INTEGER NOT NULL DEFAULT 1,created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
                statement.execute(
                        "INSERT INTO app_user(id,username,password_hash,display_name,role) VALUES(1,'legacy','hash','Cajero Antiguo','CAJERO')");
                statement.execute(
                        "CREATE TABLE sale(id INTEGER PRIMARY KEY AUTOINCREMENT,folio TEXT NOT NULL UNIQUE,idempotency_key TEXT NOT NULL UNIQUE,sold_at TEXT NOT NULL,cashier_user_id INTEGER NOT NULL REFERENCES app_user(id),subtotal NUMERIC NOT NULL,discount_total NUMERIC NOT NULL,total NUMERIC NOT NULL,status TEXT NOT NULL)");
                statement.execute(
                        "INSERT INTO sale(folio,idempotency_key,sold_at,cashier_user_id,subtotal,discount_total,total,status) VALUES('OLD-1','OLD-K','2025-01-01T10:00:00',1,10,0,10,'COMPLETED')");
                statement.execute(
                        "CREATE TRIGGER prevent_sale_update BEFORE UPDATE ON sale BEGIN SELECT RAISE(ABORT, 'sales are immutable'); END");
            }

            DatabaseInitializer.initialize();
            try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
                try (var result = statement.executeQuery(
                        "SELECT cashier_username_snapshot,cashier_name_snapshot FROM sale WHERE folio='OLD-1'")) {
                    assertTrue(result.next());
                    assertEquals("legacy", result.getString(1));
                    assertEquals("Cajero Antiguo", result.getString(2));
                }
                assertThrows(java.sql.SQLException.class,
                        () -> statement.executeUpdate("UPDATE sale SET total=11 WHERE folio='OLD-1'"));
                statement.execute(
                        "INSERT INTO app_user(username,password_hash,display_name,first_name,last_name,role) VALUES('encargado.legacy','hash','Encargado','Encargado','','ENCARGADO')");
            }
        } finally {
            System.clearProperty("bienestarpos.db.path");
        }
    }

    @Test
    void schemaElevenAddsOpeningCountsAndPaymentAllocationsIdempotently() throws Exception {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("cash-opening.db").toString());
        try {
            DatabaseInitializer.initialize();
            DatabaseInitializer.initialize();
            try (var connection = DatabaseConnection.getConnection();
                    var statement = connection.createStatement();
                    var result = statement
                            .executeQuery("SELECT setting_value FROM app_setting WHERE setting_key='schema_version'")) {
                assertTrue(result.next());
                assertEquals("12", result.getString(1));
            }
            try (var connection = DatabaseConnection.getConnection();
                    var statement = connection.createStatement();
                    var result = statement.executeQuery(
                            "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='cash_opening_count_detail'")) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1));
            }
            try (var connection = DatabaseConnection.getConnection();
                    var statement = connection.createStatement();
                    var result = statement.executeQuery("PRAGMA table_info(sale_payment)")) {
                var columns = new java.util.HashSet<String>();
                while (result.next())
                    columns.add(result.getString("name"));
                assertTrue(columns.containsAll(java.util.Set.of("cash_amount", "card_amount", "transfer_amount",
                        "cash_received", "card_reference")));
            }
        } finally {
            System.clearProperty("bienestarpos.db.path");
        }
    }

    @Test
    void migratesLegacySalePaymentRowsToNetTenderAllocations() throws Exception {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("legacy-payments.db").toString());
        try {
            try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
                statement.execute(
                        "CREATE TABLE app_user(id INTEGER PRIMARY KEY,username TEXT UNIQUE,password_hash TEXT,display_name TEXT,role TEXT,active INTEGER DEFAULT 1,created_at TEXT DEFAULT CURRENT_TIMESTAMP)");
                statement.execute(
                        "INSERT INTO app_user(id,username,password_hash,display_name,role) VALUES(1,'legacy','hash','Legacy','ADMIN')");
                statement.execute(
                        "CREATE TABLE sale(id INTEGER PRIMARY KEY,folio TEXT UNIQUE,idempotency_key TEXT UNIQUE,sold_at TEXT,cashier_user_id INTEGER,subtotal NUMERIC,discount_total NUMERIC,total NUMERIC,status TEXT)");
                statement.execute(
                        "INSERT INTO sale(id,folio,idempotency_key,sold_at,cashier_user_id,subtotal,discount_total,total,status) VALUES(1,'OLD-1','OLD-K','2025-01-01T10:00:00',1,10,0,10,'COMPLETED')");
                statement.execute(
                        "CREATE TABLE sale_payment(id INTEGER PRIMARY KEY,sale_id INTEGER,payment_method TEXT CHECK(payment_method IN ('CASH','CARD','TRANSFER')),amount_received NUMERIC,change_amount NUMERIC)");
                statement.execute("INSERT INTO sale_payment VALUES(1,1,'CASH',12,2)");
            }
            DatabaseInitializer.initialize();
            try (var connection = DatabaseConnection.getConnection();
                    var statement = connection.createStatement();
                    var result = statement.executeQuery(
                            "SELECT payment_method,amount_received,change_amount,cash_amount,cash_received FROM sale_payment WHERE sale_id=1")) {
                assertTrue(result.next());
                assertEquals("CASH", result.getString(1));
                assertEquals(0, new java.math.BigDecimal("12").compareTo(result.getBigDecimal(2)));
                assertEquals(0, new java.math.BigDecimal("2").compareTo(result.getBigDecimal(3)));
                assertEquals(0, new java.math.BigDecimal("10").compareTo(result.getBigDecimal(4)));
                assertEquals(0, new java.math.BigDecimal("12").compareTo(result.getBigDecimal(5)));
            }
        } finally {
            System.clearProperty("bienestarpos.db.path");
        }
    }

    @Test
    void seedsCatalogWithTwentyCategoriesFortySubcategoriesAndFourHundredProductsIdempotently() throws Exception {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("seed.db").toString());
        try {
            DatabaseInitializer.initialize();
            seedCatalog();
            assertCatalogIntegrity();
            DatabaseInitializer.initialize();
            seedCatalog();
            assertCatalogIntegrity();
        } finally {
            System.clearProperty("bienestarpos.db.path");
        }
    }

    private void seedCatalog() throws Exception {
        System.setProperty("bienestarpos.data.dir", tempDir.resolve("assets").toString());
        String oldHeadless = System.getProperty("java.awt.headless");
        System.setProperty("java.awt.headless", "true");
        try (var connection = DatabaseConnection.getConnection()) {
            CatalogSeed.seed(connection);
        } finally {
            System.clearProperty("bienestarpos.data.dir");
            if (oldHeadless == null)
                System.clearProperty("java.awt.headless");
            else
                System.setProperty("java.awt.headless", oldHeadless);
        }
    }

    private void assertCatalogIntegrity() throws Exception {
        try (var connection = DatabaseConnection.getConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery(
                        """
                                SELECT (SELECT COUNT(*) FROM category WHERE active=1),
                                       (SELECT COUNT(*) FROM subcategory WHERE active=1),
                                       (SELECT COUNT(*) FROM product WHERE active=1 AND internal_code LIKE 'CAT9A-%'),
                                       (SELECT COUNT(*) FROM product p LEFT JOIN category c ON c.id=p.category_id LEFT JOIN subcategory s ON s.id=p.subcategory_id WHERE p.internal_code LIKE 'CAT9A-%' AND (c.id IS NULL OR s.id IS NULL OR s.category_id<>c.id)),
                                       (SELECT COUNT(*) FROM product WHERE internal_code LIKE 'CAT9A-%' AND (purchase_price<0 OR sale_price<=purchase_price OR stock<0 OR minimum_stock<0)),
                                       (SELECT COUNT(DISTINCT internal_code) FROM product WHERE internal_code LIKE 'CAT9A-%'),
                                       (SELECT COUNT(DISTINCT barcode) FROM product WHERE internal_code LIKE 'CAT9A-%'),
                                       (SELECT COUNT(*) FROM category c WHERE (SELECT COUNT(*) FROM subcategory s WHERE s.category_id=c.id AND s.active=1)<2),
                                       (SELECT COUNT(*) FROM category c WHERE (SELECT COUNT(*) FROM product p WHERE p.category_id=c.id AND p.internal_code LIKE 'CAT9A-%')<>20),
                                       (SELECT COUNT(*) FROM product WHERE internal_code LIKE 'CAT9A-%' AND image_path IS NOT NULL AND image_path LIKE 'images/catalog/category-%.png'),
                                       (SELECT COUNT(DISTINCT image_path) FROM product WHERE internal_code LIKE 'CAT9A-%')
                                """)) {
            assertTrue(result.next());
            assertEquals(20, result.getInt(1));
            assertTrue(result.getInt(2) >= 40);
            assertEquals(400, result.getInt(3));
            assertEquals(0, result.getInt(4));
            assertEquals(0, result.getInt(5));
            assertEquals(400, result.getInt(6));
            assertEquals(400, result.getInt(7));
            assertEquals(0, result.getInt(8));
            assertEquals(0, result.getInt(9));
            assertEquals(400, result.getInt(10));
            assertEquals(20, result.getInt(11));
        }
        Path imageDirectory = tempDir.resolve("assets/images/catalog");
        try (var images = java.nio.file.Files.list(imageDirectory)) {
            var files = images.filter(path -> path.toString().endsWith(".png")).toList();
            assertEquals(20, files.size());
            for (Path image : files)
                assertNotNull(javax.imageio.ImageIO.read(image.toFile()), image.toString());
        }
    }
}

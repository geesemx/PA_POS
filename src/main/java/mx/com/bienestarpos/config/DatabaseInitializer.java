package mx.com.bienestarpos.config;

import mx.com.bienestarpos.exception.DatabaseInitializationException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

public final class DatabaseInitializer {
    private DatabaseInitializer() { }

    public static void initialize() {
        try {
            String url = DatabaseConfig.jdbcUrl();
            Path path = Path.of(url.substring("jdbc:sqlite:".length()));
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS app_user (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL COLLATE NOCASE UNIQUE,
                        password_hash TEXT NOT NULL,
                        display_name TEXT NOT NULL,
                        role TEXT NOT NULL CHECK (role IN ('ADMIN', 'CAJERO')),
                        active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS app_setting (
                        setting_key TEXT PRIMARY KEY,
                        setting_value TEXT NOT NULL,
                        updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
                statement.execute("INSERT INTO app_setting(setting_key, setting_value) VALUES ('schema_version', '5') ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value, updated_at=CURRENT_TIMESTAMP");
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS category (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL COLLATE NOCASE UNIQUE,
                        description TEXT NOT NULL DEFAULT '',
                        active INTEGER NOT NULL DEFAULT 1 CHECK(active IN (0, 1)),
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS subcategory (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        category_id INTEGER NOT NULL REFERENCES category(id),
                        name TEXT NOT NULL COLLATE NOCASE,
                        description TEXT NOT NULL DEFAULT '',
                        active INTEGER NOT NULL DEFAULT 1 CHECK(active IN (0, 1)),
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        UNIQUE(category_id, name),
                        UNIQUE(id, category_id)
                    )
                    """);
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS product (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        internal_code TEXT NOT NULL COLLATE NOCASE UNIQUE,
                        barcode TEXT COLLATE NOCASE UNIQUE,
                        name TEXT NOT NULL COLLATE NOCASE,
                        description TEXT NOT NULL DEFAULT '',
                        category_id INTEGER NOT NULL REFERENCES category(id),
                        subcategory_id INTEGER,
                        purchase_price NUMERIC NOT NULL CHECK(purchase_price >= 0),
                        sale_price NUMERIC NOT NULL CHECK(sale_price > 0),
                        stock NUMERIC NOT NULL DEFAULT 0 CHECK(stock >= 0),
                        minimum_stock NUMERIC NOT NULL DEFAULT 0 CHECK(minimum_stock >= 0),
                        unit TEXT NOT NULL,
                        image_path TEXT,
                        active INTEGER NOT NULL DEFAULT 1 CHECK(active IN (0, 1)),
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        FOREIGN KEY(subcategory_id, category_id) REFERENCES subcategory(id, category_id)
                    )
                    """);
                statement.execute("CREATE INDEX IF NOT EXISTS idx_product_name ON product(name COLLATE NOCASE)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_product_barcode ON product(barcode COLLATE NOCASE)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_product_category ON product(category_id, subcategory_id)");
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS inventory_movement (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        product_id INTEGER NOT NULL REFERENCES product(id),
                        movement_type TEXT NOT NULL CHECK(movement_type IN ('ENTRY','EXIT','ADJUSTMENT_INCREASE','ADJUSTMENT_DECREASE','SALE','RETURN')),
                        quantity NUMERIC NOT NULL CHECK(quantity > 0),
                        previous_stock NUMERIC NOT NULL CHECK(previous_stock >= 0),
                        new_stock NUMERIC NOT NULL CHECK(new_stock >= 0),
                        occurred_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        user_id INTEGER NOT NULL REFERENCES app_user(id),
                        reason TEXT NOT NULL,
                        reference TEXT NOT NULL DEFAULT ''
                    )
                    """);
                statement.execute("CREATE INDEX IF NOT EXISTS idx_inventory_product_date ON inventory_movement(product_id, occurred_at DESC)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_inventory_type_date ON inventory_movement(movement_type, occurred_at DESC)");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_inventory_movement_update BEFORE UPDATE ON inventory_movement BEGIN SELECT RAISE(ABORT, 'inventory movements are immutable'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_inventory_movement_delete BEFORE DELETE ON inventory_movement BEGIN SELECT RAISE(ABORT, 'inventory movements cannot be deleted'); END");
                statement.execute("INSERT INTO app_setting(setting_key, setting_value) VALUES ('tax_mode', 'NONE') ON CONFLICT(setting_key) DO NOTHING");
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS sale (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        folio TEXT NOT NULL UNIQUE,
                        idempotency_key TEXT NOT NULL UNIQUE,
                        sold_at TEXT NOT NULL,
                        cashier_user_id INTEGER NOT NULL REFERENCES app_user(id),
                        subtotal NUMERIC NOT NULL CHECK(subtotal >= 0),
                        discount_total NUMERIC NOT NULL CHECK(discount_total >= 0),
                        total NUMERIC NOT NULL CHECK(total > 0),
                        status TEXT NOT NULL CHECK(status IN ('COMPLETED'))
                    )
                    """);
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS sale_line (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        sale_id INTEGER NOT NULL REFERENCES sale(id),
                        product_id INTEGER NOT NULL REFERENCES product(id),
                        product_code TEXT NOT NULL,
                        product_name TEXT NOT NULL,
                        quantity NUMERIC NOT NULL CHECK(quantity > 0),
                        unit_price NUMERIC NOT NULL CHECK(unit_price > 0),
                        discount_percent NUMERIC NOT NULL CHECK(discount_percent >= 0 AND discount_percent <= 100),
                        subtotal NUMERIC NOT NULL CHECK(subtotal >= 0),
                        discount_amount NUMERIC NOT NULL CHECK(discount_amount >= 0),
                        total NUMERIC NOT NULL CHECK(total >= 0)
                    )
                    """);
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS sale_payment (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        sale_id INTEGER NOT NULL REFERENCES sale(id),
                        payment_method TEXT NOT NULL CHECK(payment_method IN ('CASH','CARD','TRANSFER')),
                        amount_received NUMERIC NOT NULL CHECK(amount_received >= 0),
                        change_amount NUMERIC NOT NULL CHECK(change_amount >= 0)
                    )
                    """);
                statement.execute("CREATE INDEX IF NOT EXISTS idx_sale_sold_at ON sale(sold_at DESC)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_sale_line_sale ON sale_line(sale_id)");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_update BEFORE UPDATE ON sale BEGIN SELECT RAISE(ABORT, 'sales are immutable'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_delete BEFORE DELETE ON sale BEGIN SELECT RAISE(ABORT, 'sales cannot be deleted'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_line_update BEFORE UPDATE ON sale_line BEGIN SELECT RAISE(ABORT, 'sale lines are immutable'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_line_delete BEFORE DELETE ON sale_line BEGIN SELECT RAISE(ABORT, 'sale lines cannot be deleted'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_payment_update BEFORE UPDATE ON sale_payment BEGIN SELECT RAISE(ABORT, 'sale payments are immutable'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_payment_delete BEFORE DELETE ON sale_payment BEGIN SELECT RAISE(ABORT, 'sale payments cannot be deleted'); END");
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS sale_return (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        folio TEXT NOT NULL UNIQUE,
                        sale_id INTEGER NOT NULL REFERENCES sale(id),
                        returned_at TEXT NOT NULL,
                        user_id INTEGER NOT NULL REFERENCES app_user(id),
                        reason TEXT NOT NULL CHECK(length(trim(reason)) BETWEEN 3 AND 500),
                        total_refund NUMERIC NOT NULL CHECK(total_refund >= 0)
                    )
                    """);
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS sale_return_line (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        return_id INTEGER NOT NULL REFERENCES sale_return(id),
                        sale_line_id INTEGER NOT NULL REFERENCES sale_line(id),
                        quantity NUMERIC NOT NULL CHECK(quantity > 0),
                        disposition TEXT NOT NULL CHECK(disposition IN ('RESTOCK','DISCARD')),
                        refund_amount NUMERIC NOT NULL CHECK(refund_amount >= 0),
                        UNIQUE(return_id, sale_line_id)
                    )
                    """);
                statement.execute("CREATE INDEX IF NOT EXISTS idx_sale_return_sale_date ON sale_return(sale_id,returned_at DESC)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_sale_return_line_original ON sale_return_line(sale_line_id)");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_return_update BEFORE UPDATE ON sale_return BEGIN SELECT RAISE(ABORT, 'sale returns are immutable'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_return_delete BEFORE DELETE ON sale_return BEGIN SELECT RAISE(ABORT, 'sale returns cannot be deleted'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_return_line_update BEFORE UPDATE ON sale_return_line BEGIN SELECT RAISE(ABORT, 'sale return lines are immutable'); END");
                statement.execute("CREATE TRIGGER IF NOT EXISTS prevent_sale_return_line_delete BEFORE DELETE ON sale_return_line BEGIN SELECT RAISE(ABORT, 'sale return lines cannot be deleted'); END");
                try (var query = statement.executeQuery("PRAGMA quick_check")) {
                    if (!query.next() || !"ok".equalsIgnoreCase(query.getString(1))) {
                        throw new SQLException("SQLite quick_check detectó una base de datos inconsistente.");
                    }
                }
            }
        } catch (Exception exception) {
            throw new DatabaseInitializationException("No fue posible inicializar la base de datos SQLite.", exception);
        }
    }
}

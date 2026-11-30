package mx.com.bienestarpos.config;

import mx.com.bienestarpos.exception.DatabaseInitializationException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

public final class DatabaseInitializer {
    private DatabaseInitializer() {
    }

    public static void initialize() {
        try {
            String url = DatabaseConfig.jdbcUrl();
            Path path = Path.of(url.substring("jdbc:sqlite:".length()));
            if (path.getParent() != null)
                Files.createDirectories(path.getParent());
            try (var connection = DatabaseConnection.getConnection()) {
                migrateAppUserRoles(connection);
                connection.setAutoCommit(false);
                try (var statement = connection.createStatement()) {
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS app_user (
                                id INTEGER PRIMARY KEY AUTOINCREMENT,
                                username TEXT NOT NULL COLLATE NOCASE UNIQUE,
                                password_hash TEXT NOT NULL,
                                display_name TEXT NOT NULL,
                                first_name TEXT NOT NULL DEFAULT '',
                                last_name TEXT NOT NULL DEFAULT '',
                                role TEXT NOT NULL CHECK (role IN ('ADMIN', 'ENCARGADO', 'CAJERO')),
                                active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
                                created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                            )
                            """);
                    ensureColumn(connection, "app_user", "first_name", "TEXT NOT NULL DEFAULT ''");
                    ensureColumn(connection, "app_user", "last_name", "TEXT NOT NULL DEFAULT ''");
                    statement.execute("UPDATE app_user SET first_name=display_name WHERE first_name=''");
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS app_setting (
                                setting_key TEXT PRIMARY KEY,
                                setting_value TEXT NOT NULL,
                                updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                            )
                            """);
                    statement.execute(
                            "INSERT INTO app_setting(setting_key, setting_value) VALUES ('schema_version', '12') ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value, updated_at=CURRENT_TIMESTAMP");
                    statement.execute(
                            """
                                    CREATE TABLE IF NOT EXISTS user_admin_audit (
                                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                                        actor_user_id INTEGER NOT NULL REFERENCES app_user(id),
                                        affected_user_id INTEGER NOT NULL REFERENCES app_user(id),
                                        actor_username TEXT NOT NULL,
                                        affected_username TEXT NOT NULL,
                                        action TEXT NOT NULL CHECK(action IN ('CREATE','UPDATE','ROLE_CHANGE','DEACTIVATE','REACTIVATE','PASSWORD_RESET')),
                                        details TEXT NOT NULL,
                                        occurred_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                                    )
                                    """);
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_user_admin_audit_target ON user_admin_audit(affected_user_id,occurred_at DESC)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_user_admin_audit_update BEFORE UPDATE ON user_admin_audit BEGIN SELECT RAISE(ABORT, 'user audit events are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_user_admin_audit_delete BEFORE DELETE ON user_admin_audit BEGIN SELECT RAISE(ABORT, 'user audit events cannot be deleted'); END");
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
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_product_barcode ON product(barcode COLLATE NOCASE)");
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_product_category ON product(category_id, subcategory_id)");
                    statement.execute(
                            """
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
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_inventory_product_date ON inventory_movement(product_id, occurred_at DESC)");
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_inventory_type_date ON inventory_movement(movement_type, occurred_at DESC)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_inventory_movement_update BEFORE UPDATE ON inventory_movement BEGIN SELECT RAISE(ABORT, 'inventory movements are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_inventory_movement_delete BEFORE DELETE ON inventory_movement BEGIN SELECT RAISE(ABORT, 'inventory movements cannot be deleted'); END");
                    statement.execute(
                            "INSERT INTO app_setting(setting_key, setting_value) VALUES ('tax_mode', 'NONE') ON CONFLICT(setting_key) DO NOTHING");
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS sale (
                                id INTEGER PRIMARY KEY AUTOINCREMENT,
                                folio TEXT NOT NULL UNIQUE,
                                idempotency_key TEXT NOT NULL UNIQUE,
                                sold_at TEXT NOT NULL,
                                cashier_user_id INTEGER NOT NULL REFERENCES app_user(id),
                                cashier_username_snapshot TEXT NOT NULL DEFAULT '',
                                cashier_name_snapshot TEXT NOT NULL DEFAULT '',
                                subtotal NUMERIC NOT NULL CHECK(subtotal >= 0),
                                discount_total NUMERIC NOT NULL CHECK(discount_total >= 0),
                                total NUMERIC NOT NULL CHECK(total > 0),
                                status TEXT NOT NULL CHECK(status IN ('COMPLETED'))
                            )
                            """);
                    ensureColumn(connection, "sale", "cashier_username_snapshot", "TEXT NOT NULL DEFAULT ''");
                    ensureColumn(connection, "sale", "cashier_name_snapshot", "TEXT NOT NULL DEFAULT ''");
                    // Existing installations already have this immutability trigger; pause it
                    // inside
                    // the migration transaction so the one-time snapshot backfill can run safely.
                    statement.execute("DROP TRIGGER IF EXISTS prevent_sale_update");
                    statement.execute(
                            "UPDATE sale SET cashier_username_snapshot=(SELECT username FROM app_user WHERE app_user.id=sale.cashier_user_id), cashier_name_snapshot=(SELECT display_name FROM app_user WHERE app_user.id=sale.cashier_user_id) WHERE cashier_username_snapshot='' OR cashier_name_snapshot=''");
                    statement.execute(
                            """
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
                    statement.execute(
                            """
                                    CREATE TABLE IF NOT EXISTS sale_payment (
                                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                                        sale_id INTEGER NOT NULL REFERENCES sale(id),
                                        payment_method TEXT NOT NULL CHECK(payment_method IN ('CASH','CARD','TRANSFER','MIXED')),
                                        amount_received NUMERIC NOT NULL CHECK(amount_received >= 0),
                                        change_amount NUMERIC NOT NULL CHECK(change_amount >= 0),
                                        cash_amount NUMERIC NOT NULL DEFAULT 0 CHECK(cash_amount >= 0),
                                        card_amount NUMERIC NOT NULL DEFAULT 0 CHECK(card_amount >= 0),
                                        transfer_amount NUMERIC NOT NULL DEFAULT 0 CHECK(transfer_amount >= 0),
                                        cash_received NUMERIC NOT NULL DEFAULT 0 CHECK(cash_received >= 0),
                                        card_reference TEXT NOT NULL DEFAULT ''
                                    )
                                    """);
                    migrateSalePayments(connection);
                    statement.execute("CREATE INDEX IF NOT EXISTS idx_sale_sold_at ON sale(sold_at DESC)");
                    statement.execute("CREATE INDEX IF NOT EXISTS idx_sale_line_sale ON sale_line(sale_id)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_update BEFORE UPDATE ON sale BEGIN SELECT RAISE(ABORT, 'sales are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_delete BEFORE DELETE ON sale BEGIN SELECT RAISE(ABORT, 'sales cannot be deleted'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_line_update BEFORE UPDATE ON sale_line BEGIN SELECT RAISE(ABORT, 'sale lines are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_line_delete BEFORE DELETE ON sale_line BEGIN SELECT RAISE(ABORT, 'sale lines cannot be deleted'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_payment_update BEFORE UPDATE ON sale_payment BEGIN SELECT RAISE(ABORT, 'sale payments are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_payment_delete BEFORE DELETE ON sale_payment BEGIN SELECT RAISE(ABORT, 'sale payments cannot be deleted'); END");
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
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_sale_return_sale_date ON sale_return(sale_id,returned_at DESC)");
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_sale_return_line_original ON sale_return_line(sale_line_id)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_return_update BEFORE UPDATE ON sale_return BEGIN SELECT RAISE(ABORT, 'sale returns are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_return_delete BEFORE DELETE ON sale_return BEGIN SELECT RAISE(ABORT, 'sale returns cannot be deleted'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_return_line_update BEFORE UPDATE ON sale_return_line BEGIN SELECT RAISE(ABORT, 'sale return lines are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_sale_return_line_delete BEFORE DELETE ON sale_return_line BEGIN SELECT RAISE(ABORT, 'sale return lines cannot be deleted'); END");
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS cash_session (
                                id INTEGER PRIMARY KEY AUTOINCREMENT,
                                folio TEXT NOT NULL UNIQUE,
                                terminal_code TEXT NOT NULL DEFAULT 'CAJA-1',
                                opened_by INTEGER NOT NULL REFERENCES app_user(id),
                                opened_at TEXT NOT NULL,
                                opening_fund NUMERIC NOT NULL CHECK(opening_fund >= 0),
                                opening_notes TEXT NOT NULL DEFAULT '',
                                status TEXT NOT NULL CHECK(status IN ('OPEN','CLOSED')),
                                closed_by INTEGER REFERENCES app_user(id),
                                closed_at TEXT,
                                expected_cash NUMERIC CHECK(expected_cash >= 0),
                                counted_cash NUMERIC CHECK(counted_cash >= 0),
                                difference NUMERIC,
                                closing_notes TEXT NOT NULL DEFAULT '',
                                CHECK((status='OPEN' AND closed_at IS NULL AND closed_by IS NULL) OR
                                      (status='CLOSED' AND closed_at IS NOT NULL AND closed_by IS NOT NULL))
                            )
                            """);
                    statement.execute(
                            "CREATE UNIQUE INDEX IF NOT EXISTS idx_cash_one_open_terminal ON cash_session(terminal_code) WHERE status='OPEN'");
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_cash_session_opened ON cash_session(opened_at DESC)");
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_cash_session_user ON cash_session(opened_by,opened_at DESC)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_closed_cash_session_update BEFORE UPDATE ON cash_session WHEN OLD.status='CLOSED' BEGIN SELECT RAISE(ABORT, 'closed cash sessions are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_session_delete BEFORE DELETE ON cash_session BEGIN SELECT RAISE(ABORT, 'cash sessions cannot be deleted'); END");
                    statement.execute(
                            """
                                    CREATE TABLE IF NOT EXISTS cash_movement (
                                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                                        session_id INTEGER NOT NULL REFERENCES cash_session(id),
                                        movement_type TEXT NOT NULL CHECK(movement_type IN ('OPENING','CASH_IN','CASH_OUT','EXPENSE','SALE','REFUND','CASH_ADJUSTMENT')),
                                        amount NUMERIC NOT NULL CHECK(amount > 0 OR (movement_type='OPENING' AND amount=0)),
                                        user_id INTEGER NOT NULL REFERENCES app_user(id),
                                        occurred_at TEXT NOT NULL,
                                        concept TEXT NOT NULL,
                                        expense_category TEXT NOT NULL DEFAULT '',
                                        reference TEXT NOT NULL DEFAULT '',
                                        notes TEXT NOT NULL DEFAULT '',
                                        sale_id INTEGER REFERENCES sale(id),
                                        return_id INTEGER REFERENCES sale_return(id),
                                        expense_paid_cash INTEGER NOT NULL DEFAULT 1 CHECK(expense_paid_cash IN (0,1)),
                                        UNIQUE(movement_type,sale_id),
                                        UNIQUE(movement_type,return_id)
                                    )
                                    """);
                    ensureColumn(connection, "cash_movement", "expense_category", "TEXT NOT NULL DEFAULT ''");
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_cash_movement_session_date ON cash_movement(session_id,occurred_at,id)");
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_cash_movement_type_date ON cash_movement(movement_type,occurred_at DESC)");
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_cash_movement_user ON cash_movement(user_id,occurred_at DESC)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_movement_update BEFORE UPDATE ON cash_movement BEGIN SELECT RAISE(ABORT, 'cash movements are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_movement_delete BEFORE DELETE ON cash_movement BEGIN SELECT RAISE(ABORT, 'cash movements cannot be deleted'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_movement_on_closed BEFORE INSERT ON cash_movement WHEN (SELECT status FROM cash_session WHERE id=NEW.session_id)!='OPEN' BEGIN SELECT RAISE(ABORT, 'cannot add movement to a closed cash session'); END");
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS cash_audit (
                                id INTEGER PRIMARY KEY AUTOINCREMENT,
                                session_id INTEGER REFERENCES cash_session(id),
                                user_id INTEGER NOT NULL REFERENCES app_user(id),
                                action TEXT NOT NULL,
                                record_type TEXT NOT NULL,
                                record_id INTEGER,
                                occurred_at TEXT NOT NULL,
                                details TEXT NOT NULL
                            )
                            """);
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_cash_audit_session_date ON cash_audit(session_id,occurred_at DESC)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_audit_update BEFORE UPDATE ON cash_audit BEGIN SELECT RAISE(ABORT, 'cash audit events are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_audit_delete BEFORE DELETE ON cash_audit BEGIN SELECT RAISE(ABORT, 'cash audit events cannot be deleted'); END");
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS cash_x_report (
                                id INTEGER PRIMARY KEY AUTOINCREMENT,
                                folio TEXT NOT NULL UNIQUE,
                                session_id INTEGER NOT NULL REFERENCES cash_session(id),
                                user_id INTEGER NOT NULL REFERENCES app_user(id),
                                created_at TEXT NOT NULL,
                                snapshot_json TEXT NOT NULL
                            )
                            """);
                    statement.execute(
                            "CREATE INDEX IF NOT EXISTS idx_cash_x_session_date ON cash_x_report(session_id,created_at DESC)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_x_update BEFORE UPDATE ON cash_x_report BEGIN SELECT RAISE(ABORT, 'cash X reports are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_x_delete BEFORE DELETE ON cash_x_report BEGIN SELECT RAISE(ABORT, 'cash X reports cannot be deleted'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_x_on_closed BEFORE INSERT ON cash_x_report WHEN (SELECT status FROM cash_session WHERE id=NEW.session_id)!='OPEN' BEGIN SELECT RAISE(ABORT, 'cannot create X report for a closed cash session'); END");
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS cash_z_report (
                                id INTEGER PRIMARY KEY AUTOINCREMENT,
                                folio TEXT NOT NULL UNIQUE,
                                session_id INTEGER NOT NULL UNIQUE REFERENCES cash_session(id),
                                user_id INTEGER NOT NULL REFERENCES app_user(id),
                                created_at TEXT NOT NULL,
                                expected_cash NUMERIC NOT NULL CHECK(expected_cash >= 0),
                                counted_cash NUMERIC NOT NULL CHECK(counted_cash >= 0),
                                difference NUMERIC NOT NULL,
                                snapshot_json TEXT NOT NULL,
                                closing_notes TEXT NOT NULL DEFAULT ''
                            )
                            """);
                    statement.execute("CREATE INDEX IF NOT EXISTS idx_cash_z_date ON cash_z_report(created_at DESC)");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_z_update BEFORE UPDATE ON cash_z_report BEGIN SELECT RAISE(ABORT, 'cash Z reports are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_z_delete BEFORE DELETE ON cash_z_report BEGIN SELECT RAISE(ABORT, 'cash Z reports cannot be deleted'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_z_on_closed BEFORE INSERT ON cash_z_report WHEN (SELECT status FROM cash_session WHERE id=NEW.session_id)!='OPEN' BEGIN SELECT RAISE(ABORT, 'cannot create Z report for a closed cash session'); END");
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS cash_count_detail (
                                id INTEGER PRIMARY KEY AUTOINCREMENT,
                                z_report_id INTEGER NOT NULL REFERENCES cash_z_report(id),
                                denomination_code TEXT NOT NULL,
                                denomination_label TEXT NOT NULL,
                                denomination_value NUMERIC NOT NULL CHECK(denomination_value > 0),
                                quantity INTEGER NOT NULL CHECK(quantity >= 0),
                                subtotal NUMERIC NOT NULL CHECK(subtotal >= 0),
                                UNIQUE(z_report_id,denomination_code)
                            )
                            """);
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_count_update BEFORE UPDATE ON cash_count_detail BEGIN SELECT RAISE(ABORT, 'cash counts are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_count_delete BEFORE DELETE ON cash_count_detail BEGIN SELECT RAISE(ABORT, 'cash counts cannot be deleted'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_count_after_close BEFORE INSERT ON cash_count_detail WHEN (SELECT cs.status FROM cash_session cs JOIN cash_z_report z ON z.session_id=cs.id WHERE z.id=NEW.z_report_id)!='OPEN' BEGIN SELECT RAISE(ABORT, 'cannot add count detail after cash session close'); END");
                    statement.execute("""
                            CREATE TABLE IF NOT EXISTS cash_opening_count_detail (
                                id INTEGER PRIMARY KEY AUTOINCREMENT,
                                session_id INTEGER NOT NULL REFERENCES cash_session(id),
                                denomination_code TEXT NOT NULL,
                                denomination_label TEXT NOT NULL,
                                denomination_value NUMERIC NOT NULL CHECK(denomination_value > 0),
                                quantity INTEGER NOT NULL CHECK(quantity >= 0),
                                subtotal NUMERIC NOT NULL CHECK(subtotal >= 0),
                                UNIQUE(session_id,denomination_code)
                            )
                            """);
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_opening_count_update BEFORE UPDATE ON cash_opening_count_detail BEGIN SELECT RAISE(ABORT, 'cash opening counts are immutable'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_opening_count_delete BEFORE DELETE ON cash_opening_count_detail BEGIN SELECT RAISE(ABORT, 'cash opening counts cannot be deleted'); END");
                    statement.execute(
                            "CREATE TRIGGER IF NOT EXISTS prevent_cash_opening_count_after_close BEFORE INSERT ON cash_opening_count_detail WHEN (SELECT status FROM cash_session WHERE id=NEW.session_id)!='OPEN' BEGIN SELECT RAISE(ABORT, 'cannot add opening count to a closed cash session'); END");
                    ensureColumn(connection, "sale", "cash_session_id", "INTEGER REFERENCES cash_session(id)");
                    ensureColumn(connection, "sale_return", "refund_method", "TEXT NOT NULL DEFAULT 'UNKNOWN'");
                    try (var query = statement.executeQuery("PRAGMA quick_check")) {
                        if (!query.next() || !"ok".equalsIgnoreCase(query.getString(1))) {
                            throw new SQLException("SQLite quick_check detectó una base de datos inconsistente.");
                        }
                    }
                    connection.commit();
                }
            }
        } catch (Exception exception) {
            throw new DatabaseInitializationException("No fue posible inicializar la base de datos SQLite.", exception);
        }
    }

    private static void ensureColumn(java.sql.Connection connection, String table, String column, String definition)
            throws SQLException {
        boolean exists = false;
        try (var statement = connection.createStatement();
                var result = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (result.next())
                if (column.equalsIgnoreCase(result.getString("name"))) {
                    exists = true;
                    break;
                }
        }
        if (!exists)
            try (var statement = connection.createStatement()) {
                statement.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
            }
    }

    private static void migrateSalePayments(java.sql.Connection connection) throws SQLException {
        if (hasColumn(connection, "sale_payment", "cash_amount"))
            return;
        try (var statement = connection.createStatement()) {
            statement.execute("DROP TRIGGER IF EXISTS prevent_sale_payment_update");
            statement.execute("DROP TRIGGER IF EXISTS prevent_sale_payment_delete");
            statement.execute("""
                    CREATE TABLE sale_payment_v11 (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        sale_id INTEGER NOT NULL REFERENCES sale(id),
                        payment_method TEXT NOT NULL CHECK(payment_method IN ('CASH','CARD','TRANSFER','MIXED')),
                        amount_received NUMERIC NOT NULL CHECK(amount_received >= 0),
                        change_amount NUMERIC NOT NULL CHECK(change_amount >= 0),
                        cash_amount NUMERIC NOT NULL DEFAULT 0 CHECK(cash_amount >= 0),
                        card_amount NUMERIC NOT NULL DEFAULT 0 CHECK(card_amount >= 0),
                        transfer_amount NUMERIC NOT NULL DEFAULT 0 CHECK(transfer_amount >= 0),
                        cash_received NUMERIC NOT NULL DEFAULT 0 CHECK(cash_received >= 0),
                        card_reference TEXT NOT NULL DEFAULT ''
                    )
                    """);
            statement.execute(
                    """
                            INSERT INTO sale_payment_v11(id,sale_id,payment_method,amount_received,change_amount,cash_amount,card_amount,transfer_amount,cash_received,card_reference)
                            SELECT id,sale_id,payment_method,amount_received,change_amount,
                                   CASE WHEN payment_method='CASH' THEN amount_received-change_amount ELSE 0 END,
                                   CASE WHEN payment_method='CARD' THEN amount_received ELSE 0 END,
                                   CASE WHEN payment_method='TRANSFER' THEN amount_received ELSE 0 END,
                                   CASE WHEN payment_method='CASH' THEN amount_received ELSE 0 END,'' FROM sale_payment
                            """);
            statement.execute("DROP TABLE sale_payment");
            statement.execute("ALTER TABLE sale_payment_v11 RENAME TO sale_payment");
        }
    }

    private static boolean hasColumn(java.sql.Connection connection, String table, String column) throws SQLException {
        try (var statement = connection.createStatement();
                var result = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (result.next())
                if (column.equalsIgnoreCase(result.getString("name")))
                    return true;
            return false;
        }
    }

    private static void migrateAppUserRoles(java.sql.Connection connection) throws SQLException {
        String ddl = null;
        try (var statement = connection.createStatement();
                var result = statement
                        .executeQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name='app_user'")) {
            if (result.next())
                ddl = result.getString(1);
        }
        if (ddl == null || ddl.contains("ENCARGADO"))
            return;
        boolean hasFirst = hasColumn(connection, "app_user", "first_name");
        boolean hasLast = hasColumn(connection, "app_user", "last_name");
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = OFF");
        }
        connection.setAutoCommit(false);
        try (var statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE app_user_v12 (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL COLLATE NOCASE UNIQUE,
                        password_hash TEXT NOT NULL,
                        display_name TEXT NOT NULL,
                        first_name TEXT NOT NULL DEFAULT '',
                        last_name TEXT NOT NULL DEFAULT '',
                        role TEXT NOT NULL CHECK (role IN ('ADMIN', 'ENCARGADO', 'CAJERO')),
                        active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            String firstExpr = hasFirst ? "COALESCE(first_name, display_name)" : "display_name";
            String lastExpr = hasLast ? "COALESCE(last_name, '')" : "''";
            statement.execute(
                    "INSERT INTO app_user_v12(id, username, password_hash, display_name, first_name, last_name, role, active, created_at) "
                            + "SELECT id, username, password_hash, display_name, " + firstExpr + ", " + lastExpr
                            + ", role, COALESCE(active, 0), COALESCE(created_at, CURRENT_TIMESTAMP) FROM app_user");
            statement.execute("DROP TABLE app_user");
            statement.execute("ALTER TABLE app_user_v12 RENAME TO app_user");
            connection.commit();
        } catch (SQLException failure) {
            connection.rollback();
            throw failure;
        } finally {
            connection.setAutoCommit(true);
            try (var statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
            }
        }
    }
}

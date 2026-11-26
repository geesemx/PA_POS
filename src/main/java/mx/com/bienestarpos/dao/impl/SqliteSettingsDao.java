package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConfig;
import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.SettingsDao;
import mx.com.bienestarpos.model.AppSettings;
import mx.com.bienestarpos.model.DatabaseSystemInfo;
import org.sqlite.SQLiteConnection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Preferencias y operaciones de SQLite usando la tabla app_setting existente. */
public class SqliteSettingsDao implements SettingsDao {
    private static final Map<String, String> DEFAULTS = defaults();

    @Override public AppSettings load() {
        Map<String, String> values = new LinkedHashMap<>(DEFAULTS);
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT setting_key,setting_value FROM app_setting")) {
            while (result.next()) if (DEFAULTS.containsKey(result.getString(1)) || "last_backup_at".equals(result.getString(1))) values.put(result.getString(1), result.getString(2));
            return map(values);
        } catch (SQLException exception) { throw failure("leer configuración", exception); }
    }

    @Override public void save(AppSettings settings) {
        Map<String, String> values = flatten(settings);
        String sql = "INSERT INTO app_setting(setting_key,setting_value) VALUES(?,?) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value,updated_at=CURRENT_TIMESTAMP";
        try (var connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try (var statement = connection.prepareStatement(sql)) {
                for (var entry : values.entrySet()) { statement.setString(1, entry.getKey()); statement.setString(2, entry.getValue()); statement.addBatch(); }
                statement.executeBatch(); connection.commit();
            } catch (SQLException | RuntimeException exception) { connection.rollback(); throw exception; }
        } catch (SQLException exception) { throw failure("guardar configuración", exception); }
    }

    @Override public DatabaseSystemInfo systemInfo() {
        Path database = databasePath();
        Path storage = Path.of(System.getProperty("bienestarpos.data.dir", "data")).toAbsolutePath().normalize();
        String version = "Desconocida", lastBackup = ""; boolean connected = false;
        try (var connection = DatabaseConnection.getConnection()) {
            connected = true;
            try (var statement = connection.createStatement(); var result = statement.executeQuery("SELECT setting_key,setting_value FROM app_setting WHERE setting_key IN ('schema_version','last_backup_at')")) {
                while (result.next()) { if ("schema_version".equals(result.getString(1))) version = result.getString(2); if ("last_backup_at".equals(result.getString(1))) lastBackup = result.getString(2); }
            }
            try (var statement = connection.createStatement(); var result = statement.executeQuery("PRAGMA quick_check")) {
                if (!result.next() || !"ok".equalsIgnoreCase(result.getString(1))) connected = false;
            }
        } catch (SQLException exception) { connected = false; }
        long bytes = 0; LocalDateTime modified = null;
        try { if (Files.exists(database)) { bytes = Files.size(database); modified = LocalDateTime.ofInstant(Files.getLastModifiedTime(database).toInstant(), java.time.ZoneId.systemDefault()); } }
        catch (IOException exception) { bytes=-1; java.util.logging.Logger.getLogger(SqliteSettingsDao.class.getName()).log(java.util.logging.Level.WARNING,"No se pudieron leer los metadatos del archivo SQLite.",exception); }
        return new DatabaseSystemInfo(database.toString(), storage.toString(), connected, version, bytes, modified, lastBackup);
    }

    @Override public Path createBackup(Path destination) {
        if (destination == null) throw new IllegalArgumentException("Selecciona un destino para el respaldo.");
        Path target = destination.toAbsolutePath().normalize();
        if (target.equals(databasePath())) throw new IllegalArgumentException("El respaldo no puede sobrescribir la base activa.");
        if (target.getFileName() == null) throw new IllegalArgumentException("Selecciona un archivo de respaldo.");
        Path parent = target.getParent();
        Path temporary = parent.resolve(target.getFileName() + ".partial-" + UUID.randomUUID());
        try {
            Files.createDirectories(parent);
            try (var connection = DatabaseConnection.getConnection()) {
                if (!(connection instanceof SQLiteConnection sqlite)) throw new SQLException("El controlador actual no expone la API de respaldo SQLite.");
                int result = sqlite.getDatabase().backup("main", temporary.toString(), null);
                if (result != 0) throw new SQLException("SQLite backup terminó con código " + result + ".");
            }
            validateBackup(temporary);
            try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (java.nio.file.AtomicMoveNotSupportedException exception) { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING); }
            return target;
        } catch (SQLException | IOException exception) {
            try { Files.deleteIfExists(temporary); } catch (IOException cleanup) { exception.addSuppressed(cleanup); }
            throw new IllegalStateException("No se pudo crear o validar el respaldo SQLite.", exception);
        }
    }

    @Override public void recordBackupTime(String timestamp) {
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement("INSERT INTO app_setting(setting_key,setting_value) VALUES('last_backup_at',?) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value,updated_at=CURRENT_TIMESTAMP")) {
            statement.setString(1, timestamp); statement.executeUpdate();
        } catch (SQLException exception) { throw failure("registrar fecha del respaldo", exception); }
    }

    private void validateBackup(Path backup) throws SQLException {
        if (!Files.isRegularFile(backup) || fileSize(backup) == 0) throw new SQLException("El respaldo generado está vacío.");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + backup); var statement = connection.createStatement()) {
            try (var result = statement.executeQuery("PRAGMA quick_check")) {
                if (!result.next() || !"ok".equalsIgnoreCase(result.getString(1))) throw new SQLException("quick_check rechazó el respaldo.");
            }
            try (var result = statement.executeQuery("SELECT setting_value FROM app_setting WHERE setting_key='schema_version'")) {
                if (!result.next()) throw new SQLException("El respaldo no contiene la configuración del esquema.");
            }
        }
    }
    private long fileSize(Path path) throws SQLException { try { return Files.size(path); } catch (IOException exception) { throw new SQLException("No se pudo leer el tamaño del respaldo.", exception); } }
    private Path databasePath() { return Path.of(DatabaseConfig.jdbcUrl().substring("jdbc:sqlite:".length())); }
    private Map<String, String> flatten(AppSettings s) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("business_name", s.business().name()); values.put("business_owner", s.business().owner()); values.put("business_address", s.business().address()); values.put("business_phone", s.business().phone()); values.put("business_email", s.business().email()); values.put("business_tax_id", s.business().taxId()); values.put("ticket_message", s.business().ticketMessage()); values.put("business_logo_path", s.business().logoPath());
        values.put("sales_confirm_before_sale", Boolean.toString(s.sales().confirmBeforeSale())); values.put("sales_confirm_before_cancel", Boolean.toString(s.sales().confirmBeforeCancel()));
        values.put("ticket_show_cashier", Boolean.toString(s.ticket().showCashier())); values.put("ticket_show_date_time", Boolean.toString(s.ticket().showDateTime())); values.put("ticket_show_folio", Boolean.toString(s.ticket().showFolio())); values.put("ticket_show_products", Boolean.toString(s.ticket().showProductDetails())); values.put("ticket_show_discounts", Boolean.toString(s.ticket().showDiscounts())); values.put("ticket_paper_format", s.ticket().paperFormat());
        values.put("inventory_low_stock_alerts", Boolean.toString(s.inventory().lowStockAlerts()));
        return values;
    }
    private AppSettings map(Map<String, String> v) {
        var d = AppSettings.defaults();
        return new AppSettings(new AppSettings.BusinessInfo(v.get("business_name"), v.get("business_owner"), v.get("business_address"), v.get("business_phone"), v.get("business_email"), v.get("business_tax_id"), v.get("ticket_message"), v.get("business_logo_path")),
                new AppSettings.SalesPreferences(bool(v,"sales_confirm_before_sale",d.sales().confirmBeforeSale()), bool(v,"sales_confirm_before_cancel",d.sales().confirmBeforeCancel())),
                new AppSettings.TicketPreferences(bool(v,"ticket_show_cashier",true), bool(v,"ticket_show_date_time",true), bool(v,"ticket_show_folio",true), bool(v,"ticket_show_products",true), bool(v,"ticket_show_discounts",true), v.get("ticket_paper_format")),
                new AppSettings.InventoryPreferences(bool(v,"inventory_low_stock_alerts",true)));
    }
    private boolean bool(Map<String,String> values,String key,boolean fallback) { String value=values.get(key); if("true".equalsIgnoreCase(value)) return true; if("false".equalsIgnoreCase(value)) return false; return fallback; }
    private static Map<String,String> defaults() {
        AppSettings d=AppSettings.defaults(); Map<String,String> m=new LinkedHashMap<>();
        m.put("business_name",d.business().name()); m.put("business_owner",d.business().owner()); m.put("business_address",d.business().address()); m.put("business_phone",d.business().phone()); m.put("business_email",d.business().email()); m.put("business_tax_id",d.business().taxId()); m.put("ticket_message",d.business().ticketMessage()); m.put("business_logo_path",d.business().logoPath());
        m.put("sales_confirm_before_sale","true"); m.put("sales_confirm_before_cancel","true"); m.put("ticket_show_cashier","true"); m.put("ticket_show_date_time","true"); m.put("ticket_show_folio","true"); m.put("ticket_show_products","true"); m.put("ticket_show_discounts","true"); m.put("ticket_paper_format","80mm"); m.put("inventory_low_stock_alerts","true"); return m;
    }
    private IllegalStateException failure(String action, SQLException exception) { return new IllegalStateException("No se pudo " + action + ". " + exception.getMessage(), exception); }
}

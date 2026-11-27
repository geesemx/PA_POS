package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.ReportDao;
import mx.com.bienestarpos.model.ReportDefinition;
import mx.com.bienestarpos.model.ReportFilter;
import mx.com.bienestarpos.model.ReportFilterOption;
import mx.com.bienestarpos.model.ReportRow;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SqliteReportDao implements ReportDao {
    private static final Logger LOGGER = Logger.getLogger(SqliteReportDao.class.getName());
    @Override public List<ReportRow> query(ReportDefinition definition, ReportFilter filter) {
        if (definition == null) throw new IllegalArgumentException("Selecciona un reporte.");
        ReportFilter effective = filter == null ? new ReportFilter(null, null, null, null, null, null) : filter;
        String sql = loadSql(definition);
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            if (effective.fromDate() == null) statement.setNull(1, Types.VARCHAR); else statement.setString(1, effective.fromDate().toString());
            if (effective.toDate() == null) statement.setNull(2, Types.VARCHAR); else statement.setString(2, effective.toDate().toString());
            if (effective.categoryId() == null) statement.setNull(3, Types.INTEGER); else statement.setLong(3, effective.categoryId());
            if (effective.subcategoryId() == null) statement.setNull(4, Types.INTEGER); else statement.setLong(4, effective.subcategoryId());
            if (effective.userId() == null) statement.setNull(5, Types.INTEGER); else statement.setLong(5, effective.userId());
            if (effective.limit() == null) statement.setNull(6, Types.INTEGER); else statement.setInt(6, effective.limit());
            if (effective.productId() == null) statement.setNull(7, Types.INTEGER); else statement.setLong(7, effective.productId());
            if (effective.paymentMethod() == null) statement.setNull(8, Types.VARCHAR); else statement.setString(8, effective.paymentMethod().name());
            try (var result = statement.executeQuery()) {
                List<ReportRow> rows = new ArrayList<>();
                while (result.next()) rows.add(new ReportRow(result.getString("item"), result.getString("detail"), decimal(result, "quantity"), decimal(result, "amount")));
                return rows;
            }
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "SQLite report query failed: report=" + definition.id() + ", resource=" + definition.queryPath()
                    + ", database=" + mx.com.bienestarpos.config.DatabaseConfig.jdbcUrl() + ", filters=" + effective, exception);
            throw new IllegalStateException("No se pudo ejecutar el reporte «" + definition.title() + "» (" + definition.queryPath() + ").", exception);
        }
    }

    @Override public List<ReportFilterOption> categories() { return options("SELECT id,name FROM category WHERE active=1 ORDER BY name COLLATE NOCASE"); }
    @Override public List<ReportFilterOption> subcategories(long categoryId) { return options("SELECT id,name FROM subcategory WHERE active=1 AND category_id=? ORDER BY name COLLATE NOCASE", categoryId); }
    @Override public List<ReportFilterOption> users() { return options("SELECT id,display_name || ' · ' || username AS label FROM app_user WHERE active=1 ORDER BY display_name COLLATE NOCASE"); }
    @Override public List<ReportFilterOption> products() { return options("SELECT id,name || ' · ' || internal_code AS label FROM product WHERE active=1 ORDER BY name COLLATE NOCASE"); }
    @Override public String businessName() {
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement("SELECT setting_value FROM app_setting WHERE setting_key='business_name'");
             var result = statement.executeQuery()) {
            if (result.next() && result.getString(1) != null && !result.getString(1).isBlank()) return result.getString(1).trim();
            return "BIENESTARPOS · TIENDA DE ABARROTES";
        } catch (SQLException exception) {
            throw new IllegalStateException("No se pudo cargar el nombre del negocio para el reporte.", exception);
        }
    }

    private List<ReportFilterOption> options(String sql, Long... args) {
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) statement.setLong(i + 1, args[i]);
            try (var result = statement.executeQuery()) { List<ReportFilterOption> options = new ArrayList<>(); while (result.next()) options.add(new ReportFilterOption(result.getLong(1), result.getString(2))); return options; }
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "SQLite report filter lookup failed: sql=" + sql, exception);
            throw new IllegalStateException("No se pudieron cargar las opciones de filtros de reportes.", exception);
        }
    }

    private String loadSql(ReportDefinition definition) {
        try (InputStream input = getClass().getResourceAsStream(definition.queryPath())) {
            if (input == null) throw new IllegalStateException("Falta la consulta de reporte " + definition.queryPath());
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Could not read report SQL resource: " + definition.queryPath(), exception);
            throw new IllegalStateException("No se pudo leer la consulta de reporte " + definition.queryPath() + ".", exception);
        }
    }

    private BigDecimal decimal(java.sql.ResultSet result, String column) throws SQLException {
        String value = result.getString(column);
        return value == null ? null : new BigDecimal(value);
    }
}

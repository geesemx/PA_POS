package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.AnalyticsDao;
import mx.com.bienestarpos.model.AnalyticsFilter;
import mx.com.bienestarpos.model.AnalyticsRawData;
import mx.com.bienestarpos.model.SalesTrendPoint;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class SqliteAnalyticsDao implements AnalyticsDao {
    @Override public AnalyticsRawData load(AnalyticsFilter filter) {
        LocalDate from = filter == null ? null : filter.fromDate();
        LocalDate to = filter == null ? null : filter.toDate();
        if (from != null && to != null && from.isAfter(to)) throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final.");
        try (var connection = DatabaseConnection.getConnection()) {
            BigDecimal gross;
            long transactions;
            try (var statement = connection.prepareStatement("SELECT COALESCE(SUM(total),0),COUNT(*) FROM sale WHERE status='COMPLETED' AND (? IS NULL OR date(sold_at)>=?) AND (? IS NULL OR date(sold_at)<=?)")) {
                datePair(statement, 1, from); datePair(statement, 3, to);
                try (var result = statement.executeQuery()) { result.next(); gross = decimal(result, 1); transactions = result.getLong(2); }
            }
            BigDecimal refunds;
            try (var statement = connection.prepareStatement("SELECT COALESCE(SUM(total_refund),0) FROM sale_return WHERE (? IS NULL OR date(returned_at)>=?) AND (? IS NULL OR date(returned_at)<=?)")) {
                datePair(statement, 1, from); datePair(statement, 3, to);
                try (var result = statement.executeQuery()) { result.next(); refunds = decimal(result, 1); }
            }
            List<AnalyticsRawData.ProductRow> products = new ArrayList<>();
            String productSql = """
                WITH sold AS (
                    SELECT l.product_id,SUM(l.quantity) AS qty FROM sale s JOIN sale_line l ON l.sale_id=s.id
                    WHERE s.status='COMPLETED' AND (? IS NULL OR date(s.sold_at)>=?) AND (? IS NULL OR date(s.sold_at)<=?)
                    GROUP BY l.product_id
                )
                SELECT p.id,p.internal_code,p.name,c.name,p.unit,p.stock,p.minimum_stock,COALESCE(sold.qty,0)
                FROM product p JOIN category c ON c.id=p.category_id LEFT JOIN sold ON sold.product_id=p.id
                WHERE p.active=1 ORDER BY COALESCE(sold.qty,0) DESC,p.name COLLATE NOCASE
                """;
            try (var statement = connection.prepareStatement(productSql)) {
                datePair(statement, 1, from); datePair(statement, 3, to);
                try (var result = statement.executeQuery()) {
                    while (result.next()) products.add(new AnalyticsRawData.ProductRow(result.getLong(1), result.getString(2), result.getString(3), result.getString(4), result.getString(5), decimal(result, 6), decimal(result, 7), decimal(result, 8)));
                }
            }
            List<SalesTrendPoint> trend = new ArrayList<>();
            try (var statement = connection.prepareStatement("SELECT date(sold_at),SUM(total),COUNT(*) FROM sale WHERE status='COMPLETED' AND (? IS NULL OR date(sold_at)>=?) AND (? IS NULL OR date(sold_at)<=?) GROUP BY date(sold_at) ORDER BY date(sold_at)")) {
                datePair(statement, 1, from); datePair(statement, 3, to);
                try (var result = statement.executeQuery()) { while (result.next()) trend.add(new SalesTrendPoint(LocalDate.parse(result.getString(1)), decimal(result, 2), result.getLong(3))); }
            }
            return new AnalyticsRawData(from, to, gross, refunds, transactions, products, trend);
        } catch (SQLException exception) { throw new IllegalStateException("No se pudo consultar el análisis de ventas e inventario: " + exception.getMessage(), exception); }
    }

    private void datePair(java.sql.PreparedStatement statement, int start, LocalDate date) throws SQLException {
        if (date == null) { statement.setNull(start, Types.VARCHAR); statement.setNull(start + 1, Types.VARCHAR); }
        else { statement.setString(start, date.toString()); statement.setString(start + 1, date.toString()); }
    }
    private BigDecimal decimal(java.sql.ResultSet result, int column) throws SQLException {
        String value = result.getString(column); return value == null ? BigDecimal.ZERO : new BigDecimal(value);
    }
}

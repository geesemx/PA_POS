package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.DashboardDao;
import mx.com.bienestarpos.model.DashboardSnapshot;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Consultas de solo lectura del Dashboard, limitadas a datos persistidos. */
public class SqliteDashboardDao implements DashboardDao {
    @Override public DashboardSnapshot loadSnapshot(LocalDate date) {
        try (var connection = DatabaseConnection.getConnection()) {
            BigDecimal todaySales;
            long saleCount;
            try (var ps = connection.prepareStatement("SELECT COALESCE(SUM(total),0),COUNT(*) FROM sale WHERE status='COMPLETED' AND date(sold_at)=?")) {
                ps.setString(1, date.toString());
                try (var rs = ps.executeQuery()) { rs.next(); todaySales = decimal(rs, 1); saleCount = rs.getLong(2); }
            }
            long products, lowStock, outOfStock;
            try (var ps = connection.prepareStatement("SELECT COUNT(*),SUM(CASE WHEN stock>0 AND stock<=minimum_stock THEN 1 ELSE 0 END),SUM(CASE WHEN stock=0 THEN 1 ELSE 0 END) FROM product WHERE active=1"); var rs = ps.executeQuery()) {
                rs.next(); products = rs.getLong(1); lowStock = rs.getLong(2); outOfStock = rs.getLong(3);
            }
            List<DashboardSnapshot.SalesPoint> chart = new ArrayList<>();
            try (var ps = connection.prepareStatement("SELECT strftime('%H:00',sold_at),SUM(total) FROM sale WHERE status='COMPLETED' AND date(sold_at)=? GROUP BY strftime('%H',sold_at) ORDER BY strftime('%H',sold_at)")) {
                ps.setString(1, date.toString()); try (var rs = ps.executeQuery()) { while (rs.next()) chart.add(new DashboardSnapshot.SalesPoint(rs.getString(1), decimal(rs, 2))); }
            }
            List<DashboardSnapshot.TopProduct> top = new ArrayList<>();
            try (var ps = connection.prepareStatement("SELECT p.name,SUM(l.quantity) AS quantity FROM sale s JOIN sale_line l ON l.sale_id=s.id JOIN product p ON p.id=l.product_id WHERE s.status='COMPLETED' GROUP BY p.id,p.name ORDER BY quantity DESC,p.name COLLATE NOCASE LIMIT 5"); var rs = ps.executeQuery()) {
                while (rs.next()) top.add(new DashboardSnapshot.TopProduct(rs.getString(1), rs.getLong(2)));
            }
            List<DashboardSnapshot.RecentSale> recent = new ArrayList<>();
            try (var ps = connection.prepareStatement("SELECT folio,sold_at,total FROM sale WHERE status='COMPLETED' ORDER BY sold_at DESC,id DESC LIMIT 8"); var rs = ps.executeQuery()) {
                while (rs.next()) recent.add(new DashboardSnapshot.RecentSale(rs.getString(1), time(rs.getString(2)), decimal(rs, 3)));
            }
            List<DashboardSnapshot.InventoryAlert> alerts = new ArrayList<>();
            try (var ps = connection.prepareStatement("SELECT name,stock,minimum_stock,unit FROM product WHERE active=1 AND (stock=0 OR (stock>0 AND stock<=minimum_stock)) ORDER BY CASE WHEN stock=0 THEN 0 ELSE 1 END, name COLLATE NOCASE LIMIT 10"); var rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal stock = decimal(rs, 2), minimum = decimal(rs, 3);
                    alerts.add(new DashboardSnapshot.InventoryAlert(rs.getString(1), stock.signum() == 0
                            ? "Agotado · mínimo " + quantity(minimum) + " " + rs.getString(4)
                            : "Bajo stock · " + quantity(stock) + " / " + quantity(minimum) + " " + rs.getString(4)));
                }
            }
            return new DashboardSnapshot(todaySales, saleCount, products, lowStock, outOfStock, chart, top, recent, alerts);
        } catch (SQLException exception) { throw new IllegalStateException("No se pudo cargar el Dashboard desde SQLite.", exception); }
    }

    private BigDecimal decimal(java.sql.ResultSet rs, int column) throws SQLException { String value = rs.getString(column); return value == null ? BigDecimal.ZERO : new BigDecimal(value); }
    private String time(String value) { return LocalDateTime.parse(value.replace(' ', 'T')).format(DateTimeFormatter.ofPattern("HH:mm")); }
    private String quantity(BigDecimal value) { return value.stripTrailingZeros().toPlainString(); }
}

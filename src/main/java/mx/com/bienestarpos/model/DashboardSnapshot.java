package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.util.List;

/** Datos del dashboard; valores ausentes se representan como null y colecciones vacías. */
public record DashboardSnapshot(
        BigDecimal todaySales,
        Long saleCount,
        Long productCount,
        Long lowStockCount,
        Long outOfStockCount,
        List<SalesPoint> sales,
        List<TopProduct> topProducts,
        List<RecentSale> recentSales,
        List<InventoryAlert> inventoryAlerts) {

    public DashboardSnapshot {
        sales = List.copyOf(sales);
        topProducts = List.copyOf(topProducts);
        recentSales = List.copyOf(recentSales);
        inventoryAlerts = List.copyOf(inventoryAlerts);
    }

    public static DashboardSnapshot empty() {
        return new DashboardSnapshot(null, null, null, null, null, List.of(), List.of(), List.of(), List.of());
    }

    public record SalesPoint(String label, BigDecimal amount) { }
    public record TopProduct(String name, long quantity) { }
    public record RecentSale(String ticket, String time, BigDecimal total) { }
    public record InventoryAlert(String product, String detail) { }
}

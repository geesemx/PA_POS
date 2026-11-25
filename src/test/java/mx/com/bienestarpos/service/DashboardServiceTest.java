package mx.com.bienestarpos.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DashboardServiceTest {
    @Test void dashboardStartsWithExplicitEmptyData() {
        var snapshot = new DashboardService().loadSnapshot();
        assertNull(snapshot.todaySales());
        assertNull(snapshot.saleCount());
        assertNull(snapshot.productCount());
        assertNull(snapshot.lowStockCount());
        assertNull(snapshot.outOfStockCount());
        assertTrue(snapshot.sales().isEmpty());
        assertTrue(snapshot.topProducts().isEmpty());
        assertTrue(snapshot.recentSales().isEmpty());
        assertTrue(snapshot.inventoryAlerts().isEmpty());
    }
}

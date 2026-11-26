package mx.com.bienestarpos.service;

import mx.com.bienestarpos.dao.impl.SqliteDashboardDao;
import mx.com.bienestarpos.interfaces.DashboardDao;
import mx.com.bienestarpos.model.DashboardSnapshot;
import mx.com.bienestarpos.model.Permission;

import java.time.LocalDate;
import java.util.Objects;

/** Proporciona indicadores basados en las consultas persistidas del DAO. */
public class DashboardService {
    private final DashboardDao dashboard;
    private final SettingsService settings;
    public DashboardService() { this(new SqliteDashboardDao(), new SettingsService(new mx.com.bienestarpos.dao.impl.SqliteSettingsDao())); }
    public DashboardService(DashboardDao dashboard) { this(dashboard, null); }
    public DashboardService(DashboardDao dashboard, SettingsService settings) { this.dashboard = Objects.requireNonNull(dashboard); this.settings=settings; }
    public DashboardSnapshot loadSnapshot() {
        AccessControlService.require(Permission.DASHBOARD);
        DashboardSnapshot snapshot=dashboard.loadSnapshot(LocalDate.now());
        if (settings==null || settings.lowStockAlertsEnabled()) return snapshot;
        return new DashboardSnapshot(snapshot.todaySales(),snapshot.saleCount(),snapshot.productCount(),snapshot.lowStockCount(),snapshot.outOfStockCount(),snapshot.sales(),snapshot.topProducts(),snapshot.recentSales(),java.util.List.of());
    }
}

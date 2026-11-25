package mx.com.bienestarpos.service;

import mx.com.bienestarpos.model.DashboardSnapshot;

/** Estado del dashboard hasta que las etapas de catálogo, inventario y ventas aporten persistencia real. */
public class DashboardService {
    public DashboardSnapshot loadSnapshot() {
        return DashboardSnapshot.empty();
    }
}

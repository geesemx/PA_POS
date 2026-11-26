package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.DashboardSnapshot;
import java.time.LocalDate;

public interface DashboardDao {
    DashboardSnapshot loadSnapshot(LocalDate date);
}

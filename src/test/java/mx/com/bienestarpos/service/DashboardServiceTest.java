package mx.com.bienestarpos.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

import static org.junit.jupiter.api.Assertions.*;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.util.CurrentSession;

@Tag("unit")
class DashboardServiceTest {
    @Test void serviceDelegatesToDaoAndReturnsRealSnapshot() {
        CurrentSession.start(new User(1, "admin", "Admin", "ADMIN"));
        var expected = new mx.com.bienestarpos.model.DashboardSnapshot(java.math.BigDecimal.ZERO, 0L, 4L, 2L, 1L,
                java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of());
        var service = new DashboardService(date -> expected);
        assertSame(expected, service.loadSnapshot());
        CurrentSession.clear();
    }
}

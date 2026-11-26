package mx.com.bienestarpos.unit;

import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.service.AccessControlService;
import mx.com.bienestarpos.util.CurrentSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class AccessControlServiceTest {
    @AfterEach void clearSession() { CurrentSession.clear(); }

    @Test void administratorCanAccessEveryPermission() {
        CurrentSession.start(new User(1, "admin", "Admin", "ADMIN"));
        for (Permission permission : Permission.values()) assertTrue(AccessControlService.allows(permission), permission.name());
    }

    @Test void cashierOnlyHasPointOfSaleCatalogReadAndOwnSalesHistory() {
        CurrentSession.start(new User(2, "cashier", "Cashier", "CAJERO"));
        assertTrue(AccessControlService.allows(Permission.POS));
        assertTrue(AccessControlService.allows(Permission.PRODUCT_READ));
        assertTrue(AccessControlService.allows(Permission.SALES_READ));
        for (Permission permission : Permission.values()) {
            if (!java.util.Set.of(Permission.POS, Permission.PRODUCT_READ, Permission.SALES_READ).contains(permission))
                assertFalse(AccessControlService.allows(permission), permission.name());
        }
    }

    @Test void missingSessionIsDenied() {
        assertFalse(AccessControlService.allows(Permission.POS));
        assertThrows(SecurityException.class, () -> AccessControlService.require(Permission.POS));
    }
}

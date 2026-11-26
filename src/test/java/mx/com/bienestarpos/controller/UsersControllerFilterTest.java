package mx.com.bienestarpos.controller;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class UsersControllerFilterTest {
    @Test void mapsEachStateFilterWithoutNullableBooleanUnboxing() {
        assertEquals(Boolean.TRUE, UsersController.activeFilterValue("Activos"));
        assertEquals(Boolean.FALSE, UsersController.activeFilterValue("Inactivos"));
        assertNull(UsersController.activeFilterValue("Todos"));
        assertNull(UsersController.activeFilterValue(null));
    }
}

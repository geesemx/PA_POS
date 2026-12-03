package mx.com.bienestarpos.service;

import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.model.UserRole;
import mx.com.bienestarpos.util.CurrentSession;

import java.util.EnumSet;
import java.util.Set;

/** Política central de autorización para la sesión autenticada. */
public final class AccessControlService {
    private static final Set<Permission> ADMIN = EnumSet.allOf(Permission.class);
    private static final Set<Permission> MANAGER = EnumSet.of(Permission.POS, Permission.PRODUCT_READ,
            Permission.SALES_READ, Permission.RETURNS, Permission.CASH_OPEN, Permission.CASH_MOVEMENT,
            Permission.CASH_X_READ, Permission.CASH_Z_CLOSE, Permission.CASH_HISTORY_OWN, Permission.CASH_HISTORY_ALL);
    private static final Set<Permission> CASHIER = EnumSet.of(Permission.POS, Permission.PRODUCT_READ,
            Permission.SALES_READ, Permission.RETURNS, Permission.CASH_OPEN, Permission.CASH_MOVEMENT,
            Permission.CASH_X_READ, Permission.CASH_Z_CLOSE, Permission.CASH_HISTORY_OWN);

    private AccessControlService() {
    }

    public static boolean allows(Permission permission) {
        return CurrentSession.user().map(user -> permissions(user.role()).contains(permission)).orElse(false);
    }

    public static boolean canAuthorizePosOverrides() {
        return CurrentSession.user()
                .map(user -> "ADMIN".equals(user.role()) || "ENCARGADO".equals(user.role()))
                .orElse(false);
    }

    public static void require(Permission permission) {
        if (!allows(permission))
            throw new SecurityException("No tienes permiso para realizar esta operación.");
    }

    public static void requireAdministrator() {
        require(Permission.USERS_MANAGE);
    }

    private static Set<Permission> permissions(String role) {
        try {
            return switch (UserRole.valueOf(role)) {
                case ADMIN -> ADMIN;
                case ENCARGADO -> MANAGER;
                case CAJERO -> CASHIER;
            };
        }
        catch (RuntimeException invalidRole) { return Set.of(); }
    }
}

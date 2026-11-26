package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.UserAdministrationDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.util.CurrentSession;
import mx.com.bienestarpos.util.PasswordHasher;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Validación y reglas administrativas de cuentas; las contraseñas se hashean antes del DAO. */
public class UserManagementService {
    private final UserAdministrationDao users;
    public UserManagementService(UserAdministrationDao users) { this.users = Objects.requireNonNull(users); }

    public List<ManagedUser> search(UserSearchFilter filter) {
        AccessControlService.requireAdministrator();
        return users.findUsers(filter);
    }
    public ManagedUser create(String firstName, String lastName, String username, UserRole role, char[] password, char[] confirmation) {
        try {
            AccessControlService.requireAdministrator();
            String first = validateName(firstName, "nombre"), last = validateName(lastName, "apellidos");
            String normalizedUsername = validateUsername(username); validateRole(role);
            long actorId = CurrentSession.requireUser().id();
            validatePassword(password, confirmation);
            return users.createUser(first, last, normalizedUsername, role, PasswordHasher.hash(password), actorId);
        }
        finally { if (password != null) Arrays.fill(password, '\0'); if (confirmation != null) Arrays.fill(confirmation, '\0'); }
    }
    public ManagedUser update(long id, String firstName, String lastName, String username, UserRole role) {
        AccessControlService.requireAdministrator();
        if (id <= 0) throw new IllegalArgumentException("Selecciona un usuario válido.");
        var actor = CurrentSession.requireUser();
        if (actor.id() == id && (!"ADMIN".equals(role == null ? "" : role.name()))) throw new IllegalArgumentException("No puedes cambiar tu propio rol durante una sesión administrativa.");
        validateRole(role);
        return users.updateUser(id, validateName(firstName, "nombre"), validateName(lastName, "apellidos"), validateUsername(username), role, actor.id());
    }
    public void setActive(long id, boolean active) {
        AccessControlService.requireAdministrator();
        var actor = CurrentSession.requireUser();
        if (id <= 0) throw new IllegalArgumentException("Selecciona un usuario válido.");
        if (actor.id() == id && !active) throw new IllegalArgumentException("No puedes desactivar tu propia cuenta durante la sesión.");
        users.setActive(id, active, actor.id());
    }
    public void resetPassword(long id, char[] password, char[] confirmation) {
        try {
            AccessControlService.requireAdministrator();
            if (id <= 0) throw new IllegalArgumentException("Selecciona un usuario válido.");
            validatePassword(password, confirmation);
            users.resetPassword(id, PasswordHasher.hash(password), CurrentSession.requireUser().id());
        }
        finally { if (password != null) Arrays.fill(password, '\0'); if (confirmation != null) Arrays.fill(confirmation, '\0'); }
    }
    public List<UserAuditEvent> audit(long affectedUserId) {
        AccessControlService.requireAdministrator();
        if (affectedUserId <= 0) throw new IllegalArgumentException("Selecciona un usuario válido.");
        return users.findAuditEvents(affectedUserId);
    }
    public long activeAdministrators() { AccessControlService.requireAdministrator(); return users.activeAdministratorCount(); }

    private String validateName(String value, String label) {
        if (value == null || value.isBlank() || value.trim().length() > 60) throw new IllegalArgumentException("El " + label + " es obligatorio y debe tener hasta 60 caracteres.");
        return value.trim();
    }
    private String validateUsername(String value) {
        if (value == null || !value.trim().matches("[A-Za-z0-9._-]{3,40}")) throw new IllegalArgumentException("El usuario debe tener de 3 a 40 caracteres: letras, números, punto, guion o guion bajo.");
        return value.trim();
    }
    private void validateRole(UserRole role) { if (role == null) throw new IllegalArgumentException("Selecciona un rol válido."); }
    private void validatePassword(char[] password, char[] confirmation) {
        if (password == null || password.length < 10 || password.length > 128) throw new IllegalArgumentException("La contraseña debe tener entre 10 y 128 caracteres.");
        if (!Arrays.equals(password, confirmation)) throw new IllegalArgumentException("La confirmación de contraseña no coincide.");
    }
}

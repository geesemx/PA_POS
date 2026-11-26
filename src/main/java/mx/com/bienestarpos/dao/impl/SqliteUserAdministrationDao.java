package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.UserAdministrationDao;
import mx.com.bienestarpos.model.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Persistencia JDBC de usuarios administrables y eventos de auditoría. */
public class SqliteUserAdministrationDao implements UserAdministrationDao {
    @Override public List<ManagedUser> findUsers(UserSearchFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT id,first_name,last_name,username,role,active,created_at FROM app_user WHERE 1=1");
        if (filter != null && filter.query() != null && !filter.query().isBlank()) sql.append(" AND (first_name LIKE ? ESCAPE '\\' OR last_name LIKE ? ESCAPE '\\' OR username LIKE ? ESCAPE '\\' OR display_name LIKE ? ESCAPE '\\')");
        if (filter != null && filter.role() != null) sql.append(" AND role=?");
        if (filter != null && filter.active() != null) sql.append(" AND COALESCE(active,0)=?");
        sql.append(" ORDER BY active DESC,display_name COLLATE NOCASE,id");
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql.toString())) {
            int i = 1;
            if (filter != null && filter.query() != null && !filter.query().isBlank()) {
                String term = "%" + escapeLike(filter.query().trim()) + "%";
                for (int n = 0; n < 4; n++) ps.setString(i++, term);
            }
            if (filter != null && filter.role() != null) ps.setString(i++, filter.role().name());
            if (filter != null && filter.active() != null) ps.setInt(i, Boolean.TRUE.equals(filter.active()) ? 1 : 0);
            try (var rs = ps.executeQuery()) { List<ManagedUser> rows = new ArrayList<>(); while (rs.next()) rows.add(mapUser(rs)); return rows; }
        } catch (SQLException e) { throw failure("consultar usuarios", e); }
    }

    @Override public ManagedUser createUser(String first, String last, String username, UserRole role, String hash, long actorId) {
        return transaction(c -> {
            requireAdminActor(c, actorId);
            try (var ps = c.prepareStatement("INSERT INTO app_user(username,password_hash,display_name,first_name,last_name,role) VALUES(?,?,?,?,?,?)")) {
                ps.setString(1, username); ps.setString(2, hash); ps.setString(3, displayName(first, last)); ps.setString(4, first); ps.setString(5, last); ps.setString(6, role.name()); ps.executeUpdate();
            }
            long id = lastId(c);
            audit(c, actorId, id, username, "CREATE", "Alta de cuenta con rol " + role.name());
            return findUser(c, id);
        }, "crear usuario");
    }

    @Override public ManagedUser updateUser(long id, String first, String last, String username, UserRole role, long actorId) {
        return transaction(c -> {
            requireAdminActor(c, actorId);
            ManagedUser before = findUser(c, id);
            if (before.active() && before.role() == UserRole.ADMIN && role != UserRole.ADMIN && countAdmins(c) <= 1)
                throw new IllegalStateException("No se puede cambiar el rol del único administrador activo.");
            try (var ps = c.prepareStatement("UPDATE app_user SET first_name=?,last_name=?,display_name=?,username=?,role=? WHERE id=?")) {
                ps.setString(1, first); ps.setString(2, last); ps.setString(3, displayName(first, last)); ps.setString(4, username); ps.setString(5, role.name()); ps.setLong(6, id);
                if (ps.executeUpdate() != 1) throw new SQLException("El usuario ya no existe.");
            }
            String action = before.role() == role ? "UPDATE" : "ROLE_CHANGE";
            audit(c, actorId, id, username, action, "Datos actualizados; rol " + before.role().name() + " → " + role.name());
            return findUser(c, id);
        }, "actualizar usuario");
    }

    @Override public void setActive(long id, boolean active, long actorId) {
        transaction(c -> {
            requireAdminActor(c, actorId);
            ManagedUser user = findUser(c, id);
            if (!active && user.active() && user.role() == UserRole.ADMIN && countAdmins(c) <= 1)
                throw new IllegalStateException("No se puede desactivar el único administrador activo.");
            try (var ps = c.prepareStatement("UPDATE app_user SET active=? WHERE id=? AND (active IS NULL OR active<>?)")) {
                ps.setInt(1, active ? 1 : 0); ps.setLong(2, id); ps.setInt(3, active ? 1 : 0);
                if (ps.executeUpdate() == 0) throw new IllegalStateException("El usuario ya tiene ese estado.");
            }
            audit(c, actorId, id, user.username(), active ? "REACTIVATE" : "DEACTIVATE", active ? "Cuenta reactivada" : "Cuenta desactivada");
            return null;
        }, "cambiar estado del usuario");
    }

    @Override public void resetPassword(long id, String hash, long actorId) {
        transaction(c -> {
            requireAdminActor(c, actorId);
            ManagedUser user = findUser(c, id);
            try (var ps = c.prepareStatement("UPDATE app_user SET password_hash=? WHERE id=?")) { ps.setString(1, hash); ps.setLong(2, id); ps.executeUpdate(); }
            audit(c, actorId, id, user.username(), "PASSWORD_RESET", "Contraseña restablecida; no se registra su valor ni hash");
            return null;
        }, "restablecer contraseña");
    }

    @Override public List<UserAuditEvent> findAuditEvents(long affectedUserId) {
        String sql = "SELECT id,actor_username,affected_username,action,details,occurred_at FROM user_admin_audit WHERE affected_user_id=? ORDER BY occurred_at DESC,id DESC";
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement(sql)) {
            ps.setLong(1, affectedUserId); try (var rs = ps.executeQuery()) {
                List<UserAuditEvent> events = new ArrayList<>();
                while (rs.next()) events.add(new UserAuditEvent(rs.getLong("id"), rs.getString("actor_username"), rs.getString("affected_username"), rs.getString("action"), rs.getString("details"), parseDate(rs.getString("occurred_at"))));
                return events;
            }
        } catch (SQLException e) { throw failure("consultar auditoría de usuarios", e); }
    }

    @Override public long activeAdministratorCount() {
        try (var c = DatabaseConnection.getConnection(); var ps = c.prepareStatement("SELECT COUNT(*) FROM app_user WHERE role='ADMIN' AND active=1"); var rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); }
        catch (SQLException e) { throw failure("contar administradores activos", e); }
    }

    private ManagedUser findUser(Connection c, long id) throws SQLException {
        try (var ps = c.prepareStatement("SELECT id,first_name,last_name,username,role,active,created_at FROM app_user WHERE id=?")) {
            ps.setLong(1, id); try (var rs = ps.executeQuery()) { if (!rs.next()) throw new IllegalArgumentException("El usuario seleccionado no existe."); return mapUser(rs); }
        }
    }
    private ManagedUser mapUser(java.sql.ResultSet rs) throws SQLException {
        int activeValue = rs.getInt("active");
        boolean active = !rs.wasNull() && activeValue == 1;
        return new ManagedUser(rs.getLong("id"), rs.getString("first_name"), rs.getString("last_name"), rs.getString("username"),
                mapRole(rs.getString("role")), active, parseDate(rs.getString("created_at")));
    }
    private UserRole mapRole(String role) throws SQLException {
        if (role == null || role.isBlank()) return null;
        try { return UserRole.valueOf(role); }
        catch (IllegalArgumentException invalidRole) { throw new SQLException("El usuario tiene un rol no reconocido: " + role, invalidRole); }
    }
    private void requireAdminActor(Connection c, long actorId) throws SQLException {
        try (var ps = c.prepareStatement("SELECT 1 FROM app_user WHERE id=? AND active=1 AND role='ADMIN'")) {
            ps.setLong(1, actorId); try (var rs = ps.executeQuery()) { if (!rs.next()) throw new SecurityException("La sesión administrativa ya no está activa o no tiene permiso."); }
        }
    }
    private long countAdmins(Connection c) throws SQLException { try (var ps = c.prepareStatement("SELECT COUNT(*) FROM app_user WHERE role='ADMIN' AND active=1"); var rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); } }
    private void audit(Connection c, long actorId, long targetId, String targetUsername, String action, String details) throws SQLException {
        String actorUsername;
        try (var ps = c.prepareStatement("SELECT username FROM app_user WHERE id=?")) { ps.setLong(1, actorId); try (var rs = ps.executeQuery()) { if (!rs.next()) throw new SQLException("No se encontró el responsable de auditoría."); actorUsername = rs.getString(1); } }
        try (var ps = c.prepareStatement("INSERT INTO user_admin_audit(actor_user_id,affected_user_id,actor_username,affected_username,action,details) VALUES(?,?,?,?,?,?)")) {
            ps.setLong(1, actorId); ps.setLong(2, targetId); ps.setString(3, actorUsername); ps.setString(4, targetUsername); ps.setString(5, action); ps.setString(6, details); ps.executeUpdate();
        }
    }
    private long lastId(Connection c) throws SQLException { try (var st = c.createStatement(); var rs = st.executeQuery("SELECT last_insert_rowid()")) { if (!rs.next()) throw new SQLException("No se obtuvo el ID generado."); return rs.getLong(1); } }
    private String displayName(String first, String last) { return (first + " " + last).trim(); }
    private LocalDateTime parseDate(String raw) { return raw == null ? null : LocalDateTime.parse(raw.replace(' ', 'T')); }
    private String escapeLike(String value) { return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"); }
    private <T> T transaction(SqlWork<T> work, String action) {
        try (var c = DatabaseConnection.getConnection()) {
            c.setAutoCommit(false);
            try { T result = work.run(c); c.commit(); return result; }
            catch (SQLException | RuntimeException e) { try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); } throw e; }
        } catch (SQLException e) { if (e.getMessage() != null && e.getMessage().toLowerCase().contains("unique constraint")) throw new IllegalArgumentException("El nombre de usuario ya está registrado.", e); throw failure(action, e); }
    }
    private IllegalStateException failure(String action, SQLException e) { return new IllegalStateException("No se pudo " + action + ". " + e.getMessage(), e); }
    @FunctionalInterface private interface SqlWork<T> { T run(Connection connection) throws SQLException; }
}

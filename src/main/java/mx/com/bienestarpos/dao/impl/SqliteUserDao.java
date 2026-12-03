package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.UserDao;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.util.PasswordHasher;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SqliteUserDao implements UserDao {
    @Override
    public boolean hasAnyUsers() {
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement("SELECT 1 FROM app_user LIMIT 1"); var result = statement.executeQuery()) {
            return result.next();
        } catch (SQLException exception) { throw new IllegalStateException("Error al consultar usuarios.", exception); }
    }

    @Override
    public User createFirstAdmin(String username, String displayName, char[] password) {
        String sql = "INSERT INTO app_user(username,password_hash,display_name,first_name,last_name,role) VALUES(?,?,?,?,'','ADMIN')";
        try (var connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (var check = connection.prepareStatement("SELECT 1 FROM app_user LIMIT 1"); var result = check.executeQuery()) {
                    if (result.next()) throw new IllegalStateException("El administrador inicial ya fue creado.");
                }
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, username.trim());
                    statement.setString(2, PasswordHasher.hash(password));
                    statement.setString(3, displayName.trim());
                    statement.setString(4, displayName.trim());
                    statement.executeUpdate();
                }
                long id;
                try (var statement = connection.createStatement(); var result = statement.executeQuery("SELECT last_insert_rowid()")) {
                    if (!result.next()) throw new SQLException("No se obtuvo el ID del usuario.");
                    id = result.getLong(1);
                }
                connection.commit();
                return new User(id, username.trim(), displayName.trim(), "ADMIN");
            } catch (RuntimeException | SQLException exception) {
                connection.rollback();
                throw exception;
            }
        } catch (SQLException exception) { throw new IllegalStateException("No se pudo crear el administrador inicial.", exception); }
    }

    @Override
    public Optional<User> findActiveByUsername(String username) {
        String sql = "SELECT id, username, display_name, role FROM app_user WHERE username = ? AND active = 1";
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (var result = statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                return Optional.of(new User(result.getLong("id"), result.getString("username"),
                        result.getString("display_name"), result.getString("role")));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Error al consultar el usuario.", exception);
        }
    }

    @Override
    public List<User> listActiveUsers() {
        String sql = "SELECT id, username, display_name, role FROM app_user WHERE active = 1 "
                + "ORDER BY CASE role WHEN 'ADMIN' THEN 1 WHEN 'ENCARGADO' THEN 2 ELSE 3 END, display_name COLLATE NOCASE";
        try (var connection = DatabaseConnection.getConnection();
             var statement = connection.prepareStatement(sql);
             var result = statement.executeQuery()) {
            List<User> users = new ArrayList<>();
            while (result.next()) {
                users.add(new User(result.getLong("id"), result.getString("username"),
                        result.getString("display_name"), result.getString("role")));
            }
            return List.copyOf(users);
        } catch (SQLException exception) {
            throw new IllegalStateException("Error al consultar los usuarios activos.", exception);
        }
    }

    @Override
    public boolean passwordMatches(String username, char[] password) {
        String sql = "SELECT password_hash FROM app_user WHERE username = ? AND active = 1";
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (var result = statement.executeQuery()) {
                return result.next() && PasswordHasher.verify(password, result.getString(1));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Error al validar las credenciales.", exception);
        }
    }
}

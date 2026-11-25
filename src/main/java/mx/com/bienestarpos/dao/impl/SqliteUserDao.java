package mx.com.bienestarpos.dao.impl;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.interfaces.UserDao;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.util.PasswordHasher;

import java.sql.SQLException;
import java.util.Optional;

public class SqliteUserDao implements UserDao {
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

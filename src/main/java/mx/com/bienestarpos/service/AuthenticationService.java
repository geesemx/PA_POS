package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.UserDao;
import mx.com.bienestarpos.model.User;

import java.util.List;
import java.util.Optional;

public class AuthenticationService {
    private final UserDao userDao;
    public AuthenticationService(UserDao userDao) { this.userDao = userDao; }

    public Optional<User> authenticate(String username, char[] password) {
        if (username == null || username.isBlank() || password == null || password.length == 0) return Optional.empty();
        String normalized = username.trim();
        if (!userDao.passwordMatches(normalized, password)) return Optional.empty();
        return userDao.findActiveByUsername(normalized);
    }

    public boolean hasAnyUsers() { return userDao.hasAnyUsers(); }

    public List<User> listActiveUsers() { return userDao.listActiveUsers(); }

    public List<User> listActiveAuthorizers(long excludeUserId) {
        return userDao.listActiveUsers().stream()
                .filter(u -> u.id() != excludeUserId && ("ADMIN".equals(u.role()) || "ENCARGADO".equals(u.role())))
                .toList();
    }

    public User createFirstAdmin(String username, String displayName, char[] password) {
        if (username == null || !username.matches("[A-Za-z0-9._-]{3,40}")) throw new IllegalArgumentException("El usuario debe tener de 3 a 40 caracteres: letras, números, punto, guion o guion bajo.");
        if (displayName == null || displayName.isBlank() || displayName.trim().length() > 80) throw new IllegalArgumentException("Escribe un nombre visible de hasta 80 caracteres.");
        if (password == null || password.length < 10 || password.length > 128) throw new IllegalArgumentException("La contraseña debe tener entre 10 y 128 caracteres.");
        return userDao.createFirstAdmin(username, displayName, password);
    }
}

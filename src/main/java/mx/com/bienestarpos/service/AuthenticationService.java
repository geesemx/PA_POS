package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.UserDao;
import mx.com.bienestarpos.model.User;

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
}

package mx.com.bienestarpos.util;

import mx.com.bienestarpos.model.User;
import java.util.Optional;

public final class CurrentSession {
    private static User currentUser;
    private CurrentSession() { }
    public static void start(User user) { currentUser = java.util.Objects.requireNonNull(user); }
    public static Optional<User> user() { return Optional.ofNullable(currentUser); }
    public static User requireUser() { return user().orElseThrow(() -> new IllegalStateException("Inicia sesión para registrar movimientos de inventario.")); }
    public static void clear() { currentUser = null; }
}

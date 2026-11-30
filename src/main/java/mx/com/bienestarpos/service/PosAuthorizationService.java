package mx.com.bienestarpos.service;

import mx.com.bienestarpos.dao.impl.SqliteCashDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.interfaces.CashDao;
import mx.com.bienestarpos.interfaces.UserDao;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.util.CurrentSession;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Objects;

/**
 * Verifica credenciales administrativas y deja evidencia inmutable de
 * autorizaciones POS.
 */
public final class PosAuthorizationService {
    private final AuthenticationService authentication;
    private final CashService cash;
    private final CashDao cashDao;

    public PosAuthorizationService() {
        this(new SqliteUserDao(), new CashService(), new SqliteCashDao());
    }

    public PosAuthorizationService(UserDao users, CashService cash, CashDao cashDao) {
        this.authentication = new AuthenticationService(Objects.requireNonNull(users));
        this.cash = Objects.requireNonNull(cash);
        this.cashDao = Objects.requireNonNull(cashDao);
    }

    public User authorize(String username, char[] password, String action, Long productId, String details) {
        AccessControlService.require(Permission.POS);
        var requester = CurrentSession.requireUser();
        if (action == null || !action.matches("[A-Z_]{3,40}"))
            throw new IllegalArgumentException("La acción de autorización no es válida.");
        if (details == null || details.isBlank() || details.length() > 1000)
            throw new IllegalArgumentException("Describe la operación para registrarla en auditoría.");
        if (productId != null && productId <= 0)
            throw new IllegalArgumentException("El producto de la operación no es válido.");
        try {
            User authorizer = authentication.authenticate(username, password)
                    .orElseThrow(
                            () -> new SecurityException("Credenciales de autorización incorrectas o cuenta inactiva."));
            if (!"ADMIN".equals(authorizer.role()) && !"ENCARGADO".equals(authorizer.role()))
                throw new SecurityException(
                        "Solo una cuenta de administrador o encargado puede autorizar esta operación.");
            if (authorizer.id() == requester.id())
                throw new SecurityException("La persona que solicita la operación no puede autorizarse a sí misma.");
            var session = cash.currentForCurrentUser().orElseThrow(
                    () -> new IllegalStateException("No hay un turno propio abierto para registrar la autorización."));
            cashDao.recordPosAuthorization(session.id(), requester.id(), authorizer.id(), action, productId,
                    LocalDateTime.now(),
                    "solicitante=" + requester.username() + " (id=" + requester.id() + "); autorizador=" +
                            authorizer.username() + " (id=" + authorizer.id() + "); " + details.trim());
            return authorizer;
        } finally {
            if (password != null)
                Arrays.fill(password, '\0');
        }
    }
}

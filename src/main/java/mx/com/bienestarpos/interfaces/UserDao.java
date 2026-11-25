package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.User;
import java.util.Optional;

public interface UserDao {
    Optional<User> findActiveByUsername(String username);
    boolean passwordMatches(String username, char[] password);
    boolean hasAnyUsers();
    User createFirstAdmin(String username, String displayName, char[] password);
}

package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.User;
import java.util.List;
import java.util.Optional;

public interface UserDao {
    Optional<User> findActiveByUsername(String username);
    default List<User> listActiveUsers() { return List.of(); }
    boolean passwordMatches(String username, char[] password);
    boolean hasAnyUsers();
    User createFirstAdmin(String username, String displayName, char[] password);
}

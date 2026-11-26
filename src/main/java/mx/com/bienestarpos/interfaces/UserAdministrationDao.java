package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.ManagedUser;
import mx.com.bienestarpos.model.UserAuditEvent;
import mx.com.bienestarpos.model.UserRole;
import mx.com.bienestarpos.model.UserSearchFilter;

import java.util.List;

public interface UserAdministrationDao {
    List<ManagedUser> findUsers(UserSearchFilter filter);
    ManagedUser createUser(String firstName, String lastName, String username, UserRole role, String passwordHash, long actorId);
    ManagedUser updateUser(long id, String firstName, String lastName, String username, UserRole role, long actorId);
    void setActive(long id, boolean active, long actorId);
    void resetPassword(long id, String passwordHash, long actorId);
    List<UserAuditEvent> findAuditEvents(long affectedUserId);
    long activeAdministratorCount();
}

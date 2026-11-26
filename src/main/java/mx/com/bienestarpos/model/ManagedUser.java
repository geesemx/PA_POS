package mx.com.bienestarpos.model;

import java.time.LocalDateTime;

public record ManagedUser(long id, String firstName, String lastName, String username,
                          UserRole role, boolean active, LocalDateTime createdAt) {
    public String displayName() { return (firstName + " " + lastName).trim(); }
}

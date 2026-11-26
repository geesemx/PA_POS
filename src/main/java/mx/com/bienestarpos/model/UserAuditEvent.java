package mx.com.bienestarpos.model;

import java.time.LocalDateTime;

public record UserAuditEvent(long id, String actor, String affectedUser, String action,
                             String details, LocalDateTime occurredAt) { }

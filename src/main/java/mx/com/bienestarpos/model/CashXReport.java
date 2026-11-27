package mx.com.bienestarpos.model;

import java.time.LocalDateTime;

public record CashXReport(long id, String folio, long sessionId, long userId,
                          LocalDateTime createdAt, String snapshotJson) { }

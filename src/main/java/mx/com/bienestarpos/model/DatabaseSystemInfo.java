package mx.com.bienestarpos.model;

import java.time.LocalDateTime;

public record DatabaseSystemInfo(String databasePath, String storagePath, boolean connected,
                                 String schemaVersion, long databaseBytes, LocalDateTime modifiedAt,
                                 String lastBackupAt) { }

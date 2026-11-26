package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.AppSettings;
import mx.com.bienestarpos.model.DatabaseSystemInfo;

import java.nio.file.Path;

public interface SettingsDao {
    AppSettings load();
    void save(AppSettings settings);
    DatabaseSystemInfo systemInfo();
    Path createBackup(Path destination);
    void recordBackupTime(String timestamp);
}

package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.SettingsDao;
import mx.com.bienestarpos.model.AppSettings;
import mx.com.bienestarpos.model.DatabaseSystemInfo;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.model.TicketConfiguration;
import mx.com.bienestarpos.util.BusinessLogoStorage;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

/** Reglas, validación y autorización central del módulo Configuración. */
public class SettingsService {
    private final SettingsDao settings;
    private final BusinessLogoStorage logos;
    public SettingsService(SettingsDao settings) { this(settings, new BusinessLogoStorage()); }
    public SettingsService(SettingsDao settings, BusinessLogoStorage logos) { this.settings=Objects.requireNonNull(settings); this.logos=Objects.requireNonNull(logos); }

    public AppSettings load() { AccessControlService.require(Permission.SETTINGS); return settings.load(); }
    public AppSettings.SalesPreferences salesPreferences() { AccessControlService.require(Permission.POS); return settings.load().sales(); }
    public TicketConfiguration ticketConfiguration() {
        if (!AccessControlService.allows(Permission.POS) && !AccessControlService.allows(Permission.SALES_READ) && !AccessControlService.allows(Permission.RETURNS)) throw new SecurityException("No tienes permiso para consultar los datos de presentación del ticket.");
        var s=settings.load(); var b=s.business(); var t=s.ticket();
        return new TicketConfiguration(b.name(),b.address(),b.phone(),b.email(),b.taxId(),b.ticketMessage(),b.logoPath(),t.showCashier(),t.showDateTime(),t.showFolio(),t.showProductDetails(),t.showDiscounts(),t.paperFormat());
    }
    public boolean lowStockAlertsEnabled() {
        if (!AccessControlService.allows(Permission.DASHBOARD) && !AccessControlService.allows(Permission.INVENTORY_READ)) throw new SecurityException("No tienes permiso para consultar las alertas de inventario.");
        return settings.load().inventory().lowStockAlerts();
    }
    public AppSettings save(AppSettings value) {
        AccessControlService.require(Permission.SETTINGS); validate(value); settings.save(normalize(value)); return settings.load();
    }
    public DatabaseSystemInfo systemInfo() { AccessControlService.require(Permission.SETTINGS); return settings.systemInfo(); }
    public Path createBackup(Path destination) {
        AccessControlService.require(Permission.SETTINGS);
        Path created=settings.createBackup(destination);
        settings.recordBackupTime(LocalDateTime.now().toString());
        return created;
    }
    public String storeBusinessLogo(Path source) throws IOException { AccessControlService.require(Permission.SETTINGS); return logos.store(source); }

    private void validate(AppSettings value) {
        if (value == null || value.business()==null || value.sales()==null || value.ticket()==null || value.inventory()==null) throw new IllegalArgumentException("Completa una configuración válida.");
        var b=value.business();
        required(b.name(),"nombre comercial",100); max(b.owner(),"propietario",100); max(b.address(),"dirección",250); max(b.phone(),"teléfono",30); max(b.email(),"correo",120); max(b.taxId(),"RFC",13); max(b.ticketMessage(),"mensaje de ticket",180);
        String email=text(b.email()), phone=text(b.phone()), taxId=text(b.taxId());
        if (!email.isBlank() && !email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) throw new IllegalArgumentException("El correo electrónico no tiene un formato válido.");
        if (!phone.isBlank() && !phone.matches("[+0-9() .-]{7,30}")) throw new IllegalArgumentException("El teléfono contiene caracteres o longitud no válidos.");
        if (!taxId.isBlank() && !taxId.matches("[A-Za-z&Ññ]{3,4}[0-9]{6}[A-Za-z0-9]{3}")) throw new IllegalArgumentException("El RFC debe tener 12 o 13 caracteres con un formato válido.");
        if (value.ticket().paperFormat()==null || !Set.of("58mm","80mm","Letter").contains(value.ticket().paperFormat())) throw new IllegalArgumentException("Selecciona un formato de ticket compatible.");
        String logo=b.logoPath();
        if (logo==null || logo.isBlank()) return;
        Path relative=Path.of(logo);
        if (relative.isAbsolute() || relative.normalize().startsWith("..") || !logo.startsWith("images/business/")) throw new IllegalArgumentException("La ruta del logotipo debe estar dentro del almacenamiento local administrado.");
        Path root=Path.of(System.getProperty("bienestarpos.data.dir","data")).toAbsolutePath().normalize();
        if (!java.nio.file.Files.isRegularFile(root.resolve(relative).normalize())) throw new IllegalArgumentException("El logotipo guardado ya no existe. Selecciona otra imagen antes de guardar.");
    }
    private void required(String value,String label,int max) { if (value==null || value.isBlank() || value.trim().length()>max) throw new IllegalArgumentException("El "+label+" es obligatorio y debe tener hasta "+max+" caracteres."); }
    private void max(String value,String label,int max) { if (value!=null && value.trim().length()>max) throw new IllegalArgumentException("El campo "+label+" debe tener hasta "+max+" caracteres."); }
    private AppSettings normalize(AppSettings value) {
        var b=value.business(); var t=value.ticket();
        return new AppSettings(new AppSettings.BusinessInfo(b.name().trim(), text(b.owner()), text(b.address()), text(b.phone()), text(b.email()), text(b.taxId()), text(b.ticketMessage()), text(b.logoPath())), value.sales(), new AppSettings.TicketPreferences(t.showCashier(), t.showDateTime(), t.showFolio(), t.showProductDetails(), t.showDiscounts(), t.paperFormat()), value.inventory());
    }
    private String text(String value) { return value==null ? "" : value.trim(); }
}

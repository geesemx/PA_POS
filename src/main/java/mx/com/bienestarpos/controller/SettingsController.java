package mx.com.bienestarpos.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;
import mx.com.bienestarpos.dao.impl.SqliteSettingsDao;
import mx.com.bienestarpos.model.AppSettings;
import mx.com.bienestarpos.model.DatabaseSystemInfo;
import mx.com.bienestarpos.service.SettingsService;

import java.nio.file.Path;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Presentación del módulo; las validaciones y acceso a persistencia viven en SettingsService/DAO. */
public class SettingsController {
    @FXML private TextField businessNameField, ownerField, addressField, phoneField, emailField, taxIdField, ticketMessageField;
    @FXML private TabPane settingsTabs;
    @FXML private ImageView logoPreview;
    @FXML private Label logoPathLabel, statusLabel, connectionLabel, databasePathLabel, databaseSizeLabel, schemaVersionLabel, storagePathLabel, backupDateLabel;
    @FXML private CheckBox confirmSaleCheck, confirmCancelCheck, showCashierCheck, showDateCheck, showFolioCheck, showProductsCheck, showDiscountsCheck, lowStockAlertsCheck;
    @FXML private ComboBox<String> paperFormatCombo;
    private final SettingsService service=new SettingsService(new SqliteSettingsDao());
    private String pendingLogoPath="";
    private AppSettings loadedSettings;
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.forLanguageTag("es-MX"));

    @FXML private void initialize() {
        mx.com.bienestarpos.service.AccessControlService.require(mx.com.bienestarpos.model.Permission.SETTINGS);
        paperFormatCombo.getItems().setAll("58mm","80mm","Letter");
        populate(service.load()); refreshSystemInfo();
    }
    @FXML private void save() {
        try {
            AppSettings value=new AppSettings(new AppSettings.BusinessInfo(businessNameField.getText(),ownerField.getText(),addressField.getText(),phoneField.getText(),emailField.getText(),taxIdField.getText(),ticketMessageField.getText(),pendingLogoPath),
                    new AppSettings.SalesPreferences(confirmSaleCheck.isSelected(),confirmCancelCheck.isSelected()),
                    new AppSettings.TicketPreferences(showCashierCheck.isSelected(),showDateCheck.isSelected(),showFolioCheck.isSelected(),showProductsCheck.isSelected(),showDiscountsCheck.isSelected(),paperFormatCombo.getValue()),
                    new AppSettings.InventoryPreferences(lowStockAlertsCheck.isSelected()));
            if (!value.equals(loadedSettings) && !confirmChanges()) return;
            populate(service.save(value)); statusLabel.setText("Configuración guardada.");
        } catch (RuntimeException exception) { showError(exception); }
    }
    @FXML private void chooseLogo() {
        FileChooser chooser=new FileChooser(); chooser.setTitle("Seleccionar logotipo del negocio"); chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes PNG o JPG","*.png","*.jpg","*.jpeg"));
        var file=chooser.showOpenDialog(businessNameField.getScene().getWindow()); if (file==null) return;
        try { pendingLogoPath=service.storeBusinessLogo(file.toPath()); logoPathLabel.setText(pendingLogoPath); previewLogo(pendingLogoPath); statusLabel.setText("Logotipo copiado al almacenamiento local. Guarda los cambios para asociarlo."); }
        catch (Exception exception) { showError(exception); }
    }
    @FXML private void previewTicket() {
        String business=businessNameField.getText()==null?"":businessNameField.getText().trim();
        StringBuilder preview=new StringBuilder();
        preview.append(business.isBlank()?"BIENESTARPOS":business).append('\n');
        append(preview, addressField.getText()); append(preview, phoneField.getText()); append(preview, emailField.getText()); append(preview, taxIdField.getText().isBlank()?"":"RFC: "+taxIdField.getText());
        preview.append("────────────────────────\n").append(ticketMessageField.getText()==null?"":ticketMessageField.getText()).append("\n\n(Previsualización de encabezado y pie; no representa una venta.)");
        Alert alert=new Alert(Alert.AlertType.INFORMATION); alert.initOwner(businessNameField.getScene().getWindow()); alert.setTitle("Vista previa del ticket"); alert.setHeaderText("Marca y datos del negocio"); alert.setContentText(preview.toString()); alert.getDialogPane().setMinWidth(420); alert.showAndWait();
    }
    @FXML private void refreshSystemInfo() {
        try {
            DatabaseSystemInfo info=service.systemInfo();
            connectionLabel.setText(info.connected()?"Conexión SQLite disponible":"Conexión SQLite no disponible");
            connectionLabel.getStyleClass().removeAll("success-text","error-text"); connectionLabel.getStyleClass().add(info.connected()?"success-text":"error-text");
            databasePathLabel.setText("Base activa: "+info.databasePath());
            databaseSizeLabel.setText(info.databaseBytes()<0?"Tamaño: no disponible":"Tamaño: "+new DecimalFormat("#,##0",java.text.DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-MX"))).format(info.databaseBytes())+" bytes");
            schemaVersionLabel.setText("Versión del esquema: "+info.schemaVersion()); storagePathLabel.setText("Almacenamiento de la aplicación: "+info.storagePath());
            backupDateLabel.setText(info.lastBackupAt().isBlank()?"Último respaldo: no registrado":"Último respaldo: "+formatTime(info.lastBackupAt()));
        } catch (RuntimeException exception) { showError(exception); }
    }
    @FXML private void createBackup() {
        FileChooser chooser=new FileChooser(); chooser.setTitle("Guardar respaldo SQLite"); chooser.setInitialFileName("bienestarpos-respaldo-"+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))+".db"); chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Base SQLite","*.db","*.sqlite"));
        var file=chooser.showSaveDialog(businessNameField.getScene().getWindow()); if (file==null) return;
        try { Path created=service.createBackup(file.toPath()); statusLabel.setText("Respaldo creado y validado: "+created); refreshSystemInfo(); }
        catch (RuntimeException exception) { showError(exception); }
    }
    private void populate(AppSettings s) {
        loadedSettings=s;
        businessNameField.setText(s.business().name()); ownerField.setText(s.business().owner()); addressField.setText(s.business().address()); phoneField.setText(s.business().phone()); emailField.setText(s.business().email()); taxIdField.setText(s.business().taxId()); ticketMessageField.setText(s.business().ticketMessage());
        pendingLogoPath=s.business().logoPath(); logoPathLabel.setText(pendingLogoPath.isBlank()?"Sin logotipo":pendingLogoPath); previewLogo(pendingLogoPath);
        confirmSaleCheck.setSelected(s.sales().confirmBeforeSale()); confirmCancelCheck.setSelected(s.sales().confirmBeforeCancel());
        showCashierCheck.setSelected(s.ticket().showCashier()); showDateCheck.setSelected(s.ticket().showDateTime()); showFolioCheck.setSelected(s.ticket().showFolio()); showProductsCheck.setSelected(s.ticket().showProductDetails()); showDiscountsCheck.setSelected(s.ticket().showDiscounts()); paperFormatCombo.setValue(s.ticket().paperFormat()); lowStockAlertsCheck.setSelected(s.inventory().lowStockAlerts());
    }
    private void append(StringBuilder target,String value) { if (value!=null&&!value.isBlank()) target.append(value.trim()).append('\n'); }
    private boolean confirmChanges() {
        Alert alert=new Alert(Alert.AlertType.CONFIRMATION,"Los cambios actualizarán las preferencias del negocio y la presentación de los siguientes tickets.",ButtonType.CANCEL,ButtonType.OK);
        if(businessNameField.getScene()!=null) alert.initOwner(businessNameField.getScene().getWindow()); alert.setTitle("Confirmar configuración"); alert.setHeaderText("¿Guardar los cambios?"); return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }
    private void previewLogo(String relative) {
        try {
            if(relative==null||relative.isBlank()) { logoPreview.setImage(null); return; }
            Path root=Path.of(System.getProperty("bienestarpos.data.dir","data")).toAbsolutePath().normalize(); Path path=Path.of(relative);
            if(path.isAbsolute()) { logoPreview.setImage(null); return; }
            Path resolved=root.resolve(path).normalize(); if(!resolved.startsWith(root)||!java.nio.file.Files.isRegularFile(resolved)) { logoPreview.setImage(null); return; }
            var image=new javafx.scene.image.Image(resolved.toUri().toString(),56,42,true,true); logoPreview.setImage(image.isError()?null:image);
        } catch(RuntimeException exception) { logoPreview.setImage(null); }
    }
    private String formatTime(String value) { try { return LocalDateTime.parse(value).format(DATE); } catch (RuntimeException invalid) { return value; } }
    private void showError(Throwable e) { statusLabel.setText(e.getMessage()==null?"Ocurrió un error.":e.getMessage()); Alert alert=new Alert(Alert.AlertType.ERROR,statusLabel.getText(),ButtonType.OK); if (businessNameField.getScene()!=null) alert.initOwner(businessNameField.getScene().getWindow()); alert.setHeaderText("Configuración"); alert.showAndWait(); }
}

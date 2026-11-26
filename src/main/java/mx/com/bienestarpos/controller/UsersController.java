package mx.com.bienestarpos.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import mx.com.bienestarpos.dao.impl.SqliteUserAdministrationDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.service.UserManagementService;
import mx.com.bienestarpos.util.CurrentSession;

import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Coordinación de UI para administración; seguridad y persistencia viven en el servicio/DAO. */
public class UsersController {
    @FXML private TextField searchField;
    @FXML private ComboBox<UserRole> roleFilter;
    @FXML private ComboBox<String> stateFilter;
    @FXML private TableView<ManagedUser> usersTable;
    @FXML private TableColumn<ManagedUser, String> nameColumn, usernameColumn, roleColumn, stateColumn, createdColumn;
    @FXML private Label resultLabel, feedbackLabel;
    @FXML private Button editButton, stateButton, passwordButton, auditButton;

    private final UserManagementService service = new UserManagementService(new SqliteUserAdministrationDao());
    private final DateTimeFormatter dateTime = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML private void initialize() {
        mx.com.bienestarpos.service.AccessControlService.require(Permission.USERS_MANAGE);
        nameColumn.setCellValueFactory(c -> text(c.getValue().displayName()));
        usernameColumn.setCellValueFactory(c -> text(c.getValue().username()));
        roleColumn.setCellValueFactory(c -> text(c.getValue().role() == null ? "Sin rol" : c.getValue().role().label()));
        stateColumn.setCellValueFactory(c -> text(Boolean.TRUE.equals(c.getValue().active()) ? "Activo" : "Inactivo"));
        createdColumn.setCellValueFactory(c -> text(c.getValue().createdAt() == null ? "—" : c.getValue().createdAt().format(dateTime)));
        roleFilter.setItems(FXCollections.observableArrayList(UserRole.values())); roleFilter.getItems().add(0, null);
        roleFilter.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(UserRole role) { return role == null ? "Todos los roles" : role.label(); }
            @Override public UserRole fromString(String value) { return null; }
        });
        roleFilter.getSelectionModel().selectFirst();
        stateFilter.setItems(FXCollections.observableArrayList("Todos", "Activos", "Inactivos")); stateFilter.getSelectionModel().selectFirst();
        searchField.textProperty().addListener((o, old, value) -> refresh());
        usersTable.getSelectionModel().selectedItemProperty().addListener((o, old, user) -> updateActions(user));
        refresh(); updateActions(null);
    }

    @FXML private void refresh() {
        try {
            String state = stateFilter.getValue();
            Boolean active = activeFilterValue(state);
            List<ManagedUser> users = service.search(new UserSearchFilter(searchField.getText(), roleFilter.getValue(), active));
            usersTable.setItems(FXCollections.observableArrayList(users));
            resultLabel.setText(users.size() + (users.size() == 1 ? " usuario" : " usuarios"));
            feedbackLabel.setText("");
        } catch (RuntimeException exception) { showError(exception); }
    }

    @FXML private void newUser() {
        userForm(null).ifPresent(form -> {
            char[] password = form.password(), confirmation = form.confirmation();
            try { service.create(form.firstName(), form.lastName(), form.username(), form.role(), password, confirmation); feedbackLabel.setText("Usuario registrado."); refresh(); }
            catch (RuntimeException exception) { showError(exception); }
            finally { Arrays.fill(password, '\0'); Arrays.fill(confirmation, '\0'); }
        });
    }

    @FXML private void editUser() {
        ManagedUser current = selected(); if (current == null) return;
        userForm(current).ifPresent(form -> {
            try {
                ManagedUser updated = service.update(current.id(), form.firstName(), form.lastName(), form.username(), form.role());
                if (updated.id() == CurrentSession.requireUser().id()) {
                    CurrentSession.start(new mx.com.bienestarpos.model.User(updated.id(), updated.username(), updated.displayName(), updated.role().name()));
                }
                feedbackLabel.setText("Cambios guardados."); refresh();
            }
            catch (RuntimeException exception) { showError(exception); }
        });
    }

    @FXML private void toggleState() {
        ManagedUser user = selected(); if (user == null) return;
        boolean next = !user.active();
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                (next ? "Se reactivará" : "Se desactivará") + " la cuenta de " + user.displayName() + ". Las ventas y movimientos históricos se conservarán.", ButtonType.CANCEL, ButtonType.OK);
        confirmation.initOwner(usersTable.getScene().getWindow()); confirmation.setTitle(next ? "Reactivar cuenta" : "Desactivar cuenta");
        if (confirmation.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
        try { service.setActive(user.id(), next); feedbackLabel.setText(next ? "Cuenta reactivada." : "Cuenta desactivada."); refresh(); }
        catch (RuntimeException exception) { showError(exception); }
    }

    @FXML private void resetPassword() {
        ManagedUser user = selected(); if (user == null) return;
        Dialog<char[][]> dialog = new Dialog<>(); dialog.initOwner(usersTable.getScene().getWindow()); dialog.setTitle("Restablecer contraseña"); dialog.setHeaderText("Cuenta: " + user.username() + ". La contraseña actual no se puede consultar.");
        ButtonType save = new ButtonType("Restablecer", ButtonBar.ButtonData.OK_DONE); dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        PasswordField password = new PasswordField(), confirmation = new PasswordField(); password.setPromptText("Nueva contraseña (10–128 caracteres)"); confirmation.setPromptText("Confirmar contraseña");
        dialog.getDialogPane().setContent(new VBox(8, new Label("Nueva contraseña"), password, new Label("Confirmación"), confirmation));
        dialog.setResultConverter(button -> button == save ? new char[][] { password.getText().toCharArray(), confirmation.getText().toCharArray() } : null);
        dialog.showAndWait().ifPresent(values -> {
            try { service.resetPassword(user.id(), values[0], values[1]); feedbackLabel.setText("Contraseña restablecida; el valor no se muestra ni se registra."); }
            catch (RuntimeException exception) { showError(exception); }
            finally { Arrays.fill(values[0], '\0'); Arrays.fill(values[1], '\0'); password.clear(); confirmation.clear(); }
        });
    }

    @FXML private void showAudit() {
        ManagedUser user = selected(); if (user == null) return;
        try {
            List<UserAuditEvent> events = service.audit(user.id());
            TableView<UserAuditEvent> table = new TableView<>(FXCollections.observableArrayList(events));
            table.getColumns().setAll(column("Fecha", 145, e -> e.occurredAt().format(dateTime)),
                    column("Responsable", 145, UserAuditEvent::actor), column("Acción", 125, UserAuditEvent::action),
                    column("Detalles", 310, UserAuditEvent::details));
            table.setPrefHeight(360);
            Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(usersTable.getScene().getWindow()); dialog.setTitle("Actividad de " + user.username());
            dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE); dialog.getDialogPane().setContent(table); dialog.showAndWait();
        } catch (RuntimeException exception) { showError(exception); }
    }

    private java.util.Optional<UserForm> userForm(ManagedUser current) {
        boolean creating = current == null;
        Dialog<UserForm> dialog = new Dialog<>(); dialog.initOwner(usersTable.getScene().getWindow());
        dialog.setTitle(creating ? "Registrar usuario" : "Editar usuario");
        dialog.setHeaderText(creating ? "Crea una cuenta de acceso. La contraseña se almacenará mediante hash seguro." : "Actualiza los datos de cuenta. La identidad de ventas pasadas conserva su nombre de cajero.");
        ButtonType save = new ButtonType(creating ? "Registrar" : "Guardar cambios", ButtonBar.ButtonData.OK_DONE); dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        TextField first = new TextField(creating ? "" : current.firstName()); first.setPromptText("Nombre");
        TextField last = new TextField(creating ? "" : current.lastName()); last.setPromptText("Apellidos");
        TextField username = new TextField(creating ? "" : current.username()); username.setPromptText("Nombre de usuario");
        ComboBox<UserRole> role = new ComboBox<>(FXCollections.observableArrayList(UserRole.values())); role.setMaxWidth(Double.MAX_VALUE); role.setValue(creating ? UserRole.CAJERO : current.role());
        PasswordField password = new PasswordField(), confirmation = new PasswordField();
        VBox form = new VBox(7, new Label("Nombre *"), first, new Label("Apellidos *"), last, new Label("Nombre de usuario *"), username,
                new Label("Rol *"), role);
        if (creating) form.getChildren().addAll(new Label("Contraseña *"), password, new Label("Confirmación *"), confirmation);
        dialog.getDialogPane().setContent(form); dialog.getDialogPane().setPrefWidth(470);
        dialog.setResultConverter(button -> null);
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(save);
        saveButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            if (first.getText().isBlank() || last.getText().isBlank() || username.getText().isBlank() || role.getValue() == null) { showMessage("Completa los campos obligatorios y el rol."); return; }
            if (creating && (password.getText().isBlank() || confirmation.getText().isBlank())) { showMessage("La contraseña y su confirmación son obligatorias."); return; }
            char[] passwordValue = creating ? password.getText().toCharArray() : new char[0];
            char[] confirmationValue = creating ? confirmation.getText().toCharArray() : new char[0];
            password.clear(); confirmation.clear();
            dialog.setResult(new UserForm(first.getText(), last.getText(), username.getText(), role.getValue(), passwordValue, confirmationValue));
            dialog.close();
        });
        return dialog.showAndWait();
    }

    private void updateActions(ManagedUser user) {
        boolean selected = user != null; editButton.setDisable(!selected); passwordButton.setDisable(!selected); auditButton.setDisable(!selected);
        stateButton.setDisable(!selected); stateButton.setText(user == null || user.active() ? "Desactivar" : "Reactivar");
        if (selected && user.id() == CurrentSession.requireUser().id()) stateButton.setDisable(true);
    }
    private ManagedUser selected() { ManagedUser user = usersTable.getSelectionModel().getSelectedItem(); if (user == null) showMessage("Selecciona un usuario de la tabla."); return user; }
    private SimpleStringProperty text(String value) { return new SimpleStringProperty(value == null ? "" : value); }
    static Boolean activeFilterValue(String state) {
        if ("Activos".equals(state)) return Boolean.TRUE;
        if ("Inactivos".equals(state)) return Boolean.FALSE;
        return null;
    }
    private <T> TableColumn<T, String> column(String title, double width, java.util.function.Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(title); column.setPrefWidth(width); column.setCellValueFactory(c -> text(value.apply(c.getValue()))); return column;
    }
    private void showMessage(String message) { Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK); alert.initOwner(usersTable.getScene().getWindow()); alert.showAndWait(); }
    private void showError(Throwable exception) { feedbackLabel.setText(exception.getMessage()); Alert alert = new Alert(Alert.AlertType.ERROR, exception.getMessage(), ButtonType.OK); if (usersTable.getScene() != null) alert.initOwner(usersTable.getScene().getWindow()); alert.setHeaderText("Administración de usuarios"); alert.showAndWait(); }

    private record UserForm(String firstName, String lastName, String username, UserRole role, char[] password, char[] confirmation) { }
}

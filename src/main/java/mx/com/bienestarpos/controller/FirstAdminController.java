package mx.com.bienestarpos.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.util.NavigationManager;

import java.util.Arrays;

public class FirstAdminController {
    @FXML private TextField usernameField;
    @FXML private TextField displayNameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label feedbackLabel;
    private final AuthenticationService service = new AuthenticationService(new SqliteUserDao());

    @FXML private void createAdmin() {
        char[] password = passwordField.getText().toCharArray();
        char[] confirmation = confirmPasswordField.getText().toCharArray();
        try {
            if (!Arrays.equals(password, confirmation)) throw new IllegalArgumentException("Las contraseñas no coinciden.");
            service.createFirstAdmin(usernameField.getText(), displayNameField.getText(), password);
            feedbackLabel.setText("Administrador creado. Inicia sesión con tus nuevas credenciales.");
            passwordField.clear(); confirmPasswordField.clear();
            NavigationManager.showLogin();
        } catch (RuntimeException exception) {
            feedbackLabel.setText(exception.getMessage());
        } finally {
            Arrays.fill(password, '\0'); Arrays.fill(confirmation, '\0');
        }
    }
}

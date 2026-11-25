package mx.com.bienestarpos.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.util.NavigationManager;

public class LoginController {
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label feedbackLabel;
    private final AuthenticationService authenticationService = new AuthenticationService(new SqliteUserDao());

    @FXML
    private void handleLogin() {
        char[] password = passwordField.getText().toCharArray();
        try {
            var user = authenticationService.authenticate(usernameField.getText(), password);
            if (user.isPresent()) {
                mx.com.bienestarpos.util.CurrentSession.start(user.get());
                passwordField.clear();
                NavigationManager.showHome();
            } else {
                feedbackLabel.setText("Usuario o contraseña incorrectos.");
                passwordField.clear();
            }
        } catch (RuntimeException exception) {
            GlobalExceptionHandler.show(usernameField.getScene().getWindow(), "No se pudo iniciar sesión.", exception);
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
    }
}

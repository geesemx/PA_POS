package mx.com.bienestarpos.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.model.UserRole;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.util.CurrentSession;
import mx.com.bienestarpos.util.NavigationManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class LoginController {
    @FXML private FlowPane usersGrid;
    @FXML private Label selectedUserLabel;
    @FXML private PasswordField passwordField;
    @FXML private Label feedbackLabel;
    @FXML private Button loginButton;

    private final AuthenticationService authenticationService = new AuthenticationService(new SqliteUserDao());
    private final List<VBox> userCards = new ArrayList<>();
    private User selectedUser;

    @FXML
    private void initialize() {
        loadUserCards();
    }

    private void loadUserCards() {
        usersGrid.getChildren().clear();
        userCards.clear();
        try {
            List<User> users = authenticationService.listActiveUsers();
            if (users.isEmpty()) {
                selectedUserLabel.setText("No hay usuarios activos disponibles.");
                passwordField.setDisable(true);
                loginButton.setDisable(true);
                return;
            }
            for (User user : users) {
                VBox card = buildUserCard(user);
                userCards.add(card);
                usersGrid.getChildren().add(card);
            }
            if (users.size() == 1) {
                selectUser(users.getFirst(), userCards.getFirst());
            } else {
                passwordField.setDisable(true);
                loginButton.setDisable(true);
            }
        } catch (RuntimeException exception) {
            feedbackLabel.setText("No se pudieron cargar los usuarios: " + exception.getMessage());
        }
    }

    private VBox buildUserCard(User user) {
        Label avatar = new Label(initials(user.displayName()));
        avatar.getStyleClass().addAll("user-tile-avatar", roleAvatarClass(user.role()));

        Label name = new Label(user.displayName());
        name.getStyleClass().add("user-tile-name");
        name.setWrapText(true);

        Label role = new Label(roleLabel(user.role()));
        role.getStyleClass().addAll("user-tile-role", roleBadgeClass(user.role()));

        Label username = new Label("@" + user.username());
        username.getStyleClass().add("user-tile-username");

        VBox card = new VBox(6, avatar, name, role, username);
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(175);
        card.setMinWidth(165);
        card.getStyleClass().add("user-tile-card");
        card.setOnMouseClicked(event -> selectUser(user, card));
        return card;
    }

    private void selectUser(User user, VBox card) {
        selectedUser = user;
        for (VBox c : userCards) c.getStyleClass().remove("user-tile-card-selected");
        card.getStyleClass().add("user-tile-card-selected");
        selectedUserLabel.setText("Contraseña para " + user.displayName() + " (" + roleLabel(user.role()) + ")");
        feedbackLabel.setText("");
        passwordField.setDisable(false);
        loginButton.setDisable(false);
        passwordField.clear();
        Platform.runLater(passwordField::requestFocus);
    }

    @FXML
    private void handleLogin() {
        if (selectedUser == null) {
            feedbackLabel.setText("Selecciona primero tu usuario en los recuadros.");
            return;
        }
        char[] password = passwordField.getText().toCharArray();
        try {
            var user = authenticationService.authenticate(selectedUser.username(), password);
            if (user.isPresent()) {
                CurrentSession.start(user.get());
                passwordField.clear();
                NavigationManager.showHome();
            } else {
                feedbackLabel.setText("Contraseña incorrecta para " + selectedUser.displayName() + ".");
                passwordField.clear();
                passwordField.requestFocus();
            }
        } catch (RuntimeException exception) {
            GlobalExceptionHandler.show(passwordField.getScene().getWindow(), "No se pudo iniciar sesión.", exception);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private String initials(String displayName) {
        if (displayName == null || displayName.isBlank()) return "U";
        String[] parts = displayName.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase();
    }

    private String roleLabel(String role) {
        try { return UserRole.valueOf(role).label(); }
        catch (RuntimeException ignored) { return role; }
    }

    private String roleAvatarClass(String role) {
        return switch (role) {
            case "ADMIN" -> "user-avatar-admin";
            case "ENCARGADO" -> "user-avatar-manager";
            default -> "user-avatar-cashier";
        };
    }

    private String roleBadgeClass(String role) {
        return switch (role) {
            case "ADMIN" -> "user-role-admin";
            case "ENCARGADO" -> "user-role-manager";
            default -> "user-role-cashier";
        };
    }
}

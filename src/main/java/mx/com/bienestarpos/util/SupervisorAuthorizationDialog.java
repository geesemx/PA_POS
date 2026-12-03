package mx.com.bienestarpos.util;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.model.UserRole;
import mx.com.bienestarpos.service.AccessControlService;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.service.PosAuthorizationService;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Modal reutilizable de autorización por Encargado o Administrador con selector visual de usuarios. */
public final class SupervisorAuthorizationDialog {
    private SupervisorAuthorizationDialog() { }

    public static Optional<User> request(Window owner, PosAuthorizationService authorizationService,
                                         String action, Long productId, String operationDetails) {
        if (AccessControlService.canAuthorizePosOverrides()) {
            return CurrentSession.user();
        }
        long requesterId = CurrentSession.user().map(User::id).orElse(-1L);
        var authService = new AuthenticationService(new SqliteUserDao());
        List<User> authorizers = authService.listActiveAuthorizers(requesterId);

        Dialog<User> dialog = new Dialog<>();
        if (owner != null) dialog.initOwner(owner);
        dialog.setTitle("Autorización de Encargado / Admin");
        var css = SupervisorAuthorizationDialog.class.getResource("/css/app.css");
        if (css != null) dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        dialog.getDialogPane().getStyleClass().add("pos-dialog-pane");

        User[] approved = new User[1];
        User[] selected = new User[1];
        dialog.setResultConverter(btn -> approved[0]);

        Label icon = new Label("🔒");
        icon.getStyleClass().add("pos-modal-icon");
        Label title = new Label("Autorización Requerida");
        title.getStyleClass().add("pos-modal-title");
        Label badge = new Label("ENCARGADO / ADMIN");
        badge.getStyleClass().add("pos-badge");
        Button xBtn = new Button("×");
        xBtn.getStyleClass().add("pos-modal-close");
        xBtn.setOnAction(e -> { approved[0] = null; dialog.setResult(null); dialog.close(); });
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox headerRow = new HBox(10, icon, title, badge, sp, xBtn);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        Label info = new Label("Selecciona un Encargado o Administrador, ingresa su contraseña y el motivo para auditar la operación.");
        info.setWrapText(true);
        info.getStyleClass().add("pos-modal-subtitle");

        FlowPane cardsGrid = new FlowPane(10, 10);
        cardsGrid.setAlignment(Pos.CENTER_LEFT);
        cardsGrid.getStyleClass().add("login-users-grid");

        PasswordField password = new PasswordField();
        password.setPromptText("Contraseña del autorizador");
        password.getStyleClass().add("pos-auth-input");

        TextField reason = new TextField();
        reason.setPromptText("Motivo de la operación (obligatorio)");
        reason.getStyleClass().add("pos-auth-input");

        Label selectedLbl = new Label(authorizers.isEmpty()
                ? "No hay cuentas de Encargado o Administrador disponibles."
                : "Selecciona un autorizador:");
        selectedLbl.getStyleClass().add("form-label");

        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);

        List<VBox> cardNodes = new ArrayList<>();
        Runnable[] selectFirst = new Runnable[1];
        for (User sup : authorizers) {
            Label avatar = new Label(initials(sup.displayName()));
            avatar.getStyleClass().addAll("user-tile-avatar",
                    "ADMIN".equals(sup.role()) ? "user-avatar-admin" : "user-avatar-manager");
            Label name = new Label(sup.displayName());
            name.getStyleClass().add("user-tile-name");
            name.setWrapText(true);
            Label role = new Label(roleLabel(sup.role()));
            role.getStyleClass().addAll("user-tile-role",
                    "ADMIN".equals(sup.role()) ? "user-role-admin" : "user-role-manager");

            VBox card = new VBox(5, avatar, name, role);
            card.setAlignment(Pos.CENTER);
            card.setPrefWidth(150);
            card.getStyleClass().add("user-tile-card");
            Runnable pick = () -> {
                selected[0] = sup;
                for (VBox node : cardNodes) node.getStyleClass().remove("user-tile-card-selected");
                card.getStyleClass().add("user-tile-card-selected");
                selectedLbl.setText("Autoriza: " + sup.displayName() + " (" + roleLabel(sup.role()) + ")");
                error.setText("");
                Platform.runLater(password::requestFocus);
            };
            card.setOnMouseClicked(e -> pick.run());
            cardNodes.add(card);
            cardsGrid.getChildren().add(card);
            if (selectFirst[0] == null) selectFirst[0] = pick;
        }
        if (authorizers.size() == 1 && selectFirst[0] != null) selectFirst[0].run();

        ScrollPane cardsScroll = new ScrollPane(cardsGrid);
        cardsScroll.setFitToWidth(true);
        cardsScroll.setPrefViewportHeight(140);
        cardsScroll.getStyleClass().add("login-users-scroll");

        Label passLbl = new Label("Contraseña");
        passLbl.getStyleClass().add("form-label");
        Label reasonLbl = new Label("Motivo");
        reasonLbl.getStyleClass().add("form-label");

        VBox form = new VBox(10, headerRow, new Separator(), info, selectedLbl, cardsScroll,
                passLbl, password, reasonLbl, reason, error);
        form.getStyleClass().add("pos-modal-container");
        form.setPrefWidth(520);

        ButtonType approveType = new ButtonType("Autorizar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, approveType);
        Button cancelBtn = (Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelBtn.setText("Cancelar");
        cancelBtn.getStyleClass().add("pos-modal-cancel");
        Button approve = (Button) dialog.getDialogPane().lookupButton(approveType);
        approve.getStyleClass().add("pos-modal-primary");
        approve.setDisable(authorizers.isEmpty());

        dialog.getDialogPane().setContent(form);
        approve.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            if (selected[0] == null) {
                error.setText("Selecciona primero un Encargado o Administrador en los recuadros.");
                return;
            }
            if (reason.getText().isBlank()) {
                error.setText("El motivo es obligatorio para la auditoría.");
                reason.requestFocus();
                return;
            }
            char[] secret = password.getText().toCharArray();
            password.clear();
            try {
                User authorizer = authorizationService.authorize(selected[0].username(), secret, action, productId,
                        operationDetails + "; motivo=" + reason.getText().trim());
                approved[0] = authorizer;
                dialog.setResult(authorizer);
                dialog.close();
            } catch (RuntimeException failure) {
                error.setText(failure.getMessage() == null ? "No se pudo autorizar la operación." : failure.getMessage());
                password.requestFocus();
            }
        });

        dialog.showAndWait();
        return Optional.ofNullable(approved[0]);
    }

    private static String initials(String displayName) {
        if (displayName == null || displayName.isBlank()) return "S";
        String[] parts = displayName.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase();
    }

    private static String roleLabel(String role) {
        try { return UserRole.valueOf(role).label(); }
        catch (RuntimeException ignored) { return role; }
    }
}

package mx.com.bienestarpos.exception;

import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

public final class GlobalExceptionHandler {
    private GlobalExceptionHandler() { }

    public static void show(Window owner, String message, Throwable exception) {
        String detail = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error de BienestarPOS");
        alert.setHeaderText(message);
        alert.getDialogPane().setContent(new VBox(8, new Label(detail)));
        if (owner != null) alert.initOwner(owner);
        alert.showAndWait();
    }
}

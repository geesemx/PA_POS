package mx.com.bienestarpos.exception;

import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class GlobalExceptionHandler {
    private static final Logger LOGGER = Logger.getLogger(GlobalExceptionHandler.class.getName());
    private GlobalExceptionHandler() { }

    public static void show(Window owner, String message, Throwable exception) {
        if (exception == null) exception = new IllegalStateException("Se recibió un error sin detalle.");
        LOGGER.log(Level.SEVERE, message, exception);
        Throwable rootCause = rootCause(exception);
        String detail = rootCause.getClass().getSimpleName() + ": " +
                (rootCause.getMessage() == null ? "Sin mensaje de causa raíz." : rootCause.getMessage());
        StringWriter trace = new StringWriter();
        exception.printStackTrace(new PrintWriter(trace));
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error de BienestarPOS");
        alert.setHeaderText(message);
        Label summary = new Label(detail);
        summary.setWrapText(true);
        Label stackTrace = new Label(trace.toString());
        stackTrace.setWrapText(true);
        javafx.scene.control.TitledPane details = new javafx.scene.control.TitledPane("Detalles técnicos", stackTrace);
        details.setExpanded(false);
        alert.getDialogPane().setContent(new VBox(8, summary, details));
        if (owner != null) alert.initOwner(owner);
        alert.showAndWait();
    }

    private static Throwable rootCause(Throwable exception) {
        Throwable cause = exception;
        while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
        return cause;
    }
}

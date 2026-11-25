package mx.com.bienestarpos.util;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;

import java.io.IOException;

public final class NavigationManager {
    private static Stage stage;
    private NavigationManager() { }
    public static void initialize(Stage primaryStage) { stage = primaryStage; }

    public static void showLogin() { show("/fxml/login.fxml", "BienestarPOS | Acceso", 480, 620); }
    public static void showFirstAdmin() { show("/fxml/first-admin.fxml", "BienestarPOS | Configuración inicial", 560, 700); }
    public static void showHome() { show("/fxml/main-layout.fxml", "BienestarPOS | Panel principal", 1100, 720); }

    private static void show(String resource, String title, double width, double height) {
        try {
            Parent root = FXMLLoader.load(NavigationManager.class.getResource(resource));
            Scene scene = new Scene(root, width, height);
            var stylesheet = NavigationManager.class.getResource("/css/app.css");
            if (stylesheet != null) scene.getStylesheets().add(stylesheet.toExternalForm());
            stage.setTitle(title);
            stage.setMinWidth(420);
            stage.setMinHeight(560);
            stage.setScene(scene);
            stage.show();
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(stage, "No se pudo cargar la pantalla solicitada.", exception);
            throw new IllegalStateException("Error de navegación hacia " + resource, exception);
        }
    }
}

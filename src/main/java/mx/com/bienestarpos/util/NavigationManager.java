package mx.com.bienestarpos.util;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class NavigationManager {
    private static final Logger LOGGER = Logger.getLogger(NavigationManager.class.getName());
    private static Stage stage;
    private NavigationManager() { }
    public static void initialize(Stage primaryStage) { stage = primaryStage; }

    public static void showLogin() { show("/fxml/login.fxml", "BienestarPOS | Acceso", 480, 620); }
    public static void showFirstAdmin() { show("/fxml/first-admin.fxml", "BienestarPOS | Configuración inicial", 560, 700); }
    public static void showHome() { show("/fxml/main-layout.fxml", "BienestarPOS | Panel principal", 1100, 720); }

    private static void show(String resource, String title, double width, double height) {
        Objects.requireNonNull(stage, "NavigationManager no se ha inicializado con el Stage principal.");
        URL location = NavigationManager.class.getResource(resource);
        if (location == null) {
            IllegalStateException exception = new IllegalStateException("No existe el recurso classpath " + resource);
            LOGGER.log(Level.SEVERE, "No se encontró el FXML solicitado: " + resource, exception);
            GlobalExceptionHandler.show(stage, "No se encontró la pantalla " + resource, exception);
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(location);
            Parent root = loader.load();
            Scene scene = new Scene(root, width, height);
            var stylesheet = NavigationManager.class.getResource("/css/app.css");
            if (stylesheet != null) scene.getStylesheets().add(stylesheet.toExternalForm());
            stage.setTitle(title);
            stage.setMinWidth(420);
            stage.setMinHeight(560);
            stage.setScene(scene);
            stage.show();
        } catch (IOException | RuntimeException exception) {
            IllegalStateException contextual = new IllegalStateException(
                    "No se pudo cargar el FXML " + resource + " desde " + location.toExternalForm(), exception);
            LOGGER.log(Level.SEVERE, contextual.getMessage(), contextual);
            GlobalExceptionHandler.show(stage, "No se pudo cargar la pantalla " + resource, contextual);
        }
    }
}

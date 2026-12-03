package mx.com.bienestarpos.util;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Screen;
import javafx.stage.Stage;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class NavigationManager {
    private static final Logger LOGGER = Logger.getLogger(NavigationManager.class.getName());
    private static final double MIN_WINDOW_WIDTH = 420;
    private static final double MIN_WINDOW_HEIGHT = 560;
    private static final String STYLESHEET_RESOURCE = "/css/app.css";
    private static final String APP_ICON_RESOURCE = "/images/app-icon.png";

    private static Stage stage;

    private NavigationManager() { }

    public static void initialize(Stage primaryStage) {
        stage = Objects.requireNonNull(primaryStage, "El Stage principal no puede ser nulo.");
        stage.setMinWidth(MIN_WINDOW_WIDTH);
        stage.setMinHeight(MIN_WINDOW_HEIGHT);
        applyAppIcon(stage);
    }

    private static void applyAppIcon(Stage targetStage) {
        URL iconUrl = NavigationManager.class.getResource(APP_ICON_RESOURCE);
        if (iconUrl != null) {
            targetStage.getIcons().setAll(new Image(iconUrl.toExternalForm()));
        }
    }

    public static void showLogin() { show("/fxml/login.fxml", "BienestarPOS | Acceso", 720, 640); }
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
            applyRoot(stage, root, title, width, height);
        } catch (IOException | RuntimeException exception) {
            IllegalStateException contextual = new IllegalStateException(
                    "No se pudo cargar el FXML " + resource + " desde " + location.toExternalForm(), exception);
            LOGGER.log(Level.SEVERE, contextual.getMessage(), contextual);
            GlobalExceptionHandler.show(stage, "No se pudo cargar la pantalla " + resource, contextual);
        }
    }

    static void applyRoot(Stage targetStage, Parent root, String title, double preferredWidth, double preferredHeight) {
        Scene existingScene = targetStage.getScene();
        if (existingScene == null) {
            Scene scene = new Scene(root, preferredWidth, preferredHeight);
            ensureStylesheet(scene);
            targetStage.setTitle(title);
            targetStage.setMinWidth(MIN_WINDOW_WIDTH);
            targetStage.setMinHeight(MIN_WINDOW_HEIGHT);
            targetStage.setScene(scene);
            targetStage.show();
            return;
        }

        boolean wasFullScreen = targetStage.isFullScreen();
        boolean wasMaximized = targetStage.isMaximized();

        ensureStylesheet(existingScene);
        existingScene.setRoot(root);
        targetStage.setTitle(title);

        if (wasFullScreen) {
            if (!targetStage.isFullScreen()) {
                targetStage.setFullScreen(true);
            }
            Platform.runLater(() -> {
                if (!targetStage.isFullScreen()) {
                    targetStage.setFullScreen(true);
                }
            });
        } else if (wasMaximized) {
            if (!targetStage.isMaximized()) {
                targetStage.setMaximized(true);
            }
            Platform.runLater(() -> {
                if (!targetStage.isMaximized() && !targetStage.isFullScreen()) {
                    targetStage.setMaximized(true);
                }
            });
        } else {
            expandWindowIfNeeded(targetStage, preferredWidth, preferredHeight);
        }

        if (!targetStage.isShowing()) {
            targetStage.show();
        }
    }

    private static void ensureStylesheet(Scene scene) {
        URL stylesheet = NavigationManager.class.getResource(STYLESHEET_RESOURCE);
        if (stylesheet == null) return;
        String externalForm = stylesheet.toExternalForm();
        if (!scene.getStylesheets().contains(externalForm)) {
            scene.getStylesheets().add(externalForm);
        }
    }

    private static void expandWindowIfNeeded(Stage targetStage, double preferredWidth, double preferredHeight) {
        Rectangle2D screenBounds = currentScreenBounds(targetStage);
        WindowBounds adjusted = computeExpandedBounds(
                targetStage.getX(), targetStage.getY(),
                targetStage.getWidth(), targetStage.getHeight(),
                preferredWidth, preferredHeight,
                screenBounds);
        if (adjusted.width() > targetStage.getWidth()) {
            targetStage.setWidth(adjusted.width());
            if (adjusted.x() != targetStage.getX()) {
                targetStage.setX(adjusted.x());
            }
        }
        if (adjusted.height() > targetStage.getHeight()) {
            targetStage.setHeight(adjusted.height());
            if (adjusted.y() != targetStage.getY()) {
                targetStage.setY(adjusted.y());
            }
        }
    }

    static WindowBounds computeExpandedBounds(double currentX, double currentY,
                                              double currentWidth, double currentHeight,
                                              double preferredWidth, double preferredHeight,
                                              Rectangle2D screenBounds) {
        double safeWidth = Double.isFinite(currentWidth) && currentWidth > 0 ? currentWidth : preferredWidth;
        double safeHeight = Double.isFinite(currentHeight) && currentHeight > 0 ? currentHeight : preferredHeight;
        double targetWidth = Math.min(Math.max(safeWidth, preferredWidth), screenBounds.getWidth());
        double targetHeight = Math.min(Math.max(safeHeight, preferredHeight), screenBounds.getHeight());
        double targetX = currentX;
        double targetY = currentY;
        if (targetWidth > safeWidth && Double.isFinite(currentX) && currentX + targetWidth > screenBounds.getMaxX()) {
            targetX = Math.max(screenBounds.getMinX(), screenBounds.getMaxX() - targetWidth);
        }
        if (targetHeight > safeHeight && Double.isFinite(currentY) && currentY + targetHeight > screenBounds.getMaxY()) {
            targetY = Math.max(screenBounds.getMinY(), screenBounds.getMaxY() - targetHeight);
        }
        return new WindowBounds(targetX, targetY, targetWidth, targetHeight);
    }

    private static Rectangle2D currentScreenBounds(Stage targetStage) {
        double width = Double.isFinite(targetStage.getWidth()) && targetStage.getWidth() > 0 ? targetStage.getWidth() : 1;
        double height = Double.isFinite(targetStage.getHeight()) && targetStage.getHeight() > 0 ? targetStage.getHeight() : 1;
        double x = Double.isFinite(targetStage.getX()) ? targetStage.getX() : 0;
        double y = Double.isFinite(targetStage.getY()) ? targetStage.getY() : 0;
        var screens = Screen.getScreensForRectangle(x, y, width, height);
        Screen screen = screens.isEmpty() ? Screen.getPrimary() : screens.getFirst();
        return screen.getVisualBounds();
    }

    record WindowBounds(double x, double y, double width, double height) { }
}

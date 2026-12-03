package mx.com.bienestarpos.util;

import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class NavigationManagerTest {
    private static final AtomicBoolean TOOLKIT_READY = new AtomicBoolean(false);

    @Test
    void expandsSmallerWindowWithoutOverflowingScreen() {
        Rectangle2D screen = new Rectangle2D(0, 0, 1366, 728);
        var bounds = NavigationManager.computeExpandedBounds(400, 100, 720, 640, 1100, 720, screen);

        assertEquals(1100, bounds.width());
        assertEquals(720, bounds.height());
        assertEquals(266, bounds.x());
        assertEquals(8, bounds.y());
    }

    @Test
    void doesNotShrinkWindowWhenNavigatingToSmallerPreferredView() {
        Rectangle2D screen = new Rectangle2D(0, 0, 1920, 1040);
        var bounds = NavigationManager.computeExpandedBounds(120, 80, 1280, 800, 720, 640, screen);

        assertEquals(1280, bounds.width());
        assertEquals(800, bounds.height());
        assertEquals(120, bounds.x());
        assertEquals(80, bounds.y());
    }

    @Test
    void clampsExpansionToMonitorVisualBounds() {
        Rectangle2D screen = new Rectangle2D(0, 0, 1024, 680);
        var bounds = NavigationManager.computeExpandedBounds(50, 40, 720, 640, 1100, 720, screen);

        assertEquals(1024, bounds.width());
        assertEquals(680, bounds.height());
        assertEquals(0, bounds.x());
        assertEquals(0, bounds.y());
    }

    @Test
    void preservesMaximizedAndFullScreenAcrossRootTransitionsOnDesktop() throws Exception {
        Assumptions.assumeTrue(tryStartToolkit(), "Entorno sin display JavaFX accesible.");

        runOnFx(() -> {
            Stage stage = new Stage();
            try {
                NavigationManager.applyRoot(stage, new StackPane(new Label("Login")), "BienestarPOS | Acceso", 720, 640);
                Scene initialScene = stage.getScene();
                assertNotNull(initialScene);

                stage.setMaximized(true);
                awaitNextPulse();
                double maximizedWidth = stage.getWidth();
                double maximizedHeight = stage.getHeight();
                assertTrue(stage.isMaximized(), "El Stage debe iniciar maximizado para la prueba.");

                NavigationManager.applyRoot(stage, new StackPane(new Label("Home")), "BienestarPOS | Panel principal", 1100, 720);
                awaitNextPulse();
                assertSame(initialScene, stage.getScene(), "Debe reutilizarse la Scene existente para no restaurar la ventana.");
                assertTrue(stage.isMaximized(), "Debe conservar estado maximizado al iniciar sesión.");
                assertEquals(maximizedWidth, stage.getWidth(), 2.0, "No debe reducirse el ancho maximizado al iniciar sesión.");
                assertEquals(maximizedHeight, stage.getHeight(), 2.0, "No debe reducirse el alto maximizado al iniciar sesión.");

                NavigationManager.applyRoot(stage, new StackPane(new Label("LoginAfterCutZ")), "BienestarPOS | Acceso", 720, 640);
                awaitNextPulse();
                assertSame(initialScene, stage.getScene(), "Debe reutilizarse la Scene existente al volver al login.");
                assertTrue(stage.isMaximized(), "Debe conservar estado maximizado tras Corte Z / cierre de sesión.");
                assertEquals(maximizedWidth, stage.getWidth(), 2.0, "No debe reducirse el ancho maximizado tras Corte Z.");
                assertEquals(maximizedHeight, stage.getHeight(), 2.0, "No debe reducirse el alto maximizado tras Corte Z.");

                stage.setFullScreen(true);
                awaitNextPulse();
                assertTrue(stage.isFullScreen(), "El Stage debe entrar en pantalla completa para la prueba.");
                NavigationManager.applyRoot(stage, new StackPane(new Label("HomeFullScreen")), "BienestarPOS | Panel principal", 1100, 720);
                awaitNextPulse();
                assertTrue(stage.isFullScreen(), "Debe conservar modo pantalla completa al cambiar de vista.");
            } finally {
                stage.setFullScreen(false);
                stage.close();
            }
        });
    }

    private static boolean tryStartToolkit() {
        if (TOOLKIT_READY.get()) return true;
        try {
            CompletableFuture<Void> started = new CompletableFuture<>();
            Platform.startup(() -> {
                Platform.setImplicitExit(false);
                started.complete(null);
            });
            started.get(5, TimeUnit.SECONDS);
            TOOLKIT_READY.set(true);
            return true;
        } catch (IllegalStateException alreadyInitialized) {
            Platform.setImplicitExit(false);
            TOOLKIT_READY.set(true);
            return true;
        } catch (Throwable unavailable) {
            return false;
        }
    }

    private static void runOnFx(Runnable action) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                action.run();
                done.complete(null);
            } catch (Throwable failure) {
                done.completeExceptionally(failure);
            }
        });
        done.get(10, TimeUnit.SECONDS);
    }

    private static void awaitNextPulse() {
        Object loopKey = new Object();
        Platform.runLater(() -> Platform.runLater(() -> Platform.exitNestedEventLoop(loopKey, null)));
        Platform.enterNestedEventLoop(loopKey);
    }
}

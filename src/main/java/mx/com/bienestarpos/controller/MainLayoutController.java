package mx.com.bienestarpos.controller;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;
import mx.com.bienestarpos.service.DashboardService;
import mx.com.bienestarpos.util.NavigationManager;

import java.io.IOException;
import java.util.Map;

public class MainLayoutController {
    @FXML private StackPane contentArea;
    @FXML private Label pageTitle;
    @FXML private Label pageSubtitle;
    @FXML private Label sessionDisplayName;
    @FXML private Label sessionRole;
    @FXML private Button dashboardButton;
    @FXML private Button posButton;
    @FXML private Button productsButton;
    @FXML private Button categoriesButton;
    @FXML private Button inventoryButton;
    @FXML private Button salesButton;
    @FXML private Button returnsButton;
    @FXML private Button reportsButton;
    @FXML private Button analyticsButton;
    @FXML private Button usersButton;
    @FXML private Button settingsButton;

    private final DashboardService dashboardService = new DashboardService();
    private Map<String, Button> navigationButtons;

    @FXML
    private void initialize() {
        navigationButtons = Map.ofEntries(
                Map.entry("dashboard", dashboardButton), Map.entry("pos", posButton),
                Map.entry("products", productsButton), Map.entry("categories", categoriesButton),
                Map.entry("inventory", inventoryButton), Map.entry("sales", salesButton),
                Map.entry("returns", returnsButton), Map.entry("reports", reportsButton),
                Map.entry("analytics", analyticsButton), Map.entry("users", usersButton),
                Map.entry("settings", settingsButton));
        mx.com.bienestarpos.util.CurrentSession.user().ifPresent(user -> {
            sessionDisplayName.setText(user.displayName());
            sessionRole.setText(user.role());
        });
        showDashboard();
    }

    @FXML private void showDashboard() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/dashboard.fxml"));
            Node dashboard = loader.load();
            DashboardController controller = loader.getController();
            controller.setSnapshot(dashboardService.loadSnapshot());
            pageTitle.setText("Dashboard");
            pageSubtitle.setText("Resumen operativo de tu tienda");
            contentArea.getChildren().setAll(dashboard);
            select("dashboard");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(contentArea.getScene().getWindow(), "No se pudo cargar el dashboard.", exception);
        }
    }

    @FXML private void showProducts() {
        try {
            Node products = FXMLLoader.load(getClass().getResource("/fxml/products.fxml"));
            pageTitle.setText("Productos");
            pageSubtitle.setText("Catálogo, categorías y subcategorías");
            contentArea.getChildren().setAll(products);
            select("products");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(contentArea.getScene().getWindow(), "No se pudo cargar el catálogo de productos.", exception);
        }
    }

    @FXML private void showInventory() {
        try {
            Node inventory = FXMLLoader.load(getClass().getResource("/fxml/inventory.fxml"));
            pageTitle.setText("Inventario");
            pageSubtitle.setText("Existencias, alertas y movimientos auditables");
            contentArea.getChildren().setAll(inventory);
            select("inventory");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(contentArea.getScene().getWindow(), "No se pudo cargar el inventario.", exception);
        }
    }

    @FXML private void showPos() {
        try {
            Node pos = FXMLLoader.load(getClass().getResource("/fxml/pos.fxml"));
            pageTitle.setText("Punto de venta");
            pageSubtitle.setText("Caja rápida · efectivo");
            contentArea.getChildren().setAll(pos);
            select("pos");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(contentArea.getScene().getWindow(), "No se pudo abrir la caja.", exception);
        }
    }

    @FXML private void showCategories() { showPending("Categorías", "La administración de categorías se habilitará en su etapa.", "categories"); }
    @FXML private void showSales() { showSalesHistory("Historial de ventas", "Consulta, filtra y reimprime tickets", "sales"); }
    @FXML private void showReturns() { showSalesHistory("Historial y devoluciones", "Consulta ventas y registra devoluciones auditables", "returns"); }

    private void showSalesHistory(String title, String subtitle, String key) {
        try {
            Node view = FXMLLoader.load(getClass().getResource("/fxml/sales.fxml"));
            pageTitle.setText(title);
            pageSubtitle.setText(subtitle);
            contentArea.getChildren().setAll(view);
            select(key);
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(contentArea.getScene().getWindow(), "No se pudo abrir el historial de ventas.", exception);
        }
    }
    @FXML private void showReports() { showReportsView(); }

    private void showReportsView() {
        try {
            Node view = FXMLLoader.load(getClass().getResource("/fxml/reports.fxml"));
            pageTitle.setText("Reportes"); pageSubtitle.setText("Análisis documentado de inventario, ventas y devoluciones");
            contentArea.getChildren().setAll(view); select("reports");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(contentArea.getScene().getWindow(), "No se pudo abrir el módulo de reportes.", exception);
        }
    }
    @FXML private void showAnalytics() { showAnalyticsView(); }

    private void showAnalyticsView() {
        try {
            Node view = FXMLLoader.load(getClass().getResource("/fxml/analytics.fxml"));
            pageTitle.setText("Análisis inteligente");
            pageSubtitle.setText("Tendencias reales y sugerencias de reabastecimiento");
            contentArea.getChildren().setAll(view);
            select("analytics");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(contentArea.getScene().getWindow(), "No se pudo abrir el análisis inteligente.", exception);
        }
    }
    @FXML private void showUsers() { showPending("Usuarios", "La administración de usuarios se habilitará en su etapa.", "users"); }
    @FXML private void showSettings() { showPending("Configuración", "La configuración avanzada se habilitará en su etapa.", "settings"); }

    private void showPending(String title, String message, String key) {
        Label heading = new Label("Módulo pendiente");
        heading.getStyleClass().add("empty-state-title");
        Label description = new Label(message);
        description.getStyleClass().add("empty-state-description");
        javafx.scene.layout.VBox state = new javafx.scene.layout.VBox(10, heading, description);
        state.getStyleClass().add("module-empty-state");
        state.setMaxWidth(620);
        pageTitle.setText(title);
        pageSubtitle.setText("Sección del sistema");
        contentArea.getChildren().setAll(state);
        select(key);
    }

    private void select(String selectedKey) {
        navigationButtons.forEach((key, button) -> button.getStyleClass().remove("nav-selected"));
        navigationButtons.get(selectedKey).getStyleClass().add("nav-selected");
    }

    @FXML private void logout() { mx.com.bienestarpos.util.CurrentSession.clear(); NavigationManager.showLogin(); }
}

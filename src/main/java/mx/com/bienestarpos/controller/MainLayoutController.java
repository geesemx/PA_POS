package mx.com.bienestarpos.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.service.AccessControlService;
import mx.com.bienestarpos.service.CashService;
import mx.com.bienestarpos.service.DashboardService;
import mx.com.bienestarpos.util.NavigationManager;

import java.io.IOException;
import java.net.URL;
import java.util.Map;

public class MainLayoutController {
    @FXML
    private VBox mainContentBox;
    @FXML
    private VBox topBarBox;
    @FXML
    private Button backToPosButton;
    @FXML
    private StackPane contentArea;
    @FXML
    private Label pageTitle;
    @FXML
    private Label pageSubtitle;
    @FXML
    private Label sessionDisplayName;
    @FXML
    private Label sessionRole;
    @FXML
    private Button dashboardButton;
    @FXML
    private Button posButton;
    @FXML
    private Button cashButton;
    @FXML
    private Button productsButton;
    @FXML
    private Button categoriesButton;
    @FXML
    private Button inventoryButton;
    @FXML
    private Button salesButton;
    @FXML
    private Button returnsButton;
    @FXML
    private Button reportsButton;
    @FXML
    private Button analyticsButton;
    @FXML
    private Button usersButton;
    @FXML
    private Button settingsButton;

    private final DashboardService dashboardService = new DashboardService();
    private final CashService cashService = new CashService();
    private Map<String, Button> navigationButtons;

    @FXML
    private void initialize() {
        navigationButtons = Map.ofEntries(
                Map.entry("dashboard", dashboardButton), Map.entry("pos", posButton), Map.entry("cash", cashButton),
                Map.entry("products", productsButton), Map.entry("categories", categoriesButton),
                Map.entry("inventory", inventoryButton), Map.entry("sales", salesButton),
                Map.entry("returns", returnsButton), Map.entry("reports", reportsButton),
                Map.entry("analytics", analyticsButton), Map.entry("users", usersButton),
                Map.entry("settings", settingsButton));
        mx.com.bienestarpos.util.CurrentSession.user().ifPresent(user -> {
            sessionDisplayName.setText(user.displayName());
            sessionRole.setText(user.role());
            configureNavigation(user.role());
        });
        Platform.runLater(this::showInitialModule);
    }

    private void showInitialModule() {
        if (AccessControlService.allows(Permission.DASHBOARD)) {
            showDashboard();
            return;
        }
        try {
            if (cashService.currentForCurrentUser().isEmpty()) {
                showCashOpening(false);
                return;
            }
            showPos();
        } catch (RuntimeException failure) {
            Alert alert = new Alert(Alert.AlertType.ERROR,
                    failure.getMessage() == null ? "No se pudo validar el turno de caja." : failure.getMessage(),
                    ButtonType.OK);
            alert.initOwner(ownerWindow());
            alert.setTitle("Caja no disponible");
            alert.setHeaderText("No se puede iniciar el turno");
            alert.showAndWait();
            logout();
        }
    }


    private void showCashOpening(boolean optionalForAdmin) {
        showCashOpening(this::showPos, optionalForAdmin ? "← Volver al Dashboard" : null,
                optionalForAdmin ? this::showDashboard : null);
    }

    private void showCashOpening(Runnable onOpened, String cancelLabel, Runnable onCancel) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/cash-opening.fxml"));
            Node view = loader.load();
            CashOpeningController controller = loader.getController();
            controller.setOnOpened(onOpened);
            if (onCancel != null) {
                controller.setOnCancel(cancelLabel, onCancel);
            }
            setFullScreenPosShell(true);
            pageTitle.setText("Apertura de caja");
            pageSubtitle.setText("Registra el fondo inicial para iniciar turno");
            contentArea.getChildren().setAll(view);
            select("cash");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar /fxml/cash-opening.fxml.", exception);
        }
    }

    private void setFullScreenPosShell(boolean fullScreen) {
        if (topBarBox != null) {
            topBarBox.setVisible(!fullScreen);
            topBarBox.setManaged(!fullScreen);
        }
        if (backToPosButton != null) {
            boolean showBack = !fullScreen && AccessControlService.allows(Permission.POS);
            backToPosButton.setVisible(showBack);
            backToPosButton.setManaged(showBack);
        }
        if (contentArea != null) {
            contentArea.setPadding(fullScreen ? Insets.EMPTY : new Insets(18, 24, 24, 24));
        }
    }

    private void configureNavigation(String role) {
        boolean administrator = "ADMIN".equals(role);
        boolean canReturn = AccessControlService.allows(Permission.RETURNS);
        setNavigationVisible(dashboardButton, administrator);
        setNavigationVisible(categoriesButton, administrator);
        setNavigationVisible(inventoryButton, administrator);
        setNavigationVisible(returnsButton, canReturn);
        setNavigationVisible(reportsButton, administrator);
        setNavigationVisible(analyticsButton, administrator);
        setNavigationVisible(usersButton, administrator);
        setNavigationVisible(settingsButton, administrator);
    }

    private void setNavigationVisible(Button button, boolean visible) {
        button.setVisible(visible);
        button.setManaged(visible);
    }

    @FXML
    private void showDashboard() {
        if (!authorized(Permission.DASHBOARD))
            return;
        try {
            setFullScreenPosShell(false);
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/dashboard.fxml"));
            Node dashboard = loader.load();
            DashboardController controller = loader.getController();
            controller.setSnapshot(dashboardService.loadSnapshot());
            controller.setOnRefresh(() -> controller.setSnapshot(dashboardService.loadSnapshot()));
            controller.setNavigator(target -> {
                switch (target) {
                    case "pos" -> showPos();
                    case "cash" -> showCash();
                    case "sales" -> showSales();
                    case "products" -> showProducts();
                    case "inventory" -> showInventory();
                    case "reports" -> showReports();
                    case "analytics" -> showAnalytics();
                    default -> showDashboard();
                }
            });
            pageTitle.setText("Dashboard");
            pageSubtitle.setText("Resumen operativo de tu tienda");
            contentArea.getChildren().setAll(dashboard);
            select("dashboard");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar /fxml/dashboard.fxml.", exception);
        }
    }

    @FXML
    private void showProducts() {
        if (!authorized(Permission.PRODUCT_READ))
            return;
        try {
            setFullScreenPosShell(false);
            Node products = FXMLLoader.load(getClass().getResource("/fxml/products.fxml"));
            pageTitle.setText("Productos");
            pageSubtitle.setText("Catálogo, categorías y subcategorías");
            contentArea.getChildren().setAll(products);
            select("products");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar /fxml/products.fxml.", exception);
        }
    }

    @FXML
    private void showInventory() {
        if (!authorized(Permission.INVENTORY_READ))
            return;
        try {
            setFullScreenPosShell(false);
            Node inventory = FXMLLoader.load(getClass().getResource("/fxml/inventory.fxml"));
            pageTitle.setText("Inventario");
            pageSubtitle.setText("Existencias, alertas y movimientos auditables");
            contentArea.getChildren().setAll(inventory);
            select("inventory");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar /fxml/inventory.fxml.", exception);
        }
    }

    @FXML
    private void showPos() {
        if (!authorized(Permission.POS))
            return;
        try {
            if (cashService.currentForCurrentUser().isEmpty()) {
                showCashOpening(AccessControlService.allows(Permission.DASHBOARD));
                return;
            }
        } catch (RuntimeException failure) {
            Alert alert = new Alert(Alert.AlertType.WARNING,
                    failure.getMessage() == null ? "No se pudo abrir el Punto de venta." : failure.getMessage(),
                    ButtonType.OK);
            alert.initOwner(ownerWindow());
            alert.setTitle("Caja no disponible");
            alert.setHeaderText("No se puede iniciar el Punto de venta");
            alert.showAndWait();
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/pos.fxml"));
            Node pos = loader.load();
            PosController controller = loader.getController();
            controller.setNavigator(target -> {
                switch (target) {
                    case "cash" -> showCash();
                    case "products" -> showProducts();
                    case "sales" -> showSales();
                    case "dashboard" -> showDashboard();
                    case "inventory" -> showInventory();
                    case "categories" -> showCategories();
                    case "returns" -> showReturns();
                    case "reports" -> showReports();
                    case "analytics" -> showAnalytics();
                    case "users" -> showUsers();
                    case "settings" -> showSettings();
                    default -> showPos();
                }
            });
            setFullScreenPosShell(true);
            pageTitle.setText("Punto de venta");
            pageSubtitle.setText("Caja rápida · efectivo, tarjeta y mixto");
            contentArea.getChildren().setAll(pos);
            select("pos");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar /fxml/pos.fxml.", exception);
        }
    }

    @FXML
    private void showCash() {
        if (!authorized(Permission.CASH_X_READ))
            return;
        try {
            setFullScreenPosShell(false);
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/cash.fxml"));
            Node view = loader.load();
            CashController controller = loader.getController();
            controller.setOnOpenCash(() -> showCashOpening(
                    this::showCash, "← Volver a Control de caja", this::showCash));
            pageTitle.setText("Control de caja");
            pageSubtitle.setText("Turno, efectivo y movimientos auditables");
            contentArea.getChildren().setAll(view);
            select("cash");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar /fxml/cash.fxml.", exception);
        }
    }

    @FXML
    private void showCategories() {
        if (authorized(Permission.CATEGORY_WRITE))
            showView("/fxml/categories.fxml", "Categorías", "Administra categorías y subcategorías del catálogo",
                    "categories");
    }

    @FXML
    private void showSales() {
        if (authorized(Permission.SALES_READ))
            showSalesHistory("Historial de ventas", "Consulta, filtra y reimprime tickets", "sales");
    }

    @FXML
    private void showReturns() {
        if (authorized(Permission.RETURNS))
            showView("/fxml/returns.fxml", "Devoluciones", "Consulta ventas elegibles y administra devoluciones",
                    "returns");
    }

    private void showView(String resource, String title, String subtitle, String key) {
        URL location = getClass().getResource(resource);
        if (location == null) {
            GlobalExceptionHandler.show(ownerWindow(), "No se encontró la vista " + resource,
                    new IllegalStateException("No existe el recurso classpath " + resource));
            return;
        }
        try {
            setFullScreenPosShell(false);
            Node view = new FXMLLoader(location).load();
            pageTitle.setText(title);
            pageSubtitle.setText(subtitle);
            contentArea.getChildren().setAll(view);
            select(key);
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar " + resource, exception);
        }
    }

    private void showSalesHistory(String title, String subtitle, String key) {
        showView("/fxml/sales.fxml", title, subtitle, key);
    }

    @FXML
    private void showReports() {
        if (authorized(Permission.REPORTS))
            showReportsView();
    }

    private void showReportsView() {
        try {
            setFullScreenPosShell(false);
            Node view = FXMLLoader.load(getClass().getResource("/fxml/reports.fxml"));
            pageTitle.setText("Reportes");
            pageSubtitle.setText("Análisis documentado de inventario, ventas y devoluciones");
            contentArea.getChildren().setAll(view);
            select("reports");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar /fxml/reports.fxml.", exception);
        }
    }

    @FXML
    private void showAnalytics() {
        if (authorized(Permission.ANALYTICS))
            showAnalyticsView();
    }

    private void showAnalyticsView() {
        try {
            setFullScreenPosShell(false);
            Node view = FXMLLoader.load(getClass().getResource("/fxml/analytics.fxml"));
            pageTitle.setText("Análisis inteligente");
            pageSubtitle.setText("Tendencias reales y sugerencias de reabastecimiento");
            contentArea.getChildren().setAll(view);
            select("analytics");
        } catch (IOException | RuntimeException exception) {
            GlobalExceptionHandler.show(ownerWindow(), "No se pudo cargar /fxml/analytics.fxml.", exception);
        }
    }

    @FXML
    private void showUsers() {
        if (authorized(Permission.USERS_MANAGE))
            showView("/fxml/users.fxml", "Usuarios", "Crea cuentas, administra roles y revisa auditoría", "users");
    }

    @FXML
    private void showSettings() {
        if (authorized(Permission.SETTINGS))
            showView("/fxml/settings.fxml", "Configuración", "Preferencias, seguridad y respaldos de SQLite",
                    "settings");
    }

    private boolean authorized(Permission permission) {
        if (AccessControlService.allows(permission))
            return true;
        GlobalExceptionHandler.show(ownerWindow(), "No tienes permiso para acceder a esta sección.",
                new SecurityException("Permiso requerido: " + permission));
        return false;
    }

    private void select(String selectedKey) {
        navigationButtons.forEach((key, button) -> button.getStyleClass().remove("nav-pill-selected"));
        Button active = navigationButtons.get(selectedKey);
        if (active != null)
            active.getStyleClass().add("nav-pill-selected");
    }

    private javafx.stage.Window ownerWindow() {
        return contentArea == null || contentArea.getScene() == null ? null : contentArea.getScene().getWindow();
    }

    @FXML
    private void logout() {
        mx.com.bienestarpos.util.CurrentSession.clear();
        NavigationManager.showLogin();
    }
}

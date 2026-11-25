package mx.com.bienestarpos.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

public class MainLayoutController {
    @FXML private StackPane contentArea;
    @FXML private Label pageTitle;

    @FXML private void showDashboard() {
        pageTitle.setText("Resumen general");
        contentArea.getChildren().setAll(new Label("Bienvenido a BienestarPOS.\nLa configuración inicial está lista para continuar por etapas."));
        contentArea.getStyleClass().add("content-placeholder");
    }

    @FXML private void showCatalogPlaceholder() { showPending("Catálogo"); }
    @FXML private void showInventoryPlaceholder() { showPending("Inventario"); }
    @FXML private void showSalesPlaceholder() { showPending("Ventas"); }

    private void showPending(String section) {
        pageTitle.setText(section);
        contentArea.getChildren().setAll(new Label(section + " se habilitará en su etapa correspondiente."));
        contentArea.getStyleClass().add("content-placeholder");
    }

    @FXML private void logout() throws java.io.IOException {
        mx.com.bienestarpos.util.NavigationManager.showLogin();
    }
}

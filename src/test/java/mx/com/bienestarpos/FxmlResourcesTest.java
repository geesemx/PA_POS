package mx.com.bienestarpos;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import javax.xml.parsers.DocumentBuilderFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class FxmlResourcesTest {
    @Test void loginAndMainLayoutFxmlAreWellFormedAndResourcesExist() throws Exception {
        assertFxmlWellFormed("/fxml/login.fxml");
        assertFxmlWellFormed("/fxml/main-layout.fxml");
        assertFxmlWellFormed("/fxml/dashboard.fxml");
        assertFxmlWellFormed("/fxml/products.fxml");
        assertFxmlWellFormed("/fxml/inventory.fxml");
        assertFxmlWellFormed("/fxml/first-admin.fxml");
        assertFxmlWellFormed("/fxml/pos.fxml");
        assertFxmlWellFormed("/fxml/sales.fxml");
        assertFxmlWellFormed("/fxml/reports.fxml");
        assertFxmlWellFormed("/fxml/analytics.fxml");
        assertControllerBindings("/fxml/login.fxml", "mx/com/bienestarpos/controller/LoginController.java");
        assertControllerBindings("/fxml/main-layout.fxml", "mx/com/bienestarpos/controller/MainLayoutController.java");
        assertControllerBindings("/fxml/dashboard.fxml", "mx/com/bienestarpos/controller/DashboardController.java");
        assertControllerBindings("/fxml/products.fxml", "mx/com/bienestarpos/controller/ProductCatalogController.java");
        assertControllerBindings("/fxml/inventory.fxml", "mx/com/bienestarpos/controller/InventoryController.java");
        assertControllerBindings("/fxml/first-admin.fxml", "mx/com/bienestarpos/controller/FirstAdminController.java");
        assertControllerBindings("/fxml/pos.fxml", "mx/com/bienestarpos/controller/PosController.java");
        assertControllerBindings("/fxml/sales.fxml", "mx/com/bienestarpos/controller/SalesHistoryController.java");
        assertControllerBindings("/fxml/reports.fxml", "mx/com/bienestarpos/controller/ReportsController.java");
        assertControllerBindings("/fxml/analytics.fxml", "mx/com/bienestarpos/controller/AnalyticsController.java");
        assertNotNull(getClass().getResource("/css/app.css"));
        assertNotNull(getClass().getResource("/images/product-placeholder.png"));
    }

    private void assertFxmlWellFormed(String resource) throws Exception {
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, "Falta el recurso " + resource);
            Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(input);
            assertNotNull(document.getDocumentElement());
            assertNotNull(document.getDocumentElement().getAttribute("fx:controller"));
        }
    }

    private void assertControllerBindings(String fxmlResource, String controllerResource) throws Exception {
        String fxml;
        try (InputStream input = getClass().getResourceAsStream(fxmlResource)) {
            assertNotNull(input);
            fxml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        Path sourcePath = Path.of("src/main/java").resolve(controllerResource);
        assertTrue(Files.exists(sourcePath), "No existe el controlador: " + sourcePath);
        String controller = Files.readString(sourcePath, StandardCharsets.UTF_8);
        var ids = Pattern.compile("fx:id=\"([^\"]+)\"").matcher(fxml);
        while (ids.find()) assertTrue(controller.contains(ids.group(1)), "fx:id sin campo/controlador: " + ids.group(1));
        var handlers = Pattern.compile("onAction=\"#([^\"]+)\"").matcher(fxml);
        while (handlers.find()) assertTrue(controller.contains(handlers.group(1)), "onAction sin método: " + handlers.group(1));
    }
}

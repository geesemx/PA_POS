package mx.com.bienestarpos;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.w3c.dom.Document;
import javax.xml.parsers.DocumentBuilderFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.List;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.beans.Introspector;
import mx.com.bienestarpos.model.DashboardSnapshot;
import mx.com.bienestarpos.model.ProductAnalysis;

import static org.junit.jupiter.api.Assertions.*;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@Tag("unit")
class FxmlResourcesTest {
    @Test void posCurrencyLiteralsAreEscapedFromFxmlVariableResolution() throws Exception {
        String fxml;
        try (InputStream input = getClass().getResourceAsStream("/fxml/pos.fxml")) {
            assertNotNull(input);
            fxml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(fxml.contains("text=\"\\$0.00\""), "Los textos monetarios deben escapar el prefijo $ de FXML");
        assertTrue(fxml.contains("text=\"−\\$0.00\""), "El texto del descuento debe escapar $ de FXML");
    }

    @Test void cashCurrencyLiteralsAreEscapedFromFxmlVariableResolution() throws Exception {
        String fxml;
        try (InputStream input = getClass().getResourceAsStream("/fxml/cash.fxml")) {
            assertNotNull(input);
            fxml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertEquals(7, Pattern.compile("text=\\\"\\\\\\$0\\.00\\\"").matcher(fxml).results().count(),
                "Los siete importes iniciales de caja deben escapar el prefijo $ de FXML");
        assertFalse(Pattern.compile("text=\\\"\\$0\\.00\\\"").matcher(fxml).find(),
                "Ningún literal monetario de caja debe activar resolución de variables FXML");
    }

    @Test void cssFontWeightsUseSupportedHundredStepValues() throws Exception {
        String css;
        try (InputStream input = getClass().getResourceAsStream("/css/app.css")) {
            assertNotNull(input);
            css = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        var weights = Pattern.compile("-fx-font-weight:\\s*(\\d+)").matcher(css);
        while (weights.find()) assertTrue(Integer.parseInt(weights.group(1)) % 100 == 0,
                "Peso de fuente JavaFX inválido: " + weights.group(1));
    }

    @Test void allFxmlGrowthPrioritiesUseJavaFxEnumValues() throws Exception {
        Set<String> validPriorities = Set.of("ALWAYS", "SOMETIMES", "NEVER");
        for (String resource : List.of("/fxml/pos.fxml", "/fxml/dashboard.fxml", "/fxml/main-layout.fxml",
                "/fxml/products.fxml", "/fxml/inventory.fxml", "/fxml/sales.fxml", "/fxml/returns.fxml",
                "/fxml/categories.fxml", "/fxml/users.fxml", "/fxml/settings.fxml", "/fxml/reports.fxml", "/fxml/analytics.fxml", "/fxml/cash.fxml", "/fxml/cash-opening.fxml")) {
            String xml;
            try (InputStream input = getClass().getResourceAsStream(resource)) {
                assertNotNull(input, "Falta " + resource);
                xml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            var growth = Pattern.compile("(?:HBox\\.hgrow|VBox\\.vgrow)=\"([^\"]+)\"").matcher(xml);
            while (growth.find()) assertTrue(validPriorities.contains(growth.group(1)),
                    resource + " contiene prioridad de crecimiento inválida: " + growth.group(1));
        }
    }

    @Test void analyticsEmptyCatalogMessageIsATablePlaceholderNode() throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        var document = factory.newDocumentBuilder().parse(getClass().getResourceAsStream("/fxml/analytics.fxml"));
        var tables = document.getElementsByTagName("TableView");
        org.w3c.dom.Element products = null;
        for (int i = 0; i < tables.getLength(); i++) {
            var table = (org.w3c.dom.Element) tables.item(i);
            if ("productsTable".equals(table.getAttribute("fx:id"))) products = table;
        }
        assertNotNull(products, "Debe existir la tabla de productos de análisis");
        assertFalse(products.hasAttribute("placeholder"), "TableView.placeholder recibe un Node, no texto literal");
        var placeholders = products.getElementsByTagName("placeholder");
        assertEquals(1, placeholders.getLength());
        var placeholder = (org.w3c.dom.Element) placeholders.item(0);
        var child = placeholder.getFirstChild();
        while (child != null && child.getNodeType() != org.w3c.dom.Node.ELEMENT_NODE) child = child.getNextSibling();
        assertNotNull(child);
        assertEquals("Label", child.getNodeName());
        assertEquals("No hay productos activos en el catálogo.",
                ((org.w3c.dom.Element) child).getAttribute("text"));
    }

    @Test void tableRecordsExposeJavaBeanPropertiesForPropertyValueFactory() throws Exception {
        assertBeanProperties(ProductAnalysis.class, "code", "name", "stock", "minimumStock", "quantitySold", "coverageDays", "suggestedPurchase", "recommendation");
        assertBeanProperties(DashboardSnapshot.TopProduct.class, "name", "quantity");
        assertBeanProperties(DashboardSnapshot.RecentSale.class, "ticket", "time", "total");
        assertBeanProperties(DashboardSnapshot.InventoryAlert.class, "product", "detail");
    }

    private void assertBeanProperties(Class<?> type, String... expected) throws Exception {
        var properties = java.util.Arrays.stream(Introspector.getBeanInfo(type).getPropertyDescriptors())
                .map(java.beans.PropertyDescriptor::getName).collect(java.util.stream.Collectors.toSet());
        for (String property : expected) assertTrue(properties.contains(property), type.getSimpleName() + " no expone " + property + " para JavaFX");
    }

    @Test void loginAndMainLayoutFxmlAreWellFormedAndResourcesExist() throws Exception {
        assertFxmlWellFormed("/fxml/login.fxml");
        assertFxmlWellFormed("/fxml/main-layout.fxml");
        assertFxmlWellFormed("/fxml/dashboard.fxml");
        assertFxmlWellFormed("/fxml/products.fxml");
        assertFxmlWellFormed("/fxml/inventory.fxml");
        assertFxmlWellFormed("/fxml/first-admin.fxml");
        assertFxmlWellFormed("/fxml/pos.fxml");
        assertFxmlWellFormed("/fxml/sales.fxml");
        assertFxmlWellFormed("/fxml/categories.fxml");
        assertFxmlWellFormed("/fxml/users.fxml");
        assertFxmlWellFormed("/fxml/settings.fxml");
        assertFxmlWellFormed("/fxml/returns.fxml");
        assertFxmlWellFormed("/fxml/reports.fxml");
        assertFxmlWellFormed("/fxml/analytics.fxml");
        assertFxmlWellFormed("/fxml/cash.fxml");
        assertFxmlWellFormed("/fxml/cash-opening.fxml");
        assertControllerBindings("/fxml/login.fxml", "mx/com/bienestarpos/controller/LoginController.java");
        assertControllerBindings("/fxml/main-layout.fxml", "mx/com/bienestarpos/controller/MainLayoutController.java");
        assertControllerBindings("/fxml/dashboard.fxml", "mx/com/bienestarpos/controller/DashboardController.java");
        assertControllerBindings("/fxml/products.fxml", "mx/com/bienestarpos/controller/ProductCatalogController.java");
        assertControllerBindings("/fxml/inventory.fxml", "mx/com/bienestarpos/controller/InventoryController.java");
        assertControllerBindings("/fxml/first-admin.fxml", "mx/com/bienestarpos/controller/FirstAdminController.java");
        assertControllerBindings("/fxml/pos.fxml", "mx/com/bienestarpos/controller/PosController.java");
        assertControllerBindings("/fxml/sales.fxml", "mx/com/bienestarpos/controller/SalesHistoryController.java");
        assertControllerBindings("/fxml/categories.fxml", "mx/com/bienestarpos/controller/CategoriesController.java");
        assertControllerBindings("/fxml/users.fxml", "mx/com/bienestarpos/controller/UsersController.java");
        assertControllerBindings("/fxml/settings.fxml", "mx/com/bienestarpos/controller/SettingsController.java");
        assertControllerBindings("/fxml/returns.fxml", "mx/com/bienestarpos/controller/ReturnsController.java");
        assertControllerBindings("/fxml/reports.fxml", "mx/com/bienestarpos/controller/ReportsController.java");
        assertControllerBindings("/fxml/analytics.fxml", "mx/com/bienestarpos/controller/AnalyticsController.java");
        assertControllerBindings("/fxml/cash.fxml", "mx/com/bienestarpos/controller/CashController.java");
        assertControllerBindings("/fxml/cash-opening.fxml", "mx/com/bienestarpos/controller/CashOpeningController.java");
        assertNotNull(getClass().getResource("/css/app.css"));
        assertNotNull(getClass().getResource("/fxml/main-layout.fxml"), "main-layout.fxml debe estar disponible en el classpath Maven");
        assertNotNull(getClass().getResource("/images/product-placeholder.png"));
        assertEquals("main-layout.fxml", Path.of(getClass().getResource("/fxml/main-layout.fxml").toURI()).getFileName().toString());
    }

    @Test void salesAndReturnsNavigationUseDifferentViewsAndControllers() throws Exception {
        String source = Files.readString(Path.of("src/main/java/mx/com/bienestarpos/controller/MainLayoutController.java"));
        assertTrue(source.contains("showSalesHistory(\"Historial de ventas\""));
        assertTrue(source.contains("showView(\"/fxml/returns.fxml\", \"Devoluciones\""));
        assertTrue(source.contains("showView(\"/fxml/categories.fxml\", \"Categorías\""));
        assertNotEquals(controllerFor("/fxml/sales.fxml"), controllerFor("/fxml/returns.fxml"));
    }

    private String controllerFor(String resource) throws Exception {
        var factory = DocumentBuilderFactory.newInstance(); factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(getClass().getResourceAsStream(resource))
                .getDocumentElement().getAttributeNS("http://javafx.com/fxml/1", "controller");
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
        DocumentBuilderFactory namespaceAwareFactory = DocumentBuilderFactory.newInstance();
        namespaceAwareFactory.setNamespaceAware(true);
        var root = namespaceAwareFactory.newDocumentBuilder().parse(
                getClass().getResourceAsStream(fxmlResource)).getDocumentElement();
        String controllerClassName = root.getAttributeNS("http://javafx.com/fxml/1", "controller");
        assertFalse(controllerClassName.isBlank(), "Falta fx:controller en " + fxmlResource);
        Class<?> controllerClass = Class.forName(controllerClassName);
        var ids = Pattern.compile("fx:id=\"([^\"]+)\"").matcher(fxml);
        while (ids.find()) {
            String fieldName = ids.group(1);
            assertTrue(controller.contains(fieldName), "fx:id sin campo/controlador: " + fieldName);
            Field field = controllerClass.getDeclaredField(fieldName);
            assertNotNull(field, "No existe el campo asociado a fx:id " + fieldName);
        }
        var handlers = Pattern.compile("onAction=\"#([^\"]+)\"").matcher(fxml);
        while (handlers.find()) {
            String methodName = handlers.group(1);
            assertTrue(controller.contains(methodName), "onAction sin método: " + methodName);
            Method method = java.util.Arrays.stream(controllerClass.getDeclaredMethods())
                    .filter(candidate -> candidate.getName().equals(methodName)).findFirst()
                    .orElseThrow(() -> new AssertionError("No existe el método FXML #" + methodName));
            assertEquals(void.class, method.getReturnType(), "Handler FXML debe retornar void: #" + methodName);
            assertTrue(method.getParameterCount() == 0 ||
                            (method.getParameterCount() == 1 && javafx.event.Event.class.isAssignableFrom(method.getParameterTypes()[0])),
                    "Firma de handler FXML incompatible: #" + methodName);
            assertNotNull(method);
        }
    }
}

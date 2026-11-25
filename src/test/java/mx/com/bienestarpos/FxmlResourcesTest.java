package mx.com.bienestarpos;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import javax.xml.parsers.DocumentBuilderFactory;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class FxmlResourcesTest {
    @Test void loginAndMainLayoutFxmlAreWellFormedAndResourcesExist() throws Exception {
        assertFxmlWellFormed("/fxml/login.fxml");
        assertFxmlWellFormed("/fxml/main-layout.fxml");
        assertNotNull(getClass().getResource("/css/app.css"));
    }

    private void assertFxmlWellFormed(String resource) throws Exception {
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(input, "Falta el recurso " + resource);
            Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(input);
            assertNotNull(document.getDocumentElement());
            assertNotNull(document.getDocumentElement().getAttribute("fx:controller"));
        }
    }
}

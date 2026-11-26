package mx.com.bienestarpos.integration;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.Subcategory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class SqliteProductDaoIntegrationTest {
    @TempDir Path tempDir;
    private SqliteProductDao dao;
    private Category category;
    private Subcategory subcategory;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("dao.db").toString());
        DatabaseInitializer.initialize();
        dao = new SqliteProductDao();
        category = dao.saveCategory(new Category(null, "Abarrotes", "", true));
        subcategory = dao.saveSubcategory(new Subcategory(null, category.id(), category.name(), "Granos", "", true));
    }

    @AfterEach void tearDown() { System.clearProperty("bienestarpos.db.path"); }

    @Test void persistsAndMapsProductsCategoriesAndSubcategoriesAndEscapesSearchWildcards() {
        Product literalPercent = dao.saveProduct(product("DAO-1", "Arroz 100% integral", "750001"));
        dao.saveProduct(product("DAO-2", "Arroz integral", "750002"));

        assertEquals(category, dao.findCategories(true).getFirst());
        assertEquals(subcategory, dao.findSubcategories(category.id(), true).getFirst());
        Product loaded = dao.findProduct(literalPercent.id()).orElseThrow();
        assertEquals("Abarrotes", loaded.categoryName());
        assertEquals("Granos", loaded.subcategoryName());
        assertEquals(0, new BigDecimal("10.00").compareTo(loaded.purchasePrice()));
        assertEquals(0, new BigDecimal("15.00").compareTo(loaded.salePrice()));
        assertEquals(1, dao.findProducts("100%", category.id(), true, "name", true).size(),
                "El porcentaje de la búsqueda debe tratarse como texto literal.");
        assertEquals("DAO-1", dao.findProducts(null, null, true, "code", true).getFirst().internalCode());
    }

    private Product product(String code, String name, String barcode) {
        return new Product(null, code, barcode, name, "", category.id(), category.name(), subcategory.id(), subcategory.name(),
                new BigDecimal("10.00"), new BigDecimal("15.00"), BigDecimal.ZERO, BigDecimal.ONE,
                "Pieza", null, true, null, null);
    }
}

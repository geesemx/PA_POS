package mx.com.bienestarpos.service;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.exception.ProductValidationException;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.Subcategory;
import mx.com.bienestarpos.util.CurrentSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class ProductServiceTest {
    @TempDir Path tempDir;
    private SqliteProductDao dao;
    private ProductService service;
    private Category category;
    private Subcategory subcategory;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("products.db").toString());
        DatabaseInitializer.initialize();
        CurrentSession.start(new AuthenticationService(new SqliteUserDao()).createFirstAdmin("catalog-admin", "Admin catálogo", "prueba-segura-123".toCharArray()));
        dao = new SqliteProductDao();
        service = new ProductService(dao);
        category = service.saveCategory(new Category(null, "Abarrotes", "", true));
        subcategory = service.saveSubcategory(new Subcategory(null, category.id(), category.name(), "Granos", "", true));
    }

    @AfterEach void tearDown() { CurrentSession.clear(); System.clearProperty("bienestarpos.db.path"); }

    @Test void savesSearchesUpdatesAndSoftDeletesProduct() {
        Product created = service.save(product(null, "ARR-001", "750000001", "Arroz integral", subcategory.id(), "12.50", "19.90"));
        assertNotNull(created.id());
        assertEquals(1, service.search("integral", null, "name", true).size());
        assertEquals(1, service.search("ARR-001", null, "code", true).size());
        assertEquals(1, service.search("750000001", null, "name", true).size());
        Product edited = service.save(product(created.id(), "ARR-001", "750000001", "Arroz premium", subcategory.id(), "13", "20"));
        assertEquals("Arroz premium", edited.name());
        service.deactivate(created.id());
        assertTrue(service.search("Arroz", null, "name", true).isEmpty());
        assertFalse(dao.findProduct(created.id()).orElseThrow().active());
    }

    @Test void enforcesUniqueCodeAndCategoryCompatibleSubcategory() {
        service.save(product(null, "ARR-001", "750-unique", "Arroz", subcategory.id(), "10", "15"));
        assertThrows(IllegalStateException.class, () -> service.save(product(null, "ARR-001", null, "Otro arroz", null, "10", "15")));
        assertThrows(IllegalStateException.class, () -> service.save(product(null, "ARR-002", "750-unique", "Otro código", subcategory.id(), "10", "15")));

        Category other = service.saveCategory(new Category(null, "Bebidas", "", true));
        Product incompatible = new Product(null, "BEB-01", null, "Agua", "", other.id(), other.name(), subcategory.id(), subcategory.name(),
                new BigDecimal("1"), new BigDecimal("2"), BigDecimal.ZERO, BigDecimal.ZERO, "Pieza", null, true, null, null);
        assertThrows(ProductValidationException.class, () -> service.save(incompatible));
    }

    @Test void rejectsInvalidPricesAndRequiredNames() {
        Product invalidPrice = product(null, "ARR-002", null, "Arroz", null, "-1", "0");
        assertThrows(ProductValidationException.class, () -> service.save(invalidPrice));
        Product invalidName = new Product(null, "ARR-003", null, " ", "", category.id(), category.name(), null, null, BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, "Pieza", null, true, null, null);
        assertThrows(ProductValidationException.class, () -> service.save(invalidName));
    }

    @Test void rejectsMissingCodeOrUnitAndInvalidMinimumStock() {
        Product validBase = product(null, "ARR-010", null, "Arroz", null, "10", "15");
        Product missingCode = new Product(null, " ", null, validBase.name(), "", category.id(), category.name(), null, null,
                validBase.purchasePrice(), validBase.salePrice(), BigDecimal.ZERO, BigDecimal.ONE, "Pieza", null, true, null, null);
        Product missingUnit = new Product(null, "ARR-011", null, validBase.name(), "", category.id(), category.name(), null, null,
                validBase.purchasePrice(), validBase.salePrice(), BigDecimal.ZERO, BigDecimal.ONE, " ", null, true, null, null);
        Product negativeMinimum = new Product(null, "ARR-012", null, validBase.name(), "", category.id(), category.name(), null, null,
                validBase.purchasePrice(), validBase.salePrice(), BigDecimal.ZERO, new BigDecimal("-1"), "Pieza", null, true, null, null);

        assertThrows(ProductValidationException.class, () -> service.save(missingCode));
        assertThrows(ProductValidationException.class, () -> service.save(missingUnit));
        assertThrows(ProductValidationException.class, () -> service.save(negativeMinimum));
    }

    @Test void managesCategoriesAndSubcategoriesAndRejectsDuplicates() {
        Category edited = service.saveCategory(new Category(category.id(), "Despensa", "Actualizada", true));
        assertEquals("Despensa", edited.name());
        assertThrows(IllegalStateException.class, () -> service.saveCategory(new Category(null, "Despensa", "", true)));
        assertThrows(ProductValidationException.class, () -> service.saveCategory(new Category(null, " ", "", true)));
        assertEquals(1, service.subcategories(category.id()).size());
        Subcategory editedSubcategory = service.saveSubcategory(new Subcategory(subcategory.id(), category.id(), category.name(), "Cereales", "", true));
        assertEquals("Cereales", editedSubcategory.name());
        assertThrows(ProductValidationException.class, () -> service.saveSubcategory(new Subcategory(null, 99999L, "", "Inexistente", "", true)));
        service.deactivateSubcategory(subcategory.id(), category.id());
        assertTrue(service.subcategories(category.id()).isEmpty());
    }

    @Test void softDeletesCategoriesAndSubcategoriesAlongWithTheirProducts() {
        Product created = service.save(product(null, "ARR-004", null, "Frijol", subcategory.id(), "20", "30"));
        service.deactivateCategory(category.id());
        assertTrue(service.categories().isEmpty());
        assertTrue(service.search("Frijol", null, "name", true).isEmpty());
        assertFalse(dao.findProduct(created.id()).orElseThrow().active());
    }

    @Test void reactivatesCategoryAndSubcategoryExplicitlyWithoutReactivatingProducts() {
        Product created = service.save(product(null, "ARR-005", null, "Avena", subcategory.id(), "20", "30"));
        service.deactivateCategory(category.id());
        service.activateCategory(category.id());
        assertTrue(service.allCategories().stream().filter(c -> c.id().equals(category.id())).findFirst().orElseThrow().active());
        assertTrue(service.allSubcategories(category.id()).stream().noneMatch(Subcategory::active));
        service.activateSubcategory(subcategory.id(), category.id());
        assertTrue(service.subcategories(category.id()).stream().anyMatch(s -> s.id().equals(subcategory.id())));
        assertFalse(dao.findProduct(created.id()).orElseThrow().active(), "Reactivar clasificación no debe reactivar productos sin una acción explícita.");
    }

    private Product product(Long id, String code, String barcode, String name, Long subcategoryId, String purchase, String sale) {
        return new Product(id, code, barcode, name, "Descripción", category.id(), category.name(), subcategoryId,
                subcategoryId == null ? null : subcategory.name(), new BigDecimal(purchase), new BigDecimal(sale),
                BigDecimal.ZERO, new BigDecimal("2"), "Pieza", null, true, null, null);
    }
}

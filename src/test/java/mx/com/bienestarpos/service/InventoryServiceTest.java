package mx.com.bienestarpos.service;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteInventoryDao;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.InventoryItem;
import mx.com.bienestarpos.model.MovementType;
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
class InventoryServiceTest {
    @TempDir Path tempDir;
    private SqliteInventoryDao inventoryDao;
    private InventoryService inventory;
    private SqliteProductDao productDao;
    private ProductService products;
    private Category category;
    private long actorId;
    private long productId;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("inventory.db").toString());
        DatabaseInitializer.initialize();
        var user = new AuthenticationService(new SqliteUserDao()).createFirstAdmin("admin", "Admin de prueba", "prueba-segura-123".toCharArray());
        CurrentSession.start(user);
        actorId = user.id();
        productDao = new SqliteProductDao(); products = new ProductService(productDao);
        inventoryDao = new SqliteInventoryDao(); inventory = new InventoryService(inventoryDao);
        category = products.saveCategory(new Category(null, "Abarrotes", "", true));
        Subcategory subcategory = products.saveSubcategory(new Subcategory(null, category.id(), category.name(), "Granos", "", true));
        Product product = products.save(new Product(null, "ARR-01", "750001", "Arroz", "", category.id(), category.name(), subcategory.id(), subcategory.name(), new BigDecimal("10"), new BigDecimal("15"), BigDecimal.ZERO, new BigDecimal("3"), "Pieza", null, true, null, null));
        productId = product.id();
    }

    @AfterEach void tearDown() { CurrentSession.clear(); System.clearProperty("bienestarpos.db.path"); }

    @Test void entryExitAndAdjustmentsPersistBalancesAndActor() {
        var entry = inventory.applyFromSession(productId, MovementType.ENTRY, new BigDecimal("10"), "Compra a proveedor", "FAC-100");
        assertEquals(new BigDecimal("0"), entry.previousStock());
        assertEquals(new BigDecimal("10"), entry.newStock());
        assertEquals(actorId, entry.userId());
        assertEquals("Admin de prueba", entry.displayName());

        var exit = inventory.apply(productId, MovementType.EXIT, new BigDecimal("2"), actorId, "Merma", "");
        assertEquals(new BigDecimal("10"), exit.previousStock());
        assertEquals(new BigDecimal("8"), exit.newStock());
        var increase = inventory.apply(productId, MovementType.ADJUSTMENT_INCREASE, new BigDecimal("1.5"), actorId, "Conteo físico", "INV-1");
        assertEquals(new BigDecimal("9.5"), increase.newStock());
        var decrease = inventory.apply(productId, MovementType.ADJUSTMENT_DECREASE, new BigDecimal("0.5"), actorId, "Corrección", "INV-2");
        assertEquals(0, new BigDecimal("9.0").compareTo(decrease.newStock()));
        assertEquals(0, new BigDecimal("9.0").compareTo(productDao.findProduct(productId).orElseThrow().stock()));
        assertEquals(4, inventory.movements("", null).size());
    }

    @Test void rejectsNegativeResultAndLeavesStockAndHistoryUnchanged() {
        inventory.apply(productId, MovementType.ENTRY, new BigDecimal("2"), actorId, "Existencia inicial", "");
        assertThrows(IllegalArgumentException.class, () -> inventory.apply(productId, MovementType.EXIT, new BigDecimal("3"), actorId, "Salida excesiva", ""));
        assertEquals(new BigDecimal("2"), productDao.findProduct(productId).orElseThrow().stock());
        assertEquals(1, inventory.movements("", null).size());
    }

    @Test void filtersStockAndMovementHistoryAndKeepsMovementImmutable() throws Exception {
        inventory.apply(productId, MovementType.ENTRY, new BigDecimal("2"), actorId, "Conteo inicial", "REF-5");
        var low = inventory.stock("Arroz", InventoryItem.StockStatus.LOW_STOCK);
        assertEquals(1, low.size());
        assertEquals(InventoryItem.StockStatus.LOW_STOCK, low.getFirst().status());
        assertEquals(1, inventory.movements("REF-5", MovementType.ENTRY).size());
        assertEquals(1, inventory.movements("Admin de prueba", null).size());
        long movementId = inventory.movements("", null).getFirst().id();
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("UPDATE inventory_movement SET reason='alterado' WHERE id=" + movementId));
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("DELETE FROM inventory_movement WHERE id=" + movementId));
        }
    }

    @Test void rejectsInvalidQuantitiesReasonsAndDirectProductStockChanges() {
        assertThrows(IllegalArgumentException.class, () -> inventory.apply(productId, MovementType.ENTRY, BigDecimal.ZERO, actorId, "motivo", ""));
        assertThrows(IllegalArgumentException.class, () -> inventory.apply(productId, MovementType.ENTRY, BigDecimal.ONE, actorId, " ", ""));
        Product invalidStock = new Product(productId, "ARR-01", "750001", "Arroz", "", category.id(), category.name(), null, null, new BigDecimal("10"), new BigDecimal("15"), BigDecimal.ONE, new BigDecimal("3"), "Pieza", null, true, null, null);
        assertThrows(RuntimeException.class, () -> products.save(invalidStock));
    }
}

package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.InventoryItem;
import mx.com.bienestarpos.model.InventoryMovement;
import mx.com.bienestarpos.model.MovementType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface InventoryDao {
    List<InventoryItem> findStock(String search, InventoryItem.StockStatus status);
    List<InventoryMovement> findMovements(String search, MovementType type);
    Optional<InventoryMovement> findMovement(long id);
    InventoryMovement applyMovement(long productId, MovementType type, BigDecimal quantity, long userId, String reason, String reference);
}

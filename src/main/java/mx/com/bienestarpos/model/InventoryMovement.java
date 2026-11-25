package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InventoryMovement(long id, long productId, String productCode, String productName, MovementType type,
                                BigDecimal quantity, BigDecimal previousStock, BigDecimal newStock,
                                LocalDateTime occurredAt, long userId, String username, String displayName,
                                String reason, String reference) { }

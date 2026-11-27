package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CashMovement(long id, long sessionId, CashMovementType type, BigDecimal amount,
                           long userId, String username, LocalDateTime occurredAt, String concept,
                           String expenseCategory, String reference, String notes, Long saleId, Long returnId,
                           boolean expensePaidCash) { }

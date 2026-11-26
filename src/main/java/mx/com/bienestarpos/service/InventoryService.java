package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.InventoryDao;
import mx.com.bienestarpos.model.InventoryItem;
import mx.com.bienestarpos.model.InventoryMovement;
import mx.com.bienestarpos.model.MovementType;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.util.CurrentSession;

import java.math.BigDecimal;
import java.util.List;

public class InventoryService {
    private final InventoryDao dao;
    public InventoryService(InventoryDao dao) { this.dao = java.util.Objects.requireNonNull(dao); }

    public List<InventoryItem> stock(String search, InventoryItem.StockStatus status) { AccessControlService.require(Permission.INVENTORY_READ); return dao.findStock(search, status); }
    public List<InventoryMovement> movements(String search, MovementType type) { AccessControlService.require(Permission.INVENTORY_READ); return dao.findMovements(search, type); }
    public InventoryMovement movement(long id) { AccessControlService.require(Permission.INVENTORY_READ); return dao.findMovement(id).orElseThrow(() -> new IllegalArgumentException("El movimiento solicitado no existe.")); }

    public InventoryMovement apply(long productId, MovementType type, BigDecimal quantity, long userId, String reason, String reference) {
        AccessControlService.require(Permission.INVENTORY_WRITE);
        if (CurrentSession.requireUser().id() != userId) throw new SecurityException("El movimiento debe atribuirse al usuario autenticado.");
        if (productId <= 0) throw new IllegalArgumentException("Selecciona un producto válido.");
        if (type == null) throw new IllegalArgumentException("Selecciona el tipo de movimiento.");
        if (quantity == null || quantity.signum() <= 0 || quantity.precision() > 14 || quantity.scale() > 4) throw new IllegalArgumentException("La cantidad debe ser mayor que cero y tener hasta cuatro decimales.");
        if (reason == null || reason.isBlank() || reason.trim().length() > 250) throw new IllegalArgumentException("El motivo es obligatorio y debe tener hasta 250 caracteres.");
        if (reference != null && reference.trim().length() > 100) throw new IllegalArgumentException("La referencia debe tener hasta 100 caracteres.");
        if (userId <= 0) throw new IllegalArgumentException("No hay un usuario responsable válido en la sesión.");
        return dao.applyMovement(productId, type, quantity, userId, reason.trim(), reference == null ? "" : reference.trim());
    }

    public InventoryMovement applyFromSession(long productId, MovementType type, BigDecimal quantity, String reason, String reference) {
        return apply(productId, type, quantity, CurrentSession.requireUser().id(), reason, reference);
    }
}

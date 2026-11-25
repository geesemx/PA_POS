package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ShoppingCart {
    private final Map<Long, SaleCartLine> lines = new LinkedHashMap<>();

    public void add(Product product) {
        if (product == null || !product.active()) throw new IllegalArgumentException("Selecciona un producto activo.");
        SaleCartLine current = lines.get(product.id());
        BigDecimal quantity = current == null ? BigDecimal.ONE : current.quantity().add(BigDecimal.ONE);
        if (quantity.compareTo(product.stock()) > 0) throw new IllegalArgumentException("No hay existencias suficientes de " + product.name() + ".");
        lines.put(product.id(), new SaleCartLine(product, quantity, current == null ? BigDecimal.ZERO : current.discountPercent()));
    }

    public void setQuantity(long productId, BigDecimal quantity) {
        SaleCartLine current = requireLine(productId);
        if (quantity == null || quantity.signum() <= 0 || quantity.scale() > 4 || quantity.precision() > 14) throw new IllegalArgumentException("La cantidad debe ser mayor que cero y tener hasta cuatro decimales.");
        if (quantity.compareTo(current.product().stock()) > 0) throw new IllegalArgumentException("La cantidad supera las existencias disponibles.");
        lines.put(productId, new SaleCartLine(current.product(), quantity, current.discountPercent()));
    }

    public void setDiscountPercent(long productId, BigDecimal discountPercent) {
        SaleCartLine current = requireLine(productId);
        if (discountPercent == null || discountPercent.signum() < 0 || discountPercent.compareTo(BigDecimal.valueOf(100)) > 0 || discountPercent.scale() > 2) throw new IllegalArgumentException("El descuento debe estar entre 0 y 100% y usar hasta dos decimales.");
        lines.put(productId, new SaleCartLine(current.product(), current.quantity(), discountPercent));
    }

    public void remove(long productId) { lines.remove(productId); }
    public void clear() { lines.clear(); }
    public boolean isEmpty() { return lines.isEmpty(); }
    public List<SaleCartLine> lines() { return List.copyOf(new ArrayList<>(lines.values())); }
    public BigDecimal subtotal() { return lines.values().stream().map(SaleCartLine::subtotal).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add).setScale(2, RoundingMode.HALF_UP); }
    public BigDecimal discountTotal() { return lines.values().stream().map(SaleCartLine::discountAmount).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add).setScale(2, RoundingMode.HALF_UP); }
    public BigDecimal total() { return subtotal().subtract(discountTotal()).setScale(2, RoundingMode.HALF_UP); }

    private SaleCartLine requireLine(long productId) { SaleCartLine line = lines.get(productId); if (line == null) throw new IllegalArgumentException("El producto no está en el carrito."); return line; }
}

package mx.com.bienestarpos.service;

import mx.com.bienestarpos.model.PricedSaleLine;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.SaleLineRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class SaleCalculator {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private SaleCalculator() { }

    public static PricedSaleLine price(Product product, SaleLineRequest request) {
        BigDecimal quantity = request.quantity();
        BigDecimal discountPercent = request.discountPercent();
        if (quantity == null || quantity.signum() <= 0 || quantity.scale() > 4 || quantity.precision() > 14) throw new IllegalArgumentException("La cantidad debe ser mayor que cero y tener hasta cuatro decimales.");
        if (discountPercent == null || discountPercent.signum() < 0 || discountPercent.compareTo(HUNDRED) > 0 || discountPercent.scale() > 2) throw new IllegalArgumentException("El descuento debe estar entre 0 y 100%.");
        BigDecimal unitPrice = product.salePrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal subtotal = unitPrice.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount = subtotal.multiply(discountPercent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.subtract(discount).setScale(2, RoundingMode.HALF_UP);
        return new PricedSaleLine(product.id(), product.internalCode(), product.name(), quantity, unitPrice, discountPercent, subtotal, discount, total);
    }
}

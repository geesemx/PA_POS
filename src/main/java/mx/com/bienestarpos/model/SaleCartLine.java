package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record SaleCartLine(Product product, BigDecimal quantity, BigDecimal discountPercent) {
    public static final int MONEY_SCALE = 2;
    public BigDecimal subtotal() { return product.salePrice().setScale(MONEY_SCALE, RoundingMode.HALF_UP).multiply(quantity).setScale(MONEY_SCALE, RoundingMode.HALF_UP); }
    public BigDecimal discountAmount() { return subtotal().multiply(discountPercent).divide(BigDecimal.valueOf(100), MONEY_SCALE, RoundingMode.HALF_UP); }
    public BigDecimal total() { return subtotal().subtract(discountAmount()).setScale(MONEY_SCALE, RoundingMode.HALF_UP); }
}

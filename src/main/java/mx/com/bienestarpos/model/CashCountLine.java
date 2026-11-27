package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record CashCountLine(String denominationCode, String label, BigDecimal value, int quantity) {
    public BigDecimal subtotal() { return value.multiply(BigDecimal.valueOf(quantity)).setScale(2); }
}

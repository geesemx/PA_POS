package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SaleCommand(String idempotencyKey, long cashierUserId, LocalDateTime soldAt,
                          List<PricedSaleLine> lines, BigDecimal subtotal, BigDecimal discountTotal,
                          BigDecimal total, PaymentMethod paymentMethod, BigDecimal amountReceived,
                          BigDecimal changeAmount) {
    public SaleCommand { lines = List.copyOf(lines); }
}

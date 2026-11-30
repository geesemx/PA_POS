package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SaleCommand(String idempotencyKey, long cashierUserId, LocalDateTime soldAt,
                          List<PricedSaleLine> lines, BigDecimal subtotal, BigDecimal discountTotal,
                          BigDecimal total, PaymentMethod paymentMethod, BigDecimal amountReceived,
                          BigDecimal changeAmount, List<PaymentAllocation> payments) {
    public SaleCommand { lines = List.copyOf(lines); payments = List.copyOf(payments); }
    public SaleCommand(String idempotencyKey,long cashierUserId,LocalDateTime soldAt,List<PricedSaleLine> lines,
                       BigDecimal subtotal,BigDecimal discountTotal,BigDecimal total,PaymentMethod paymentMethod,
                       BigDecimal amountReceived,BigDecimal changeAmount){
        this(idempotencyKey,cashierUserId,soldAt,lines,subtotal,discountTotal,total,paymentMethod,amountReceived,
                changeAmount,List.of(new PaymentAllocation(paymentMethod,total,amountReceived,changeAmount,"")));
    }
}

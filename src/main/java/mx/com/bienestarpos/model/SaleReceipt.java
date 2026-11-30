package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SaleReceipt(long id, long cashierUserId, String folio, LocalDateTime soldAt, String cashierUsername,
                          String cashierName, List<PricedSaleLine> lines, BigDecimal subtotal,
                          BigDecimal discountTotal, BigDecimal total, PaymentMethod paymentMethod,
                          BigDecimal amountReceived, BigDecimal changeAmount,List<PaymentAllocation> payments) {
    public SaleReceipt { lines = List.copyOf(lines); payments=List.copyOf(payments); }
    public SaleReceipt(long id,long cashierUserId,String folio,LocalDateTime soldAt,String cashierUsername,
                       String cashierName,List<PricedSaleLine> lines,BigDecimal subtotal,BigDecimal discountTotal,
                       BigDecimal total,PaymentMethod paymentMethod,BigDecimal amountReceived,BigDecimal changeAmount){
        this(id,cashierUserId,folio,soldAt,cashierUsername,cashierName,lines,subtotal,discountTotal,total,paymentMethod,
                amountReceived,changeAmount,List.of());
    }
    public SaleReceipt(long id, String folio, LocalDateTime soldAt, String cashierUsername,
                       String cashierName, List<PricedSaleLine> lines, BigDecimal subtotal,
                       BigDecimal discountTotal, BigDecimal total, PaymentMethod paymentMethod,
                       BigDecimal amountReceived, BigDecimal changeAmount) {
        this(id, 0, folio, soldAt, cashierUsername, cashierName, lines, subtotal, discountTotal, total,
                paymentMethod, amountReceived, changeAmount);
    }
}

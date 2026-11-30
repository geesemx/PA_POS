package mx.com.bienestarpos.model;

import java.math.BigDecimal;

/** A payment portion applied to the sale. For cash, amount is net of change. */
public record PaymentAllocation(PaymentMethod method, BigDecimal amount, BigDecimal amountReceived,
                                BigDecimal changeAmount, String reference) { }

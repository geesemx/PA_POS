package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record PaymentResult(PaymentMethod method, BigDecimal amountReceived, BigDecimal changeAmount) { }

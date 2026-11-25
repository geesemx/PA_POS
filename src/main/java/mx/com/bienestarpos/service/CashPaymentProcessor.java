package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.PaymentProcessor;
import mx.com.bienestarpos.model.PaymentMethod;
import mx.com.bienestarpos.model.PaymentResult;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class CashPaymentProcessor implements PaymentProcessor {
    @Override public PaymentMethod method() { return PaymentMethod.CASH; }

    @Override public PaymentResult process(BigDecimal total, BigDecimal amountReceived) {
        if (total == null || total.signum() <= 0) throw new IllegalArgumentException("El total de la venta debe ser mayor que cero.");
        if (amountReceived == null || amountReceived.signum() < 0 || amountReceived.scale() > 2 || amountReceived.precision() > 14) throw new IllegalArgumentException("El efectivo recibido debe ser un importe válido con hasta dos decimales.");
        BigDecimal cash = amountReceived.setScale(2, RoundingMode.HALF_UP);
        BigDecimal due = total.setScale(2, RoundingMode.HALF_UP);
        if (cash.compareTo(due) < 0) throw new IllegalArgumentException("El efectivo recibido debe ser mayor o igual al total.");
        return new PaymentResult(PaymentMethod.CASH, cash, cash.subtract(due).setScale(2, RoundingMode.HALF_UP));
    }
}

package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.PaymentMethod;
import mx.com.bienestarpos.model.PaymentResult;
import java.math.BigDecimal;

public interface PaymentProcessor {
    PaymentMethod method();
    PaymentResult process(BigDecimal total, BigDecimal amountReceived);
}

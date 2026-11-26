package mx.com.bienestarpos.unit;

import mx.com.bienestarpos.service.CashPaymentProcessor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class CashPaymentProcessorTest {
    private final CashPaymentProcessor processor = new CashPaymentProcessor();

    @Test void acceptsExactPaymentAndCalculatesChangeWithMoneyRounding() {
        var exact = processor.process(new BigDecimal("12.345"), new BigDecimal("12.35"));
        assertEquals(new BigDecimal("12.35"), exact.amountReceived());
        assertEquals(new BigDecimal("0.00"), exact.changeAmount());

        var overpayment = processor.process(new BigDecimal("12.345"), new BigDecimal("20.00"));
        assertEquals(new BigDecimal("7.65"), overpayment.changeAmount());
    }

    @Test void rejectsZeroTotalUnderpaymentAndInvalidCashPrecision() {
        assertThrows(IllegalArgumentException.class, () -> processor.process(BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> processor.process(new BigDecimal("10"), new BigDecimal("9.99")));
        assertThrows(IllegalArgumentException.class, () -> processor.process(new BigDecimal("10"), new BigDecimal("10.001")));
        assertThrows(IllegalArgumentException.class, () -> processor.process(new BigDecimal("10"), new BigDecimal("-1")));
    }
}

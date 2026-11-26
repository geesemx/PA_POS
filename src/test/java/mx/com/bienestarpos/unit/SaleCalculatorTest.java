package mx.com.bienestarpos.unit;

import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.SaleLineRequest;
import mx.com.bienestarpos.service.SaleCalculator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class SaleCalculatorTest {
    private Product product(String price) {
        return new Product(7L, "P-7", null, "Producto", "", 1, "Abarrotes", null, null,
                BigDecimal.ONE, new BigDecimal(price), new BigDecimal("20"), BigDecimal.ZERO,
                "Pieza", null, true, null, null);
    }

    @Test void calculatesMoneyWithTwoDecimalRoundingAndDiscount() {
        var priced = SaleCalculator.price(product("10.005"),
                new SaleLineRequest(7, new BigDecimal("1.5"), new BigDecimal("12.5")));

        assertEquals(new BigDecimal("10.01"), priced.unitPrice());
        assertEquals(new BigDecimal("15.02"), priced.subtotal());
        assertEquals(new BigDecimal("1.88"), priced.discountAmount());
        assertEquals(new BigDecimal("13.14"), priced.total());
    }

    @Test void rejectsInvalidQuantitiesAndDiscounts() {
        assertThrows(IllegalArgumentException.class, () -> SaleCalculator.price(product("10"),
                new SaleLineRequest(7, BigDecimal.ZERO, BigDecimal.ZERO)));
        assertThrows(IllegalArgumentException.class, () -> SaleCalculator.price(product("10"),
                new SaleLineRequest(7, new BigDecimal("1.00001"), BigDecimal.ZERO)));
        assertThrows(IllegalArgumentException.class, () -> SaleCalculator.price(product("10"),
                new SaleLineRequest(7, BigDecimal.ONE, new BigDecimal("100.01"))));
        assertThrows(IllegalArgumentException.class, () -> SaleCalculator.price(product("10"),
                new SaleLineRequest(7, BigDecimal.ONE, new BigDecimal("1.001"))));
    }
}

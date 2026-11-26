package mx.com.bienestarpos.service;

import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.ShoppingCart;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class ShoppingCartTest {
    private Product product(BigDecimal stock) { return new Product(1L, "P-1", "750001", "Producto", "", 1, "Cat", null, null, BigDecimal.ONE, new BigDecimal("10.00"), stock, BigDecimal.ZERO, "Pieza", null, true, null, null); }

    @Test void mergesDuplicateScansAndCalculatesDiscountTotals() {
        ShoppingCart cart = new ShoppingCart();
        cart.add(product(new BigDecimal("5"))); cart.add(product(new BigDecimal("5")));
        assertEquals(1, cart.lines().size());
        assertEquals(0, new BigDecimal("2").compareTo(cart.lines().getFirst().quantity()));
        cart.setDiscountPercent(1, new BigDecimal("12.5"));
        assertEquals(0, new BigDecimal("20.00").compareTo(cart.subtotal()));
        assertEquals(0, new BigDecimal("2.50").compareTo(cart.discountTotal()));
        assertEquals(0, new BigDecimal("17.50").compareTo(cart.total()));
    }

    @Test void preventsInvalidQuantityDiscountAndStockOverflow() {
        ShoppingCart cart = new ShoppingCart(); cart.add(product(BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> cart.add(product(BigDecimal.ONE)));
        assertThrows(IllegalArgumentException.class, () -> cart.setQuantity(1, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> cart.setDiscountPercent(1, new BigDecimal("100.1")));
    }
}

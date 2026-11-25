package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record PricedSaleLine(long productId, String productCode, String productName, BigDecimal quantity,
                             BigDecimal unitPrice, BigDecimal discountPercent, BigDecimal subtotal,
                             BigDecimal discountAmount, BigDecimal total) { }

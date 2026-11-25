package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record SaleLineRequest(long productId, BigDecimal quantity, BigDecimal discountPercent) { }

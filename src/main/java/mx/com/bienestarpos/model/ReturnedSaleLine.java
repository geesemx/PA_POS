package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record ReturnedSaleLine(long saleLineId, long productId, String productCode, String productName,
                               BigDecimal soldQuantity, BigDecimal previouslyReturned,
                               BigDecimal returnableQuantity, BigDecimal unitPrice,
                               BigDecimal discountPercent, BigDecimal remainingRefund) { }

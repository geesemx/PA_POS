package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record ReturnReceiptLine(String productCode, String productName, BigDecimal quantity,
                                BigDecimal unitPrice, BigDecimal discountPercent,
                                BigDecimal refundAmount, ReturnDisposition disposition) { }

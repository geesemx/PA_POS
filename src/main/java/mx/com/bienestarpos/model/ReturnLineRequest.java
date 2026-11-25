package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record ReturnLineRequest(long saleLineId, BigDecimal quantity, ReturnDisposition disposition) { }

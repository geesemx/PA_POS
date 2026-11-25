package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record ReportRow(String item, String detail, BigDecimal quantity, BigDecimal amount) {
    public String getItem() { return item; }
    public String getDetail() { return detail; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getAmount() { return amount; }
}

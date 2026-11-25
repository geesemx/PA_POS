package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AnalyticsRawData(LocalDate fromDate, LocalDate toDate, BigDecimal grossSales,
                              BigDecimal returnedAmount, long transactionCount,
                              List<ProductRow> products, List<SalesTrendPoint> trend) {
    public AnalyticsRawData { products = List.copyOf(products); trend = List.copyOf(trend); }
    public record ProductRow(long id, String code, String name, String category, String unit,
                             BigDecimal stock, BigDecimal minimumStock, BigDecimal quantitySold) { }
}

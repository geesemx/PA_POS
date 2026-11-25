package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AnalyticsSnapshot(LocalDate fromDate, LocalDate toDate, BigDecimal grossSales,
                                BigDecimal returnedAmount, BigDecimal netSales, long transactionCount,
                                List<ProductAnalysis> products, List<SalesTrendPoint> trend) {
    public AnalyticsSnapshot { products = List.copyOf(products); trend = List.copyOf(trend); }
}

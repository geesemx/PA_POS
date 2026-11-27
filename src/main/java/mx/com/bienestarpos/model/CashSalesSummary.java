package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record CashSalesSummary(long saleCount, BigDecimal totalSales, BigDecimal cashSales,
                               BigDecimal cardSales, BigDecimal transferSales, BigDecimal discounts) { }

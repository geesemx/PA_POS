package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record ProductAnalysis(long productId, String code, String name, String category, String unit,
                              BigDecimal stock, BigDecimal minimumStock, BigDecimal quantitySold,
                              BigDecimal dailyAverage, BigDecimal coverageDays, BigDecimal suggestedPurchase,
                              String rotation, String recommendation, String dataQuality) { }

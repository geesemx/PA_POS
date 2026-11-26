package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record ProductAnalysis(long productId, String code, String name, String category, String unit,
                              BigDecimal stock, BigDecimal minimumStock, BigDecimal quantitySold,
                              BigDecimal dailyAverage, BigDecimal coverageDays, BigDecimal suggestedPurchase,
                              String rotation, String recommendation, String dataQuality) {
    public String getCode() { return code; }
    public String getName() { return name; }
    public BigDecimal getStock() { return stock; }
    public BigDecimal getMinimumStock() { return minimumStock; }
    public BigDecimal getQuantitySold() { return quantitySold; }
    public BigDecimal getCoverageDays() { return coverageDays; }
    public BigDecimal getSuggestedPurchase() { return suggestedPurchase; }
    public String getRecommendation() { return recommendation; }
}

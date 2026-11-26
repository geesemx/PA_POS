package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.AnalyticsDao;
import mx.com.bienestarpos.model.AnalyticsFilter;
import mx.com.bienestarpos.model.AnalyticsRawData;
import mx.com.bienestarpos.model.AnalyticsSnapshot;
import mx.com.bienestarpos.model.ProductAnalysis;
import mx.com.bienestarpos.model.Permission;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Deterministic demand and replenishment analysis; no external provider is required. */
public class AnalyticsService {
    private static final int TARGET_COVERAGE_DAYS = 14;
    private static final int LIMITED_HISTORY_DAYS = 14;
    private final AnalyticsDao dao;

    public AnalyticsService(AnalyticsDao dao) { this.dao = java.util.Objects.requireNonNull(dao); }

    public AnalyticsSnapshot analyze(AnalyticsFilter filter) {
        AccessControlService.require(Permission.ANALYTICS);
        if (filter != null && filter.fromDate() != null && filter.toDate() != null && filter.fromDate().isAfter(filter.toDate()))
            throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final.");
        AnalyticsRawData raw = dao.load(filter);
        long observedDays = raw.fromDate() == null || raw.toDate() == null ? 0 : Math.max(1, ChronoUnit.DAYS.between(raw.fromDate(), raw.toDate()) + 1);
        boolean historyLimited = observedDays < LIMITED_HISTORY_DAYS;
        List<ProductAnalysis> products = new ArrayList<>();
        for (AnalyticsRawData.ProductRow row : raw.products()) {
            BigDecimal average = observedDays > 0 ? row.quantitySold().divide(BigDecimal.valueOf(observedDays), 4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            BigDecimal coverage = average.signum() > 0 ? row.stock().divide(average, 1, RoundingMode.HALF_UP) : null;
            BigDecimal target = average.multiply(BigDecimal.valueOf(TARGET_COVERAGE_DAYS)).max(row.minimumStock());
            BigDecimal suggested = target.subtract(row.stock()).max(BigDecimal.ZERO).setScale(0, RoundingMode.CEILING);
            String rotation = row.quantitySold().signum() == 0 ? "Sin ventas en el periodo" : row.quantitySold().compareTo(BigDecimal.ONE) < 0 ? "Rotación baja" : "Con movimiento";
            String recommendation = row.stock().signum() <= 0 ? "Agotado: revisar reabastecimiento" : row.stock().compareTo(row.minimumStock()) <= 0 ? "Stock bajo: revisar compra" : "Existencia dentro del mínimo configurado";
            String quality = historyLimited ? "Base limitada: periodo menor a 14 días" : row.quantitySold().signum() == 0 ? "Sin ventas observadas en el periodo" : "Promedio calculado con el periodo seleccionado";
            if (observedDays == 0) { quality = "Base limitada: selecciona un periodo completo para calcular demanda y cobertura"; coverage = null; suggested = row.stock().compareTo(row.minimumStock()) <= 0 ? row.minimumStock().subtract(row.stock()).max(BigDecimal.ZERO).setScale(0, RoundingMode.CEILING) : BigDecimal.ZERO; }
            products.add(new ProductAnalysis(row.id(), row.code(), row.name(), row.category(), row.unit(), row.stock(), row.minimumStock(), row.quantitySold(), average, coverage, suggested, rotation, recommendation, quality));
        }
        products.sort(Comparator.comparing((ProductAnalysis p) -> p.stock().signum() > 0 && p.stock().compareTo(p.minimumStock()) > 0)
                .thenComparing(ProductAnalysis::suggestedPurchase, Comparator.reverseOrder()).thenComparing(ProductAnalysis::quantitySold, Comparator.reverseOrder()).thenComparing(ProductAnalysis::name));
        return new AnalyticsSnapshot(raw.fromDate(), raw.toDate(), raw.grossSales(), raw.returnedAmount(), raw.grossSales().subtract(raw.returnedAmount()), raw.transactionCount(), products, raw.trend());
    }
}

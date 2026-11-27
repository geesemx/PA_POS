package mx.com.bienestarpos.model;

import java.time.LocalDate;

public record ReportFilter(LocalDate fromDate, LocalDate toDate, Long categoryId,
                           Long subcategoryId, Long userId, Integer limit,
                           Long productId, PaymentMethod paymentMethod) {
    public ReportFilter(LocalDate fromDate, LocalDate toDate, Long categoryId,
                        Long subcategoryId, Long userId, Integer limit) {
        this(fromDate, toDate, categoryId, subcategoryId, userId, limit, null, null);
    }
}

package mx.com.bienestarpos.model;

import java.time.LocalDate;

public record ReportFilter(LocalDate fromDate, LocalDate toDate, Long categoryId,
                           Long subcategoryId, Long userId, Integer limit) { }

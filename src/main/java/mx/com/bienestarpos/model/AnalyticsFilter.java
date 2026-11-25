package mx.com.bienestarpos.model;

import java.time.LocalDate;

public record AnalyticsFilter(LocalDate fromDate, LocalDate toDate) { }

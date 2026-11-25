package mx.com.bienestarpos.model;

import java.time.LocalDate;

public record SaleSearchFilter(String query, LocalDate fromDate, LocalDate toDate, PaymentMethod paymentMethod) { }

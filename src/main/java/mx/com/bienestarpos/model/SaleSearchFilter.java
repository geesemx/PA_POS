package mx.com.bienestarpos.model;

import java.time.LocalDate;

public record SaleSearchFilter(String query, LocalDate fromDate, LocalDate toDate, PaymentMethod paymentMethod, Long cashierUserId) {
    public SaleSearchFilter(String query, LocalDate fromDate, LocalDate toDate, PaymentMethod paymentMethod) {
        this(query, fromDate, toDate, paymentMethod, null);
    }
}

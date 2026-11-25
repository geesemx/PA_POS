package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SaleListItem(long id, String folio, LocalDateTime soldAt, String cashierUsername,
                           String cashierName, BigDecimal total, PaymentMethod paymentMethod,
                           int itemCount, String status) { }

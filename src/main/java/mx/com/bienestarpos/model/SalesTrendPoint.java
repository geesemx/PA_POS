package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SalesTrendPoint(LocalDate day, BigDecimal sales, long transactionCount) { }

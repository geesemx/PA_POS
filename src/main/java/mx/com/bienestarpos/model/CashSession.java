package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CashSession(long id, String folio, String terminalCode, long openedBy,
                          String cashierName, LocalDateTime openedAt, BigDecimal openingFund,
                          String openingNotes, Status status, Long closedBy, LocalDateTime closedAt,
                          BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference,
                          String closingNotes) {
    public enum Status { OPEN, CLOSED }
}

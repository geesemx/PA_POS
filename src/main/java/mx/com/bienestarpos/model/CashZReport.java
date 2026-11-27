package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CashZReport(long id, String folio, long sessionId, String sessionFolio, String cashierName,
                          LocalDateTime openedAt, long userId, LocalDateTime closedAt,
                          BigDecimal expectedCash, BigDecimal countedCash, BigDecimal difference,
                          String closingNotes, String snapshotJson, List<CashCountLine> countLines) {
    public CashZReport { countLines = List.copyOf(countLines); }
}

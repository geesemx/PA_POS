package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ReturnReceipt(long id, String folio, String originalSaleFolio, LocalDateTime returnedAt,
                            String username, String cashierName, String reason, List<ReturnReceiptLine> lines,
                            BigDecimal totalRefund) {
    public ReturnReceipt { lines = List.copyOf(lines); }
}

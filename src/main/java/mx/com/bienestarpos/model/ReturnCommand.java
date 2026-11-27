package mx.com.bienestarpos.model;

import java.time.LocalDateTime;
import java.util.List;

public record ReturnCommand(long saleId, long userId, String reason, LocalDateTime returnedAt,
                           List<ReturnLineRequest> lines, RefundMethod refundMethod) {
    public ReturnCommand { lines = List.copyOf(lines); }
}

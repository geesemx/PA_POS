package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.CashMovement;
import mx.com.bienestarpos.model.CashMovementType;
import mx.com.bienestarpos.model.CashSession;
import mx.com.bienestarpos.model.CashSalesSummary;
import mx.com.bienestarpos.model.CashXReport;
import mx.com.bienestarpos.model.CashCountLine;
import mx.com.bienestarpos.model.CashZReport;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CashDao {
    CashSession openSession(long userId, String terminalCode, BigDecimal openingFund, String notes, LocalDateTime openedAt);
    default CashSession openSession(long userId, String terminalCode, BigDecimal openingFund, String notes,
                                    LocalDateTime openedAt, List<CashCountLine> openingCountLines) {
        return openSession(userId, terminalCode, openingFund, notes, openedAt);
    }
    Optional<CashSession> findOpenSession(String terminalCode);
    Optional<CashSession> findSession(long sessionId);
    CashMovement recordMovement(long sessionId, long userId, CashMovementType type, BigDecimal amount,
                                String concept, String expenseCategory, String reference, String notes, boolean expensePaidCash,
                                LocalDateTime occurredAt);
    List<CashMovement> findMovements(long sessionId);
    CashSalesSummary findSalesSummary(long sessionId);
    CashXReport createXReport(long sessionId, long userId, LocalDateTime createdAt, String snapshotJson);
    List<CashXReport> findXReports(long sessionId);
    List<CashXReport> findXReportsForUser(Long userId);
    CashZReport closeZ(long sessionId, long userId, LocalDateTime closedAt, BigDecimal expectedCash,
                       long expectedMovementCount, BigDecimal countedCash, String closingNotes,
                       List<CashCountLine> countLines, String snapshotJson);
    List<CashZReport> findZReports(Long userId);
    void recordPosAuthorization(long sessionId, long requesterUserId, long authorizerUserId, String action,
                                Long productId, LocalDateTime occurredAt, String details);
}

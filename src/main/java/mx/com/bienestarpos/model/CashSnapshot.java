package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.util.List;

public record CashSnapshot(CashSession session, BigDecimal cashSales, BigDecimal cashIn,
                           BigDecimal cashOut, BigDecimal cashExpenses, BigDecimal cashRefunds,
                           BigDecimal expectedCash, long saleCount, long cashInCount,
                           long cashOutCount, long expenseCount, long refundCount,
                           List<CashMovement> movements) {
    public CashSnapshot { movements = List.copyOf(movements); }
}

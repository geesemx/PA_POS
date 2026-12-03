package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.ReturnCommand;
import mx.com.bienestarpos.model.ReturnReceipt;
import mx.com.bienestarpos.model.ReturnedSaleLine;

import java.util.List;

public interface ReturnDao {
    List<ReturnedSaleLine> findReturnableLines(long saleId);
    ReturnReceipt completeReturn(ReturnCommand command);
    List<ReturnReceipt> findBySaleId(long saleId);
    default List<ReturnReceipt> findRecent(Long cashierUserId, int limit) { return List.of(); }
}

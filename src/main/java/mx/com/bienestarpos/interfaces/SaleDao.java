package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.SaleCommand;
import mx.com.bienestarpos.model.SaleReceipt;
import java.util.Optional;

public interface SaleDao {
    SaleReceipt completeSale(SaleCommand command);
    Optional<SaleReceipt> findByIdempotencyKey(String idempotencyKey);
}

package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.SaleCommand;
import mx.com.bienestarpos.model.SaleListItem;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.model.SaleSearchFilter;
import java.util.List;
import java.util.Optional;

public interface SaleDao {
    SaleReceipt completeSale(SaleCommand command);
    Optional<SaleReceipt> findByIdempotencyKey(String idempotencyKey);
    List<SaleListItem> findSales(SaleSearchFilter filter);
    Optional<SaleReceipt> findSaleById(long saleId);
}

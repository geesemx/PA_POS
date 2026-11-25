package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.SaleDao;
import mx.com.bienestarpos.model.SaleListItem;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.model.SaleSearchFilter;

import java.util.List;
import java.util.Objects;

public class SalesHistoryService {
    private final SaleDao sales;
    public SalesHistoryService(SaleDao sales) { this.sales = Objects.requireNonNull(sales); }
    public List<SaleListItem> search(SaleSearchFilter filter) {
        if (filter != null && filter.fromDate() != null && filter.toDate() != null && filter.fromDate().isAfter(filter.toDate())) throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final.");
        return sales.findSales(filter);
    }
    public SaleReceipt details(long saleId) { return sales.findSaleById(saleId).orElseThrow(() -> new IllegalArgumentException("No se encontró la venta seleccionada.")); }
}

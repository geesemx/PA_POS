package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.SaleDao;
import mx.com.bienestarpos.model.SaleListItem;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.model.SaleSearchFilter;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.util.CurrentSession;

import java.util.List;
import java.util.Objects;

public class SalesHistoryService {
    private final SaleDao sales;
    public SalesHistoryService(SaleDao sales) { this.sales = Objects.requireNonNull(sales); }
    public List<SaleListItem> search(SaleSearchFilter filter) {
        AccessControlService.require(Permission.SALES_READ);
        if (filter != null && filter.fromDate() != null && filter.toDate() != null && filter.fromDate().isAfter(filter.toDate())) throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final.");
        var session = CurrentSession.requireUser();
        SaleSearchFilter scoped = "CAJERO".equals(session.role())
                ? new SaleSearchFilter(filter == null ? null : filter.query(), filter == null ? null : filter.fromDate(), filter == null ? null : filter.toDate(), filter == null ? null : filter.paymentMethod(), session.id())
                : filter;
        return sales.findSales(scoped);
    }
    public SaleReceipt details(long saleId) {
        AccessControlService.require(Permission.SALES_READ);
        SaleReceipt receipt = sales.findSaleById(saleId).orElseThrow(() -> new IllegalArgumentException("No se encontró la venta seleccionada."));
        var session = CurrentSession.requireUser();
        if ("CAJERO".equals(session.role()) && receipt.cashierUserId() != session.id()) throw new SecurityException("Solo puedes consultar ventas realizadas por tu cuenta.");
        return receipt;
    }
}

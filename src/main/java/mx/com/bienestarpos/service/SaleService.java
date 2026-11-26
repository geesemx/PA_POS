package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.ProductDao;
import mx.com.bienestarpos.interfaces.SaleDao;
import mx.com.bienestarpos.model.PaymentResult;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.model.PricedSaleLine;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.SaleCommand;
import mx.com.bienestarpos.model.SaleLineRequest;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.util.CurrentSession;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public class SaleService {
    private final ProductDao products;
    private final SaleDao sales;
    private final CashPaymentProcessor cashPayment = new CashPaymentProcessor();

    public SaleService(ProductDao products, SaleDao sales) { this.products = java.util.Objects.requireNonNull(products); this.sales = java.util.Objects.requireNonNull(sales); }

    public SaleReceipt checkoutCash(List<SaleLineRequest> requests, BigDecimal amountReceived, long cashierUserId, String idempotencyKey) {
        AccessControlService.require(Permission.POS);
        if (CurrentSession.requireUser().id() != cashierUserId) throw new SecurityException("La venta debe atribuirse a la sesión autenticada.");
        if (requests == null || requests.isEmpty()) throw new IllegalArgumentException("Agrega al menos un producto al carrito.");
        if (cashierUserId <= 0) throw new IllegalArgumentException("Inicia sesión antes de finalizar la venta.");
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 80) throw new IllegalArgumentException("No se pudo validar la llave de la operación.");
        var existingSale = sales.findByIdempotencyKey(idempotencyKey);
        if (existingSale.isPresent()) return existingSale.get();
        HashSet<Long> ids = new HashSet<>();
        for (SaleLineRequest line : requests) if (line == null || line.productId() <= 0 || !ids.add(line.productId())) throw new IllegalArgumentException("El carrito contiene productos inválidos o duplicados.");

        List<PricedSaleLine> priced = requests.stream().map(request -> {
            Product product = products.findProduct(request.productId()).filter(Product::active).orElseThrow(() -> new IllegalArgumentException("Un producto del carrito ya no está disponible."));
            if (request.quantity() == null || request.quantity().compareTo(product.stock()) > 0) throw new IllegalArgumentException("Existencias insuficientes para " + product.name() + ".");
            return SaleCalculator.price(product, request);
        }).toList();

        BigDecimal subtotal = sum(priced.stream().map(PricedSaleLine::subtotal).toList());
        BigDecimal discountTotal = sum(priced.stream().map(PricedSaleLine::discountAmount).toList());
        BigDecimal total = subtotal.subtract(discountTotal).setScale(2, RoundingMode.HALF_UP);
        PaymentResult payment = cashPayment.process(total, amountReceived);
        SaleCommand command = new SaleCommand(idempotencyKey, cashierUserId, LocalDateTime.now(), priced, subtotal, discountTotal, total,
                payment.method(), payment.amountReceived(), payment.changeAmount());
        return sales.completeSale(command);
    }

    public SaleReceipt checkoutCashFromSession(List<SaleLineRequest> requests, BigDecimal amountReceived, String idempotencyKey) {
        return checkoutCash(requests, amountReceived, CurrentSession.requireUser().id(), idempotencyKey);
    }

    public static String newIdempotencyKey() { return UUID.randomUUID().toString(); }

    private BigDecimal sum(List<BigDecimal> values) { return values.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add).setScale(2, RoundingMode.HALF_UP); }
}

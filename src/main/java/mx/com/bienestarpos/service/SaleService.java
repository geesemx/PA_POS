package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.ProductDao;
import mx.com.bienestarpos.interfaces.SaleDao;
import mx.com.bienestarpos.model.PaymentResult;
import mx.com.bienestarpos.model.PaymentAllocation;
import mx.com.bienestarpos.model.PaymentMethod;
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
import java.util.ArrayList;
import java.util.EnumSet;

public class SaleService {
    private final ProductDao products;
    private final SaleDao sales;
    private final CashPaymentProcessor cashPayment = new CashPaymentProcessor();

    public SaleService(ProductDao products, SaleDao sales) { this.products = java.util.Objects.requireNonNull(products); this.sales = java.util.Objects.requireNonNull(sales); }

    public SaleReceipt checkoutCash(List<SaleLineRequest> requests, BigDecimal amountReceived, long cashierUserId, String idempotencyKey) {
        return checkout(requests,amountReceived,null,cashierUserId,idempotencyKey);
    }

    public SaleReceipt checkoutFromSession(List<SaleLineRequest> requests,List<PaymentAllocation> payments,String idempotencyKey){
        return checkout(requests,null,payments,CurrentSession.requireUser().id(),idempotencyKey);
    }

    private SaleReceipt checkout(List<SaleLineRequest> requests,BigDecimal cashReceived,List<PaymentAllocation> requestedPayments,
                                 long cashierUserId,String idempotencyKey){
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
        PaymentSummary payment;
        if(requestedPayments==null){
            PaymentResult cash=cashPayment.process(total,cashReceived);
            payment=new PaymentSummary(cash.method(),cash.amountReceived(),cash.changeAmount(),
                    List.of(new PaymentAllocation(PaymentMethod.CASH,total,cash.amountReceived(),cash.changeAmount(),"")));
        }else payment=validatePayments(total,requestedPayments);
        SaleCommand command = new SaleCommand(idempotencyKey, cashierUserId, LocalDateTime.now(), priced, subtotal, discountTotal, total,
                payment.method(), payment.amountReceived(), payment.changeAmount(),payment.allocations());
        return sales.completeSale(command);
    }

    public SaleReceipt checkoutCashFromSession(List<SaleLineRequest> requests, BigDecimal amountReceived, String idempotencyKey) {
        return checkoutCash(requests, amountReceived, CurrentSession.requireUser().id(), idempotencyKey);
    }

    public static String newIdempotencyKey() { return UUID.randomUUID().toString(); }

    private record PaymentSummary(PaymentMethod method,BigDecimal amountReceived,BigDecimal changeAmount,List<PaymentAllocation> allocations){}

    private PaymentSummary validatePayments(BigDecimal total,List<PaymentAllocation> requested){
        if(requested==null||requested.isEmpty())throw new IllegalArgumentException("Captura al menos una forma de pago.");
        EnumSet<PaymentMethod> methods=EnumSet.noneOf(PaymentMethod.class);List<PaymentAllocation> normalized=new ArrayList<>();
        BigDecimal applied=BigDecimal.ZERO.setScale(2),received=BigDecimal.ZERO.setScale(2),change=BigDecimal.ZERO.setScale(2);
        for(PaymentAllocation line:requested){
            if(line==null||line.method()==null||line.method()==PaymentMethod.MIXED||!methods.add(line.method()))
                throw new IllegalArgumentException("La combinación de pagos contiene un método duplicado o inválido.");
            BigDecimal amount=positiveMoney(line.amount(),"El importe aplicado de cada pago debe ser mayor que cero.");
            BigDecimal tender=positiveMoney(line.amountReceived(),"El importe recibido de cada pago debe ser mayor que cero.");
            BigDecimal returned=line.changeAmount()==null?null:money(line.changeAmount(),"El cambio no es válido.");
            String reference=line.reference()==null?"":line.reference().trim();if(reference.length()>120)throw new IllegalArgumentException("La referencia de tarjeta no puede superar 120 caracteres.");
            if(line.method()==PaymentMethod.CASH){
                if(tender.compareTo(amount)<0||returned==null||tender.subtract(amount).compareTo(returned)!=0)throw new IllegalArgumentException("El efectivo recibido debe cubrir el importe en efectivo y el cambio debe coincidir.");
            }else if(tender.compareTo(amount)!=0||(returned!=null&&returned.signum()!=0))throw new IllegalArgumentException("El pago con tarjeta o transferencia debe cubrir exactamente su importe y no lleva cambio.");
            normalized.add(new PaymentAllocation(line.method(),amount,tender,returned==null?BigDecimal.ZERO.setScale(2):returned,reference));
            applied=applied.add(amount);received=received.add(tender);change=change.add(returned==null?BigDecimal.ZERO:returned);
        }
        if(applied.compareTo(total)!=0)throw new IllegalArgumentException("La suma de los pagos debe ser igual al total de la venta.");
        PaymentMethod method=normalized.size()>1?PaymentMethod.MIXED:normalized.getFirst().method();
        return new PaymentSummary(method,received.setScale(2,RoundingMode.HALF_UP),change.setScale(2,RoundingMode.HALF_UP),List.copyOf(normalized));
    }

    private BigDecimal positiveMoney(BigDecimal value,String message){BigDecimal amount=money(value,message);if(amount.signum()<=0)throw new IllegalArgumentException(message);return amount;}
    private BigDecimal money(BigDecimal value,String message){if(value==null||value.scale()>2||value.precision()>14||value.signum()<0)throw new IllegalArgumentException(message);return value.setScale(2,RoundingMode.UNNECESSARY);}

    private BigDecimal sum(List<BigDecimal> values) { return values.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add).setScale(2, RoundingMode.HALF_UP); }
}

package mx.com.bienestarpos.util;

import mx.com.bienestarpos.model.PricedSaleLine;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.model.AppSettings;
import mx.com.bienestarpos.model.TicketConfiguration;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class ReceiptRenderer {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.forLanguageTag("es-MX"));
    private static final java.util.logging.Logger LOG=java.util.logging.Logger.getLogger(ReceiptRenderer.class.getName());
    private ReceiptRenderer() { }

    public static String asText(SaleReceipt receipt) {
        return asText(receipt, defaults());
    }

    public static String asText(SaleReceipt receipt, TicketConfiguration config) {
        if (receipt == null) throw new IllegalArgumentException("No hay una venta para mostrar.");
        if (config == null) config=defaults();
        StringBuilder out = new StringBuilder();
        out.append("┌────────────────────────────────────────┐\n");
        out.append("│  B  ").append(config.businessName()).append("\n");
        appendLine(out, config.address()); appendLine(out, config.phone()); appendLine(out, config.email()); if (!config.taxId().isBlank()) appendLine(out,"RFC: "+config.taxId());
        out.append("├────────────────────────────────────────┤\n");
        if (config.showFolio()) out.append("Folio: ").append(receipt.folio()).append('\n');
        if (config.showDateTime()) out.append("Fecha: ").append(receipt.soldAt().format(DATE)).append('\n');
        if (config.showCashier()) out.append("Cajero: ").append(receipt.cashierName()).append(" ( ").append(receipt.cashierUsername()).append(" )\n");
        out.append("──────────────────────────────────────────\n");
        if (config.showProductDetails()) for (PricedSaleLine line : receipt.lines()) {
            out.append(line.productName()).append("\n");
            out.append("  ").append(line.quantity().stripTrailingZeros().toPlainString()).append(" x ")
                    .append(money(line.unitPrice())).append("    ").append(money(line.subtotal())).append('\n');
            if (config.showDiscounts() && line.discountAmount().signum() > 0) out.append("  Descuento ").append(line.discountPercent().stripTrailingZeros().toPlainString()).append("%: -").append(money(line.discountAmount())).append('\n');
            out.append("  Importe: ").append(money(line.total())).append('\n');
        }
        out.append("──────────────────────────────────────────\n");
        out.append("Subtotal:       ").append(money(receipt.subtotal())).append('\n');
        if(config.showDiscounts()) out.append("Descuentos:    -").append(money(receipt.discountTotal())).append('\n');
        out.append("TOTAL:          ").append(money(receipt.total())).append('\n');
        out.append("Pago:           ").append(receipt.paymentMethod().label()).append('\n');
        if(receipt.payments().isEmpty())out.append("Efectivo:       ").append(money(receipt.amountReceived())).append('\n');
        else for(var payment:receipt.payments()){
            out.append(payment.method().label()).append(": ").append(money(payment.amount())).append('\n');
            if(payment.method()==mx.com.bienestarpos.model.PaymentMethod.CASH)out.append("  Recibido: ").append(money(payment.amountReceived())).append('\n');
            if(payment.method()==mx.com.bienestarpos.model.PaymentMethod.CARD&&!payment.reference().isBlank())out.append("  Referencia: ").append(payment.reference()).append('\n');
        }
        out.append("Cambio:         ").append(money(receipt.changeAmount())).append('\n');
        out.append("──────────────────────────────────────────\n");
        out.append("     ").append(config.ticketMessage().isBlank()?"¡Gracias por tu compra!":config.ticketMessage()).append('\n');
        out.append("└────────────────────────────────────────┘\n");
        return out.toString();
    }

    public static String asHtml(SaleReceipt receipt) {
        return asHtml(receipt, defaults());
    }

    public static String asHtml(SaleReceipt receipt, TicketConfiguration config) {
        if (receipt == null) throw new IllegalArgumentException("No hay una venta para exportar.");
        if (config == null) config=defaults();
        StringBuilder items = new StringBuilder();
        if (config.showProductDetails()) for (PricedSaleLine line : receipt.lines()) {
            items.append("<tr><td>").append(escape(line.productName())).append("<small>")
                    .append(line.quantity().stripTrailingZeros().toPlainString()).append(" × ").append(money(line.unitPrice())).append("</small>");
            if (config.showDiscounts() && line.discountAmount().signum() > 0) items.append("<small>Descuento ").append(line.discountPercent().stripTrailingZeros().toPlainString()).append("%: −").append(money(line.discountAmount())).append("</small>");
            items.append("</td><td class=\"amount\">").append(money(line.total())).append("</td></tr>");
        }
        StringBuilder meta=new StringBuilder(); if(config.showFolio()) meta.append("<div>Folio: ").append(escape(receipt.folio())).append("</div>"); if(config.showDateTime()) meta.append("<div>Fecha: ").append(escape(receipt.soldAt().format(DATE))).append("</div>"); if(config.showCashier()) meta.append("<div>Cajero: ").append(escape(receipt.cashierName())).append(" (").append(escape(receipt.cashierUsername())).append(")</div>");
        StringBuilder branding=new StringBuilder("<h1>").append(escape(config.businessName())).append("</h1>"); if(!config.address().isBlank()) branding.append("<p>").append(escape(config.address())).append("</p>"); if(!config.phone().isBlank()) branding.append("<p>").append(escape(config.phone())).append("</p>"); if(!config.email().isBlank()) branding.append("<p>").append(escape(config.email())).append("</p>"); if(!config.taxId().isBlank()) branding.append("<p>RFC: ").append(escape(config.taxId())).append("</p>");
        String logo=logoDataUri(config.logoPath());
        String logoHtml=logo.isBlank()?"<span class=\"logo\">B</span>":"<img class=\"logo-image\" src=\""+logo+"\" alt=\"Logotipo\">";
        String discount=config.showDiscounts()?"<div class=\"row\"><span>Descuentos</span><span>−"+money(receipt.discountTotal())+"</span></div>":"";
        String paymentBreakdown=receipt.payments().stream().map(payment->{
            String detail="<div class=\"row\"><span>"+escape(payment.method().label())+"</span><span>"+money(payment.amount())+"</span></div>";
            if(payment.method()==mx.com.bienestarpos.model.PaymentMethod.CASH)detail+="<div class=\"row\"><span>Efectivo recibido</span><span>"+money(payment.amountReceived())+"</span></div>";
            if(payment.method()==mx.com.bienestarpos.model.PaymentMethod.CARD&&!payment.reference().isBlank())detail+="<div class=\"row\"><span>Referencia</span><span>"+escape(payment.reference())+"</span></div>";
            return detail;
        }).reduce(String::concat).orElse("");
        String paper="Letter".equals(config.paperFormat())?"letter":config.paperFormat(); String pageSize="Letter".equals(config.paperFormat())?"letter":paper+" auto"; String width="Letter".equals(config.paperFormat())?"190mm":("58mm".equals(paper)?"50mm":"72mm");
        return ("""
                <!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>Ticket %s</title><style>
                @page{size:%s auto;margin:5mm}body{font:13px/1.4 Arial,sans-serif;color:#17243a;width:%s;margin:0 auto}
                header{text-align:center;border-bottom:1px dashed #8a94a3;padding:8px 0 12px}.logo{display:inline-grid;place-items:center;width:36px;height:36px;border-radius:10px;background:#2563eb;color:white;font-weight:bold;font-size:22px}.logo-image{width:48px;height:48px;object-fit:contain}
                h1{font-size:17px;margin:5px 0 0}p{margin:2px 0;color:#475569}.meta{padding:8px 0;border-bottom:1px dashed #8a94a3;font-size:11px}
                table{width:100%%;border-collapse:collapse;padding:8px 0}td{vertical-align:top;padding:7px 0;border-bottom:1px dotted #d2d7df}small{display:block;color:#64748b;font-size:10px}.amount{text-align:right;white-space:nowrap}
                .totals{padding:8px 0;border-bottom:1px dashed #8a94a3}.row{display:flex;justify-content:space-between;padding:2px 0}.grand{font-weight:bold;font-size:17px;padding-top:6px}.thanks{text-align:center;padding:13px 0;font-weight:bold}
                </style></head><body><header>%s%s</header><section class="meta">%s</section>
                <table><tbody>%s</tbody></table><section class="totals"><div class="row"><span>Subtotal</span><span>%s</span></div>%s
                <div class="row grand"><span>TOTAL</span><span>%s</span></div><div class="row"><span>Pago (%s)</span><span>%s</span></div>%s<div class="row"><span>Cambio</span><span>%s</span></div>
                </section><div class="thanks">%s</div></body></html>
                """).formatted(config.showFolio()?"Ticket "+escape(receipt.folio()):"Ticket",pageSize,width,logoHtml,branding,meta,items,money(receipt.subtotal()),discount,money(receipt.total()),escape(receipt.paymentMethod().label()),money(receipt.amountReceived()),paymentBreakdown,money(receipt.changeAmount()),escape(config.ticketMessage().isBlank()?"¡Gracias por tu compra!":config.ticketMessage()));
    }

    private static TicketConfiguration defaults() { var d=AppSettings.defaults(); var b=d.business(); var t=d.ticket(); return new TicketConfiguration(b.name(),b.address(),b.phone(),b.email(),b.taxId(),b.ticketMessage(),b.logoPath(),t.showCashier(),t.showDateTime(),t.showFolio(),t.showProductDetails(),t.showDiscounts(),t.paperFormat()); }
    private static void appendLine(StringBuilder out,String value) { if(value!=null&&!value.isBlank()) out.append("│     ").append(value).append('\n'); }
    private static String logoDataUri(String relative) {
        if(relative==null||relative.isBlank()) return "";
        try { java.nio.file.Path root=java.nio.file.Path.of(System.getProperty("bienestarpos.data.dir","data")).toAbsolutePath().normalize(); java.nio.file.Path image=java.nio.file.Path.of(relative); if(image.isAbsolute()) return ""; java.nio.file.Path resolved=root.resolve(image).normalize(); if(!resolved.startsWith(root)||!java.nio.file.Files.isRegularFile(resolved)) return ""; String ext=resolved.getFileName().toString().toLowerCase(Locale.ROOT); String mime=ext.endsWith(".png")?"image/png":"image/jpeg"; return "data:"+mime+";base64,"+java.util.Base64.getEncoder().encodeToString(java.nio.file.Files.readAllBytes(resolved)); } catch(Exception exception) { LOG.log(java.util.logging.Level.WARNING,"No se pudo cargar el logotipo local del ticket; se usará el distintivo tipográfico.",exception); return ""; }
    }

    private static String money(BigDecimal value) { return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(value); }
    private static String escape(String value) { return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;"); }
}

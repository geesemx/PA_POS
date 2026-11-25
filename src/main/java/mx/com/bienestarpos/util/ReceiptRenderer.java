package mx.com.bienestarpos.util;

import mx.com.bienestarpos.model.PricedSaleLine;
import mx.com.bienestarpos.model.SaleReceipt;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class ReceiptRenderer {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.forLanguageTag("es-MX"));
    private ReceiptRenderer() { }

    public static String asText(SaleReceipt receipt) {
        StringBuilder out = new StringBuilder();
        out.append("┌────────────────────────────────────────┐\n");
        out.append("│  B  BIENESTARPOS                       │\n");
        out.append("│     TIENDA DE ABARROTES                │\n");
        out.append("├────────────────────────────────────────┤\n");
        out.append("Folio: ").append(receipt.folio()).append('\n');
        out.append("Fecha: ").append(receipt.soldAt().format(DATE)).append('\n');
        out.append("Cajero: ").append(receipt.cashierName()).append(" ( ").append(receipt.cashierUsername()).append(" )\n");
        out.append("──────────────────────────────────────────\n");
        for (PricedSaleLine line : receipt.lines()) {
            out.append(line.productName()).append("\n");
            out.append("  ").append(line.quantity().stripTrailingZeros().toPlainString()).append(" x ")
                    .append(money(line.unitPrice())).append("    ").append(money(line.subtotal())).append('\n');
            if (line.discountAmount().signum() > 0) out.append("  Descuento ").append(line.discountPercent().stripTrailingZeros().toPlainString()).append("%: -").append(money(line.discountAmount())).append('\n');
            out.append("  Importe: ").append(money(line.total())).append('\n');
        }
        out.append("──────────────────────────────────────────\n");
        out.append("Subtotal:       ").append(money(receipt.subtotal())).append('\n');
        out.append("Descuentos:    -").append(money(receipt.discountTotal())).append('\n');
        out.append("TOTAL:          ").append(money(receipt.total())).append('\n');
        out.append("Pago:           ").append(receipt.paymentMethod().label()).append('\n');
        out.append("Efectivo:       ").append(money(receipt.amountReceived())).append('\n');
        out.append("Cambio:         ").append(money(receipt.changeAmount())).append('\n');
        out.append("──────────────────────────────────────────\n");
        out.append("     ¡Gracias por tu compra!\n");
        out.append("└────────────────────────────────────────┘\n");
        return out.toString();
    }

    public static String asHtml(SaleReceipt receipt) {
        StringBuilder items = new StringBuilder();
        for (PricedSaleLine line : receipt.lines()) {
            items.append("<tr><td>").append(escape(line.productName())).append("<small>")
                    .append(line.quantity().stripTrailingZeros().toPlainString()).append(" × ").append(money(line.unitPrice())).append("</small>");
            if (line.discountAmount().signum() > 0) items.append("<small>Descuento ").append(line.discountPercent().stripTrailingZeros().toPlainString()).append("%: −").append(money(line.discountAmount())).append("</small>");
            items.append("</td><td class=\"amount\">").append(money(line.total())).append("</td></tr>");
        }
        return """
                <!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>Ticket %s</title><style>
                @page{size:80mm auto;margin:5mm}body{font:13px/1.4 Arial,sans-serif;color:#17243a;width:72mm;margin:0 auto}
                header{text-align:center;border-bottom:1px dashed #8a94a3;padding:8px 0 12px}.logo{display:inline-grid;place-items:center;width:36px;height:36px;border-radius:10px;background:#2563eb;color:white;font-weight:bold;font-size:22px}
                h1{font-size:17px;margin:5px 0 0}p{margin:2px 0;color:#475569}.meta{padding:8px 0;border-bottom:1px dashed #8a94a3;font-size:11px}
                table{width:100%%;border-collapse:collapse;padding:8px 0}td{vertical-align:top;padding:7px 0;border-bottom:1px dotted #d2d7df}small{display:block;color:#64748b;font-size:10px}.amount{text-align:right;white-space:nowrap}
                .totals{padding:8px 0;border-bottom:1px dashed #8a94a3}.row{display:flex;justify-content:space-between;padding:2px 0}.grand{font-weight:bold;font-size:17px;padding-top:6px}.thanks{text-align:center;padding:13px 0;font-weight:bold}
                </style></head><body><header><span class="logo">B</span><h1>BIENESTARPOS</h1><p>Tienda de abarrotes</p></header>
                <section class="meta"><div>Folio: %s</div><div>Fecha: %s</div><div>Cajero: %s (%s)</div></section>
                <table><tbody>%s</tbody></table><section class="totals">
                <div class="row"><span>Subtotal</span><span>%s</span></div><div class="row"><span>Descuentos</span><span>−%s</span></div>
                <div class="row grand"><span>TOTAL</span><span>%s</span></div><div class="row"><span>Pago (%s)</span><span>%s</span></div><div class="row"><span>Cambio</span><span>%s</span></div>
                </section><div class="thanks">¡Gracias por tu compra!</div></body></html>
                """.formatted(escape(receipt.folio()), escape(receipt.folio()), escape(receipt.soldAt().format(DATE)), escape(receipt.cashierName()), escape(receipt.cashierUsername()), items,
                money(receipt.subtotal()), money(receipt.discountTotal()), money(receipt.total()), escape(receipt.paymentMethod().label()), money(receipt.amountReceived()), money(receipt.changeAmount()));
    }

    private static String money(BigDecimal value) { return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(value); }
    private static String escape(String value) { return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;"); }
}

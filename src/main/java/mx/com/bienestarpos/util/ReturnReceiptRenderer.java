package mx.com.bienestarpos.util;

import mx.com.bienestarpos.model.ReturnReceipt;
import mx.com.bienestarpos.model.ReturnReceiptLine;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class ReturnReceiptRenderer {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.forLanguageTag("es-MX"));
    private ReturnReceiptRenderer() { }

    public static String asText(ReturnReceipt receipt) {
        StringBuilder out = new StringBuilder("BIENESTARPOS · COMPROBANTE DE DEVOLUCIÓN\n");
        out.append("Folio: ").append(receipt.folio()).append('\n').append("Venta original: ").append(receipt.originalSaleFolio()).append('\n');
        out.append("Fecha: ").append(receipt.returnedAt().format(DATE)).append('\n').append("Usuario: ").append(receipt.cashierName()).append(" ( ").append(receipt.username()).append(" )\n");
        out.append("Motivo: ").append(receipt.reason()).append('\n').append("────────────────────────────────────────\n");
        for (ReturnReceiptLine line : receipt.lines()) {
            out.append(line.productName()).append(" · ").append(line.quantity().stripTrailingZeros().toPlainString()).append(" x ").append(money(line.unitPrice())).append('\n');
            out.append("  ").append(line.disposition().label()).append(" · Reembolso: ").append(money(line.refundAmount())).append('\n');
        }
        out.append("────────────────────────────────────────\nImporte de devolución: ").append(money(receipt.totalRefund())).append('\n');
        return out.toString();
    }

    public static String asHtml(ReturnReceipt receipt) {
        StringBuilder rows = new StringBuilder();
        for (ReturnReceiptLine line : receipt.lines()) rows.append("<tr><td>").append(escape(line.productName())).append("<small>").append(line.quantity().stripTrailingZeros().toPlainString()).append(" × ").append(money(line.unitPrice())).append(" · ").append(escape(line.disposition().label())).append("</small></td><td>").append(money(line.refundAmount())).append("</td></tr>");
        return """
                <!doctype html><html lang="es"><head><meta charset="utf-8"><title>Devolución %s</title><style>@page{size:80mm auto;margin:5mm}body{font:13px/1.4 Arial,sans-serif;width:72mm;margin:auto;color:#17243a}header{text-align:center;border-bottom:1px dashed #8792a3}table{width:100%%;border-collapse:collapse}td{padding:7px 0;border-bottom:1px dotted #ccd2db;vertical-align:top}td:last-child{text-align:right;white-space:nowrap}small{display:block;color:#64748b}.total{font-weight:bold;font-size:17px;text-align:right;padding:10px 0}</style></head><body>
                <header><h2>BIENESTARPOS</h2><p>Comprobante de devolución</p></header><p>Folio: %s<br>Venta: %s<br>Fecha: %s<br>Usuario: %s<br>Motivo: %s</p><table>%s</table><div class="total">Reembolso: %s</div>
                </body></html>
                """.formatted(escape(receipt.folio()), escape(receipt.folio()), escape(receipt.originalSaleFolio()), escape(receipt.returnedAt().format(DATE)), escape(receipt.cashierName()), escape(receipt.reason()), rows, money(receipt.totalRefund()));
    }
    private static String money(java.math.BigDecimal amount) { return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(amount); }
    private static String escape(String value) { return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;"); }
}

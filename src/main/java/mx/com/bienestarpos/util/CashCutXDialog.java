package mx.com.bienestarpos.util;

import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.print.PrinterJob;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import mx.com.bienestarpos.model.CashMovement;
import mx.com.bienestarpos.model.CashSnapshot;
import mx.com.bienestarpos.model.CashXReport;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Presenta un Corte X con diseño estructurado Bienestar POS, exportación HTML e impresión. */
public final class CashCutXDialog {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter TIME_ONLY = DateTimeFormatter.ofPattern("HH:mm");

    private CashCutXDialog() { }

    public static void show(Window owner, CashXReport report, CashSnapshot snapshot) {
        Dialog<Void> dialog = new Dialog<>();
        if (owner != null) dialog.initOwner(owner);
        dialog.setTitle("Corte X · " + report.folio());
        dialog.setResizable(true);
        var css = CashCutXDialog.class.getResource("/css/app.css");
        if (css != null) dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        dialog.getDialogPane().getStyleClass().add("pos-dialog-pane");

        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        Button closeBtn = (Button) dialog.getDialogPane().lookupButton(ButtonType.CLOSE);
        closeBtn.setText("Cerrar");
        closeBtn.getStyleClass().add("pos-modal-primary");
        dialog.setResultConverter(btn -> null);

        // Encabezado
        Label icon = new Label("▤");
        icon.getStyleClass().add("pos-modal-icon");
        Label title = new Label("Corte X (Parcial)");
        title.getStyleClass().add("pos-modal-title");
        Label statusPill = new Label("● TURNO ABIERTO");
        statusPill.getStyleClass().add("dash-date-pill");
        Button xBtn = new Button("×");
        xBtn.getStyleClass().add("pos-modal-close");
        xBtn.setOnAction(e -> { dialog.setResult(null); dialog.close(); });
        HBox headerRow = new HBox(10, icon, title, statusPill, spacer(), xBtn);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        // Barra de metadatos del turno
        var session = snapshot.session();
        HBox metaBar = new HBox(14,
                metaItem("Folio: " + report.folio()),
                spacer(),
                metaItem("Cajero: " + session.cashierName()),
                spacer(),
                metaItem("Caja: " + session.terminalCode()),
                spacer(),
                metaItem("Corte: " + report.createdAt().format(DATE_TIME)));
        metaBar.setAlignment(Pos.CENTER_LEFT);
        metaBar.getStyleClass().add("pos-opening-info-bar");

        // Caja destacada de efectivo esperado
        Label expCaption = new Label("EFECTIVO ESPERADO EN CAJA");
        expCaption.getStyleClass().add("pos-change-box-caption");
        Label expValue = new Label(money(snapshot.expectedCash()));
        expValue.getStyleClass().add("pos-change-box-value");
        long seconds = jsonLong(report.snapshotJson(), "duracionSegundos");
        Label expSub = new Label("Turno " + session.folio()
                + " · Apertura " + session.openedAt().format(TIME_ONLY)
                + " · Duración " + formatDuration(seconds));
        expSub.getStyleClass().add("pos-modal-subtitle");
        VBox expectedCard = new VBox(4, expCaption, expValue, expSub);
        expectedCard.setAlignment(Pos.CENTER);
        expectedCard.getStyleClass().add("pos-change-box");

        // Columna izquierda: flujo de efectivo
        VBox cashCard = new VBox(8,
                sectionTitle("Flujo de Efectivo"),
                new Separator(),
                row("Fondo inicial", money(session.openingFund()), "pos-pay-row-value"),
                row("Ventas en efectivo", "+" + money(snapshot.cashSales()), "pos-pay-row-discount"),
                row("Entradas (" + snapshot.cashInCount() + ")", "+" + money(snapshot.cashIn()), "pos-pay-row-discount"),
                row("Retiros (" + snapshot.cashOutCount() + ")", "−" + money(snapshot.cashOut()), "stock-warning"),
                row("Gastos en efectivo (" + snapshot.expenseCount() + ")", "−" + money(snapshot.cashExpenses()), "stock-warning"),
                row("Devoluciones efectivo (" + snapshot.refundCount() + ")", "−" + money(snapshot.cashRefunds()), "stock-out"),
                new Separator(),
                row("Esperado en cajón", money(snapshot.expectedCash()), "pos-pay-total-value"));
        cashCard.getStyleClass().add("pos-pay-summary-box");
        HBox.setHgrow(cashCard, Priority.ALWAYS);

        // Columna derecha: ventas por método de pago
        BigDecimal totalVentas = jsonDecimal(report.snapshotJson(), "totalVentas");
        long numVentas = jsonLong(report.snapshotJson(), "numeroVentas");
        BigDecimal ventasEfectivo = jsonDecimal(report.snapshotJson(), "ventasEfectivo");
        BigDecimal ventasTarjeta = jsonDecimal(report.snapshotJson(), "ventasTarjeta");
        BigDecimal ventasTransferencia = jsonDecimal(report.snapshotJson(), "ventasTransferencia");
        BigDecimal descuentos = jsonDecimal(report.snapshotJson(), "descuentos");

        VBox salesCard = new VBox(8,
                sectionTitle("Resumen de Ventas"),
                new Separator(),
                row("Tickets cobrados", String.valueOf(numVentas), "pos-pay-row-value"),
                row("Ventas efectivo", money(ventasEfectivo), "pos-pay-row-value"),
                row("Ventas tarjeta", money(ventasTarjeta), "pos-pay-row-value"),
                row("Ventas transferencia", money(ventasTransferencia), "pos-pay-row-value"),
                row("Descuentos aplicados", "−" + money(descuentos), "pos-pay-row-discount"),
                new Separator(),
                row("Total vendido", money(totalVentas), "pos-pay-total-value"));
        salesCard.getStyleClass().add("pos-pay-summary-box");
        HBox.setHgrow(salesCard, Priority.ALWAYS);

        HBox summaryColumns = new HBox(14, cashCard, salesCard);

        // Lista de movimientos recientes del turno
        VBox movRows = new VBox(6);
        if (snapshot.movements().isEmpty()) {
            Label empty = new Label("Sin movimientos registrados en este turno.");
            empty.getStyleClass().add("pos-modal-subtitle");
            movRows.getChildren().add(empty);
        } else {
            for (CashMovement m : snapshot.movements().reversed()) {
                Label time = new Label(m.occurredAt().format(TIME_ONLY));
                time.getStyleClass().add("pos-grid-card-code");
                time.setMinWidth(44);
                Label type = new Label(typeLabel(m));
                type.getStyleClass().add("dash-qty-pill");
                Label concept = new Label(m.concept());
                concept.getStyleClass().add("pos-pay-row-label");
                HBox.setHgrow(concept, Priority.ALWAYS);
                Label amount = new Label(signedAmount(m));
                amount.getStyleClass().add(isPositive(m) ? "pos-pay-row-discount" : "stock-warning");
                HBox movRow = new HBox(10, time, type, concept, amount);
                movRow.setAlignment(Pos.CENTER_LEFT);
                movRows.getChildren().add(movRow);
            }
        }
        ScrollPane movScroll = new ScrollPane(movRows);
        movScroll.setFitToWidth(true);
        movScroll.setPrefViewportHeight(120);
        movScroll.getStyleClass().add("pos-breakdown-scroll");

        VBox movSection = new VBox(8, sectionTitle("Movimientos del Turno (" + snapshot.movements().size() + ")"), movScroll);
        movSection.getStyleClass().add("pos-breakdown-panel");

        // Acciones de exportación / impresión
        Label actionFeedback = new Label();
        actionFeedback.getStyleClass().add("pos-scan-feedback");
        Button exportBtn = new Button("Exportar HTML imprimible");
        exportBtn.getStyleClass().add("secondary-button");
        exportBtn.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Exportar Corte X");
            chooser.setInitialFileName(report.folio() + ".html");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Reporte HTML imprimible", "*.html"));
            var file = chooser.showSaveDialog(owner);
            if (file != null) {
                try {
                    Files.writeString(file.toPath(), buildPrintableHtml(report, snapshot, totalVentas, numVentas, ventasEfectivo, ventasTarjeta, ventasTransferencia, descuentos), StandardCharsets.UTF_8);
                    actionFeedback.setText("Guardado en " + file.getName());
                } catch (Exception ex) {
                    actionFeedback.setText("Error al exportar: " + ex.getMessage());
                }
            }
        });

        Button printBtn = new Button("Imprimir");
        printBtn.getStyleClass().add("secondary-button");
        printBtn.setOnAction(e -> {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) { actionFeedback.setText("No hay impresora disponible."); return; }
            if (job.showPrintDialog(owner)) {
                Label printable = new Label(buildPlainText(report, snapshot, totalVentas, numVentas, ventasEfectivo, ventasTarjeta, ventasTransferencia, descuentos));
                printable.setStyle("-fx-font-family: Monospaced; -fx-font-size: 9px;");
                if (job.printPage(printable)) { job.endJob(); actionFeedback.setText("Enviado a impresora."); }
                else { job.cancelJob(); actionFeedback.setText("No se pudo imprimir."); }
            }
        });

        HBox actionRow = new HBox(10, exportBtn, printBtn, spacer(), actionFeedback);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        VBox scrollableBody = new VBox(12, metaBar, expectedCard, summaryColumns, movSection);
        ScrollPane bodyScroll = new ScrollPane(scrollableBody);
        bodyScroll.setFitToWidth(true);
        bodyScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        bodyScroll.getStyleClass().add("dash-scroll");
        VBox.setVgrow(bodyScroll, Priority.ALWAYS);

        VBox content = new VBox(12, headerRow, new Separator(), bodyScroll, actionRow);
        content.getStyleClass().add("pos-modal-container");

        Rectangle2D bounds = resolveScreenBounds(owner);
        double dialogWidth = Math.min(bounds.getWidth() - 48, Math.min(780, Math.max(600, bounds.getWidth() * 0.72)));
        double dialogHeight = Math.min(bounds.getHeight() - 48, Math.min(640, Math.max(460, bounds.getHeight() * 0.84)));

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setMinSize(Math.min(540, dialogWidth), Math.min(420, dialogHeight));
        dialog.getDialogPane().setPrefSize(dialogWidth, dialogHeight);
        dialog.setOnShown(e -> {
            Window w = dialog.getDialogPane().getScene().getWindow();
            if (w instanceof Stage stage) {
                stage.setMinWidth(Math.min(540, dialogWidth));
                stage.setMinHeight(Math.min(420, dialogHeight));
                stage.setWidth(dialogWidth);
                stage.setHeight(dialogHeight);
                stage.setX(bounds.getMinX() + Math.max(0, (bounds.getWidth() - dialogWidth) / 2));
                stage.setY(bounds.getMinY() + Math.max(0, (bounds.getHeight() - dialogHeight) / 2));
            }
        });
        dialog.showAndWait();
    }

    private static Rectangle2D resolveScreenBounds(Window owner) {
        if (owner != null && !Double.isNaN(owner.getX()) && !Double.isNaN(owner.getY())) {
            var screens = Screen.getScreensForRectangle(owner.getX(), owner.getY(),
                    Math.max(1, owner.getWidth()), Math.max(1, owner.getHeight()));
            if (!screens.isEmpty()) return screens.get(0).getVisualBounds();
        }
        return Screen.getPrimary().getVisualBounds();
    }

    private static Label sectionTitle(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("pos-pay-total-caption");
        return l;
    }

    private static Label metaItem(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("pos-opening-info-item");
        return l;
    }

    private static HBox row(String label, String value, String valueClass) {
        Label l = new Label(label);
        l.getStyleClass().add("pos-pay-row-label");
        Label v = new Label(value);
        v.getStyleClass().add(valueClass);
        HBox box = new HBox(l, spacer(), v);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private static String typeLabel(CashMovement m) {
        return switch (m.type()) {
            case OPENING -> "APERTURA";
            case SALE -> "VENTA";
            case CASH_IN -> "ENTRADA";
            case CASH_OUT -> "RETIRO";
            case EXPENSE -> "GASTO";
            case REFUND -> "DEVOLUCIÓN";
            case CASH_ADJUSTMENT -> "AJUSTE";
        };
    }

    private static boolean isPositive(CashMovement m) {
        return switch (m.type()) {
            case OPENING, SALE, CASH_IN, CASH_ADJUSTMENT -> true;
            case CASH_OUT, REFUND, EXPENSE -> false;
        };
    }

    private static String signedAmount(CashMovement m) {
        String sign = isPositive(m) ? "+" : "−";
        return sign + money(m.amount());
    }

    private static BigDecimal jsonDecimal(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\":\\s*(-?\\d+(?:\\.\\d+)?)").matcher(json == null ? "" : json);
        return m.find() ? new BigDecimal(m.group(1)).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private static long jsonLong(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\":\\s*(-?\\d+)").matcher(json == null ? "" : json);
        return m.find() ? Long.parseLong(m.group(1)) : 0L;
    }

    private static String formatDuration(long seconds) {
        if (seconds < 60) return seconds + " s";
        long mins = seconds / 60;
        long hrs = mins / 60;
        long remMins = mins % 60;
        return hrs > 0 ? hrs + " h " + remMins + " min" : mins + " min";
    }

    private static String money(BigDecimal value) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
                .format((value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP));
    }

    private static String buildPlainText(CashXReport report, CashSnapshot s, BigDecimal totalVentas, long numVentas,
                                         BigDecimal vEfec, BigDecimal vTarj, BigDecimal vTransf, BigDecimal desc) {
        return "BIENESTAR POS · CORTE X (PARCIAL)\n"
                + "Folio: " + report.folio() + "\n"
                + "Turno: " + s.session().folio() + " | Caja: " + s.session().terminalCode() + "\n"
                + "Cajero: " + s.session().cashierName() + "\n"
                + "Fecha: " + report.createdAt().format(DATE_TIME) + "\n"
                + "----------------------------------------\n"
                + "Fondo inicial:       " + money(s.session().openingFund()) + "\n"
                + "Ventas efectivo:     " + money(s.cashSales()) + "\n"
                + "Entradas efectivo:   " + money(s.cashIn()) + "\n"
                + "Retiros efectivo:   -" + money(s.cashOut()) + "\n"
                + "Gastos efectivo:    -" + money(s.cashExpenses()) + "\n"
                + "Devoluciones efec.: -" + money(s.cashRefunds()) + "\n"
                + "EFECTIVO ESPERADO:   " + money(s.expectedCash()) + "\n"
                + "----------------------------------------\n"
                + "Tickets cobrados:    " + numVentas + "\n"
                + "Ventas efectivo:     " + money(vEfec) + "\n"
                + "Ventas tarjeta:      " + money(vTarj) + "\n"
                + "Ventas transfer.:    " + money(vTransf) + "\n"
                + "Descuentos:         -" + money(desc) + "\n"
                + "TOTAL VENDIDO:       " + money(totalVentas) + "\n";
    }

    private static String buildPrintableHtml(CashXReport report, CashSnapshot s, BigDecimal totalVentas, long numVentas,
                                             BigDecimal vEfec, BigDecimal vTarj, BigDecimal vTransf, BigDecimal desc) {
        String plain = buildPlainText(report, s, totalVentas, numVentas, vEfec, vTarj, vTransf, desc)
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<!doctype html><html lang=\"es\"><head><meta charset=\"utf-8\"><title>Corte X " + report.folio()
                + "</title><style>body{font-family:sans-serif;background:#f3f5f8;padding:24px;color:#0f1e36}"
                + ".card{max-width:440px;margin:auto;background:#fff;border-radius:12px;padding:20px;border:1px solid #e2e8f0}"
                + "h1{margin:0 0 8px;color:#0b7a5c;font-size:18px}pre{font-family:monospace;font-size:12px;line-height:1.5;white-space:pre-wrap}"
                + "@media print{body{background:#fff;padding:0}.card{border:none}}</style></head>"
                + "<body><div class=\"card\"><h1>Bienestar POS · Corte X</h1><pre>" + plain + "</pre></div></body></html>";
    }
}

package mx.com.bienestarpos.controller;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.print.PrinterJob;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import mx.com.bienestarpos.dao.impl.SqliteReturnDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteSettingsDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.service.ReturnReceiptExportService;
import mx.com.bienestarpos.service.ReturnService;
import mx.com.bienestarpos.service.SalesHistoryService;
import mx.com.bienestarpos.service.SettingsService;
import mx.com.bienestarpos.service.TicketExportService;
import mx.com.bienestarpos.util.ReceiptRenderer;
import mx.com.bienestarpos.util.ReturnReceiptRenderer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class SalesHistoryController {
    @FXML private TextField queryField;
    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private ComboBox<String> paymentFilter;
    @FXML private TableView<SaleListItem> salesTable;
    @FXML private TableColumn<SaleListItem, String> folioColumn;
    @FXML private TableColumn<SaleListItem, String> dateColumn;
    @FXML private TableColumn<SaleListItem, String> cashierColumn;
    @FXML private TableColumn<SaleListItem, String> itemsColumn;
    @FXML private TableColumn<SaleListItem, String> paymentColumn;
    @FXML private TableColumn<SaleListItem, String> totalColumn;
    @FXML private Label resultCount;
    @FXML private Label feedback;
    @FXML private Label filteredTotalLabel, filteredCountLabel, filteredAvgLabel, filteredItemsLabel;
    @FXML private Button periodAllBtn, periodTodayBtn, periodWeekBtn, periodMonthBtn;
    @FXML private Button showTicketButton, showReturnsButton, startReturnButton;
    @FXML private VBox detailEmptyBox, detailContentBox, detailItemsBox;
    @FXML private HBox detailDiscountRow, detailCashRow;
    @FXML private Label detailFolioLabel, detailPaymentLabel, detailMetaLabel, detailItemCountLabel;
    @FXML private Label detailSubtotalLabel, detailDiscountLabel, detailTotalLabel, detailReceivedLabel, detailChangeLabel;

    private final SalesHistoryService history = new SalesHistoryService(new SqliteSaleDao());
    private final ReturnService returns = new ReturnService(new SqliteReturnDao());
    private final ReturnReceiptExportService returnExport = new ReturnReceiptExportService();
    private final SettingsService settings = new SettingsService(new SqliteSettingsDao());
    private final DateTimeFormatter dateTime = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private boolean canReturn;
    private boolean updatingDates;

    @FXML private void initialize() {
        canReturn = mx.com.bienestarpos.service.AccessControlService.allows(mx.com.bienestarpos.model.Permission.RETURNS);
        salesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        folioColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().folio()));
        folioColumn.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                getStyleClass().removeAll("friendly-folio-cell");
                if (!empty) getStyleClass().add("friendly-folio-cell");
            }
        });
        dateColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().soldAt().format(dateTime)));
        cashierColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().cashierName()));
        itemsColumn.setCellValueFactory(cell -> new SimpleStringProperty(Integer.toString(cell.getValue().itemCount())));
        itemsColumn.setCellFactory(col -> pillTableCell("dash-qty-pill"));
        paymentColumn.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().paymentMethod().label()));
        paymentColumn.setCellFactory(col -> pillTableCell("dash-avg-chip"));
        totalColumn.setCellValueFactory(cell -> new SimpleStringProperty(money(cell.getValue().total())));
        totalColumn.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setAlignment(Pos.CENTER_RIGHT);
                getStyleClass().removeAll("dash-sale-total-cell");
                if (!empty) getStyleClass().add("dash-sale-total-cell");
            }
        });
        paymentFilter.setItems(FXCollections.observableArrayList("Todas", PaymentMethod.CASH.label(), PaymentMethod.CARD.label(), PaymentMethod.TRANSFER.label(), PaymentMethod.MIXED.label()));
        paymentFilter.getSelectionModel().selectFirst();
        salesTable.setRowFactory(table -> {
            TableRow<SaleListItem> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) showTicket();
            });
            return row;
        });
        salesTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, selected) -> updateDetailPanel(selected));
        queryField.textProperty().addListener((observable, oldValue, newValue) -> search());
        search();
    }

    @FXML private void filterAll() {
        applyQuickPeriod(null, null, periodAllBtn);
    }

    @FXML private void filterToday() {
        LocalDate today = LocalDate.now();
        applyQuickPeriod(today, today, periodTodayBtn);
    }

    @FXML private void filterWeek() {
        LocalDate today = LocalDate.now();
        applyQuickPeriod(today.minusDays(6), today, periodWeekBtn);
    }

    @FXML private void filterMonth() {
        LocalDate today = LocalDate.now();
        applyQuickPeriod(today.withDayOfMonth(1), today, periodMonthBtn);
    }

    @FXML private void onDateChanged() {
        if (updatingDates) return;
        setActivePeriodButton(null);
        search();
    }

    private void applyQuickPeriod(LocalDate from, LocalDate to, Button activeBtn) {
        updatingDates = true;
        try {
            fromDate.setValue(from);
            toDate.setValue(to);
        } finally {
            updatingDates = false;
        }
        setActivePeriodButton(activeBtn);
        search();
    }

    private void setActivePeriodButton(Button active) {
        for (Button btn : List.of(periodAllBtn, periodTodayBtn, periodWeekBtn, periodMonthBtn)) {
            if (btn == null) continue;
            btn.getStyleClass().remove("sales-quick-pill-active");
            if (btn == active) btn.getStyleClass().add("sales-quick-pill-active");
        }
    }

    @FXML private void search() {
        try {
            SaleListItem previousSelection = salesTable.getSelectionModel().getSelectedItem();
            PaymentMethod method = paymentFilter == null || paymentFilter.getValue() == null || "Todas".equals(paymentFilter.getValue()) ? null : paymentMethod(paymentFilter.getValue());
            List<SaleListItem> rows = history.search(new SaleSearchFilter(queryField.getText(), fromDate.getValue(), toDate.getValue(), method));
            salesTable.getItems().setAll(rows);
            resultCount.setText(rows.size() + (rows.size() == 1 ? " venta" : " ventas"));
            BigDecimal sum = rows.stream().map(SaleListItem::total).reduce(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), BigDecimal::add);
            int totalItems = rows.stream().mapToInt(SaleListItem::itemCount).sum();
            BigDecimal avg = rows.isEmpty() ? BigDecimal.ZERO : sum.divide(BigDecimal.valueOf(rows.size()), 2, RoundingMode.HALF_UP);
            filteredTotalLabel.setText(money(sum));
            filteredCountLabel.setText(Integer.toString(rows.size()));
            if (filteredAvgLabel != null) filteredAvgLabel.setText(money(avg));
            filteredItemsLabel.setText(Integer.toString(totalItems));
            feedback.setText("");

            if (rows.isEmpty()) {
                updateDetailPanel(null);
            } else {
                SaleListItem toSelect = previousSelection == null ? rows.get(0)
                        : rows.stream().filter(r -> r.id() == previousSelection.id()).findFirst().orElse(rows.get(0));
                salesTable.getSelectionModel().select(toSelect);
                updateDetailPanel(toSelect);
            }
        } catch (RuntimeException exception) { feedback.setText(exception.getMessage()); }
    }

    private void updateDetailPanel(SaleListItem item) {
        boolean hasSelection = item != null;
        detailEmptyBox.setVisible(!hasSelection);
        detailEmptyBox.setManaged(!hasSelection);
        detailContentBox.setVisible(hasSelection);
        detailContentBox.setManaged(hasSelection);
        if (!hasSelection) return;

        try {
            SaleReceipt receipt = history.details(item.id());
            detailFolioLabel.setText(receipt.folio());
            detailPaymentLabel.setText(receipt.paymentMethod().label());
            detailMetaLabel.setText(receipt.soldAt().format(dateTime) + "  ·  Cajero: " + receipt.cashierName());
            int lineCount = receipt.lines().size();
            detailItemCountLabel.setText(lineCount + (lineCount == 1 ? " producto" : " productos"));

            detailItemsBox.getChildren().clear();
            for (PricedSaleLine line : receipt.lines()) {
                Label name = new Label(line.productName());
                name.getStyleClass().add("sales-detail-item-name");
                name.setWrapText(true);
                Label qtyPrice = new Label(qty(line.quantity()) + " × " + money(line.unitPrice()));
                qtyPrice.getStyleClass().add("stat-footnote");
                VBox left = new VBox(2, name, qtyPrice);
                HBox.setHgrow(left, Priority.ALWAYS);

                Label lineTotal = new Label(money(line.total()));
                lineTotal.getStyleClass().add("sales-detail-item-total");
                HBox row = new HBox(8, left, lineTotal);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("sales-detail-item-row");
                detailItemsBox.getChildren().add(row);
            }

            detailSubtotalLabel.setText(money(receipt.subtotal()));
            boolean hasDiscount = receipt.discountTotal() != null && receipt.discountTotal().signum() > 0;
            detailDiscountRow.setVisible(hasDiscount);
            detailDiscountRow.setManaged(hasDiscount);
            if (hasDiscount) detailDiscountLabel.setText("-" + money(receipt.discountTotal()));
            detailTotalLabel.setText(money(receipt.total()));

            boolean hasCashInfo = receipt.amountReceived() != null && receipt.amountReceived().signum() > 0;
            detailCashRow.setVisible(hasCashInfo);
            detailCashRow.setManaged(hasCashInfo);
            if (hasCashInfo) {
                detailReceivedLabel.setText("Recibido: " + money(receipt.amountReceived()));
                detailChangeLabel.setText("Cambio: " + money(receipt.changeAmount() == null ? BigDecimal.ZERO : receipt.changeAmount()));
            }

            startReturnButton.setDisable(!canReturn);
            int returnCount = canReturn ? returns.history(item.id()).size() : 0;
            showReturnsButton.setDisable(!canReturn || returnCount == 0);
            showReturnsButton.setText(returnCount > 0 ? "Ver devoluciones (" + returnCount + ")" : "Sin devoluciones");
        } catch (RuntimeException exception) {
            feedback.setText(exception.getMessage());
        }
    }

    private TableCell<SaleListItem, String> pillTableCell(String styleClass) {
        return new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); setText(null); return; }
                Label pill = new Label(item);
                pill.getStyleClass().add(styleClass);
                setGraphic(pill);
                setText(null);
                setAlignment(Pos.CENTER);
            }
        };
    }

    @FXML private void clearFilters() {
        updatingDates = true;
        try {
            queryField.clear();
            fromDate.setValue(null);
            toDate.setValue(null);
            paymentFilter.getSelectionModel().selectFirst();
        } finally {
            updatingDates = false;
        }
        setActivePeriodButton(periodAllBtn);
        search();
    }

    @FXML private void showDetails() { selectedSale().ifPresent(item -> showReceipt(history.details(item.id()), "Detalle de venta")); }
    @FXML private void showTicket() { selectedSale().ifPresent(item -> showReceipt(history.details(item.id()), "Ticket · " + item.folio())); }
    @FXML private void startReturn() { selectedSale().ifPresent(this::openReturnDialog); }

    @FXML private void showReturns() {
        selectedSale().ifPresent(item -> {
            List<ReturnReceipt> receipts = returns.history(item.id());
            if (receipts.isEmpty()) { info("Esta venta todavía no tiene devoluciones."); return; }
            String text = receipts.stream().map(ReturnReceiptRenderer::asText).reduce((left, right) -> left + "\n\n" + right).orElse("");
            TextArea preview = new TextArea(text); preview.setEditable(false); preview.setWrapText(false); preview.setPrefColumnCount(58); preview.setPrefRowCount(22);
            Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(salesTable.getScene().getWindow()); dialog.setTitle("Devoluciones de " + item.folio()); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE); dialog.getDialogPane().setContent(preview); dialog.showAndWait();
        });
    }

    private Optional<SaleListItem> selectedSale() {
        SaleListItem selected = salesTable.getSelectionModel().getSelectedItem();
        if (selected == null) { info("Selecciona una venta de la lista."); return Optional.empty(); }
        return Optional.of(selected);
    }

    private void showReceipt(SaleReceipt receipt, String title) {
        TextArea preview = new TextArea(ReceiptRenderer.asText(receipt,settings.ticketConfiguration())); preview.setEditable(false); preview.setWrapText(false); preview.setPrefColumnCount(54); preview.setPrefRowCount(25);
        Button print = new Button("Imprimir ticket"); print.getStyleClass().add("primary-button");
        Button export = new Button("Exportar ticket HTML"); export.getStyleClass().add("secondary-button");
        Label status = new Label(); status.getStyleClass().add("success-text");
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(salesTable.getScene().getWindow()); dialog.setTitle(title); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        export.setOnAction(event -> exportSaleTicket(receipt, dialog.getOwner(), status));
        print.setOnAction(event -> printReceipt(preview, dialog.getOwner(), status));
        dialog.getDialogPane().setContent(new VBox(9, preview, new HBox(8, print, export), status)); dialog.showAndWait();
    }

    private void printReceipt(TextArea preview, Window owner, Label status) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) { status.setText("No hay una impresora disponible; exporta el ticket HTML para imprimirlo desde el navegador."); return; }
        if (!job.showPrintDialog(owner)) return;
        String[] lines = preview.getText().split("\\R", -1);
        int rowsPerPage = Math.max(12, (int) (job.getJobSettings().getPageLayout().getPrintableHeight() / 16) - 2);
        boolean printed = true;
        for (int offset = 0; offset < lines.length; offset += rowsPerPage) {
            int end = Math.min(lines.length, offset + rowsPerPage);
            TextArea page = new TextArea(String.join("\n", java.util.Arrays.copyOfRange(lines, offset, end)));
            page.setEditable(false); page.setWrapText(false); page.setStyle("-fx-font-family: monospace; -fx-font-size: 10px;");
            page.setPrefColumnCount(48); page.setPrefRowCount(end - offset); page.setMaxWidth(420);
            if (!job.printPage(page)) { printed = false; break; }
        }
        if (printed) { job.endJob(); status.setText("Ticket enviado a la impresora."); }
        else { job.cancelJob(); error("No se pudo imprimir el ticket completo. Puedes exportarlo como HTML."); }
    }

    private void exportSaleTicket(SaleReceipt receipt, Window owner, Label status) {
        FileChooser chooser = new FileChooser(); chooser.setTitle("Guardar ticket para reimpresión"); chooser.setInitialFileName(receipt.folio() + ".html"); chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Ticket HTML imprimible", "*.html"));
        var file = chooser.showSaveDialog(owner); if (file == null) return;
        try { new TicketExportService(settings).exportHtml(receipt, file.toPath()); status.setText("Ticket guardado: " + file.getAbsolutePath()); }
        catch (Exception exception) { error("No se pudo exportar el ticket: " + exception.getMessage()); }
    }

    private record DraftLine(ReturnedSaleLine original, BigDecimal quantity, ReturnDisposition disposition, BigDecimal refund) { }

    private void openReturnDialog(SaleListItem sale) {
        List<ReturnedSaleLine> originals;
        try { originals = returns.returnableLines(sale.id()); }
        catch (RuntimeException exception) { error(exception.getMessage()); return; }
        if (originals.isEmpty()) { info("No se encontraron productos válidos para devolver."); return; }

        Dialog<ReturnReceipt> dialog = new Dialog<>(); dialog.initOwner(salesTable.getScene().getWindow()); dialog.setTitle("Devolución · " + sale.folio()); dialog.setHeaderText("Selecciona productos y define su condición de inventario");
        ButtonType submit = new ButtonType("Confirmar devolución", ButtonBar.ButtonData.OK_DONE); dialog.getDialogPane().getButtonTypes().addAll(submit, ButtonType.CANCEL);
        TableView<ReturnedSaleLine> available = new TableView<>(FXCollections.observableArrayList(originals)); available.setPrefHeight(205);
        TableColumn<ReturnedSaleLine, String> name = new TableColumn<>("Producto"); name.setPrefWidth(230); name.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().productName()));
        TableColumn<ReturnedSaleLine, String> sold = new TableColumn<>("Vendida"); sold.setPrefWidth(75); sold.setCellValueFactory(cell -> new SimpleStringProperty(qty(cell.getValue().soldQuantity())));
        TableColumn<ReturnedSaleLine, String> returned = new TableColumn<>("Devuelta"); returned.setPrefWidth(75); returned.setCellValueFactory(cell -> new SimpleStringProperty(qty(cell.getValue().previouslyReturned())));
        TableColumn<ReturnedSaleLine, String> balance = new TableColumn<>("Pendiente"); balance.setPrefWidth(80); balance.setCellValueFactory(cell -> new SimpleStringProperty(qty(cell.getValue().returnableQuantity())));
        available.getColumns().setAll(name, sold, returned, balance);
        TextField quantity = new TextField(); quantity.setPromptText("Cantidad"); quantity.setPrefWidth(100);
        ComboBox<ReturnDisposition> disposition = new ComboBox<>(FXCollections.observableArrayList(ReturnDisposition.values())); disposition.getSelectionModel().select(ReturnDisposition.RESTOCK); disposition.setPrefWidth(225);
        Button add = new Button("Agregar producto"); add.getStyleClass().add("secondary-button");
        TableView<DraftLine> draft = new TableView<>(); draft.setPrefHeight(135);
        TableColumn<DraftLine, String> draftName = new TableColumn<>("A devolver"); draftName.setPrefWidth(215); draftName.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().original().productName()));
        TableColumn<DraftLine, String> draftQty = new TableColumn<>("Cantidad"); draftQty.setPrefWidth(75); draftQty.setCellValueFactory(cell -> new SimpleStringProperty(qty(cell.getValue().quantity())));
        TableColumn<DraftLine, String> draftCondition = new TableColumn<>("Condición"); draftCondition.setPrefWidth(190); draftCondition.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().disposition().label()));
        TableColumn<DraftLine, String> draftAmount = new TableColumn<>("Importe"); draftAmount.setPrefWidth(100); draftAmount.setCellValueFactory(cell -> new SimpleStringProperty(money(cell.getValue().refund())));
        draft.getColumns().setAll(draftName, draftQty, draftCondition, draftAmount);
        Button remove = new Button("Quitar seleccionado"); remove.getStyleClass().add("danger-button");
        TextArea reason = new TextArea(); reason.setPromptText("Motivo de la devolución"); reason.setPrefRowCount(2); reason.setWrapText(true);
        ComboBox<RefundMethod> refundMethod = new ComboBox<>(FXCollections.observableArrayList(RefundMethod.values())); refundMethod.getSelectionModel().select(RefundMethod.CASH);
        Label status = new Label(); status.getStyleClass().add("error-text");
        add.setOnAction(event -> {
            ReturnedSaleLine line = available.getSelectionModel().getSelectedItem();
            if (line == null) { status.setText("Selecciona un producto vendido."); return; }
            try {
                BigDecimal amount = new BigDecimal(quantity.getText().trim().replace(',', '.'));
                if (amount.signum() <= 0 || amount.scale() > 4 || amount.compareTo(line.returnableQuantity()) > 0) throw new IllegalArgumentException("La cantidad debe ser positiva y no superar el saldo pendiente.");
                if (draft.getItems().stream().anyMatch(item -> item.original().saleLineId() == line.saleLineId())) throw new IllegalArgumentException("Ese producto ya está en la devolución.");
                BigDecimal refund = amount.compareTo(line.returnableQuantity()) == 0 ? line.remainingRefund()
                        : line.unitPrice().multiply(amount).setScale(2, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100).subtract(line.discountPercent())).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP).min(line.remainingRefund());
                draft.getItems().add(new DraftLine(line, amount, disposition.getValue(), refund)); status.setText(""); quantity.clear();
            } catch (RuntimeException exception) { status.setText(exception.getMessage()); }
        });
        remove.setOnAction(event -> { DraftLine line = draft.getSelectionModel().getSelectedItem(); if (line != null) draft.getItems().remove(line); });
        VBox content = new VBox(8, new Label("Productos de la venta"), available, new HBox(8, quantity, disposition, add), new Label("Devolución preparada"), draft, remove, new Label("Método de reembolso"), refundMethod, new Label("Motivo"), reason, status);
        content.setPrefWidth(670); dialog.getDialogPane().setContent(content);
        dialog.setResultConverter(button -> null);
        Button confirm = (Button) dialog.getDialogPane().lookupButton(submit);
        confirm.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            try {
                if (draft.getItems().isEmpty()) throw new IllegalArgumentException("Agrega al menos un producto a la devolución.");
                BigDecimal estimated = draft.getItems().stream().map(DraftLine::refund).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
                Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                        "Se registrarán " + draft.getItems().size() + " producto(s) por " + money(estimated) + ". Las unidades marcadas para descarte no aumentarán el inventario.",
                        ButtonType.CANCEL, ButtonType.OK);
                confirmation.initOwner(dialog.getDialogPane().getScene().getWindow());
                confirmation.setTitle("Confirmar devolución");
                confirmation.setHeaderText("La operación quedará asociada a " + sale.folio());
                if (confirmation.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
                List<ReturnLineRequest> requests = draft.getItems().stream().map(item -> new ReturnLineRequest(item.original().saleLineId(), item.quantity(), item.disposition())).toList();
                ReturnReceipt receipt = returns.process(sale.id(), reason.getText(), requests, refundMethod.getValue());
                dialog.setResult(receipt); dialog.close();
            } catch (RuntimeException exception) { status.setText(exception.getMessage()); }
        });
        Platform.runLater(available::requestFocus);
        dialog.showAndWait().ifPresent(receipt -> { showReturnReceipt(receipt); search(); });
    }

    private void showReturnReceipt(ReturnReceipt receipt) {
        TextArea preview = new TextArea(ReturnReceiptRenderer.asText(receipt)); preview.setEditable(false); preview.setWrapText(false); preview.setPrefColumnCount(55); preview.setPrefRowCount(22);
        Button export = new Button("Exportar comprobante HTML"); export.getStyleClass().add("primary-button"); Label status = new Label(); status.getStyleClass().add("success-text");
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(salesTable.getScene().getWindow()); dialog.setTitle("Devolución completada · " + receipt.folio()); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        export.setOnAction(event -> {
            FileChooser chooser = new FileChooser(); chooser.setTitle("Guardar comprobante de devolución"); chooser.setInitialFileName(receipt.folio() + ".html"); chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Comprobante HTML imprimible", "*.html"));
            var file = chooser.showSaveDialog(dialog.getOwner()); if (file == null) return;
            try { returnExport.exportHtml(receipt, file.toPath()); status.setText("Comprobante guardado: " + file.getAbsolutePath()); }
            catch (Exception exception) { error("No se pudo exportar el comprobante: " + exception.getMessage()); }
        });
        dialog.getDialogPane().setContent(new VBox(9, preview, new HBox(8, export, status))); dialog.showAndWait();
    }

    private PaymentMethod paymentMethod(String label) { return List.of(PaymentMethod.values()).stream().filter(method -> method.label().equals(label)).findFirst().orElseThrow(); }
    private String money(BigDecimal amount) { return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(amount.setScale(2, RoundingMode.HALF_UP)); }
    private String qty(BigDecimal amount) { return amount.stripTrailingZeros().toPlainString(); }
    private void info(String message) { Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK); if (salesTable.getScene() != null) alert.initOwner(salesTable.getScene().getWindow()); alert.showAndWait(); }
    private void error(String message) { Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK); if (salesTable.getScene() != null) alert.initOwner(salesTable.getScene().getWindow()); alert.setHeaderText("Historial y devoluciones"); alert.showAndWait(); }
}

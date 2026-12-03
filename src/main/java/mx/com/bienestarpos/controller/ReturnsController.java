package mx.com.bienestarpos.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import mx.com.bienestarpos.dao.impl.SqliteReturnDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteSettingsDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.service.PosAuthorizationService;
import mx.com.bienestarpos.service.ReturnReceiptExportService;
import mx.com.bienestarpos.service.ReturnService;
import mx.com.bienestarpos.service.SalesHistoryService;
import mx.com.bienestarpos.service.SettingsService;
import mx.com.bienestarpos.util.ReceiptRenderer;
import mx.com.bienestarpos.util.ReturnReceiptRenderer;
import mx.com.bienestarpos.util.SupervisorAuthorizationDialog;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Flujo dedicado a localizar ventas, registrar devoluciones y consultar su historial. */
public class ReturnsController {
    @FXML private TextField queryField;
    @FXML private DatePicker fromDate, toDate;
    @FXML private TableView<SaleListItem> salesTable;
    @FXML private TableColumn<SaleListItem, String> folioColumn, dateColumn, cashierColumn, paymentColumn, totalColumn, statusColumn;
    @FXML private Label saleCountLabel, feedbackLabel;
    @FXML private TableView<ReturnReceipt> returnsTable;
    @FXML private TableColumn<ReturnReceipt, String> returnFolioColumn, returnDateColumn, returnUserColumn, returnReasonColumn, returnTotalColumn;

    private final SalesHistoryService sales = new SalesHistoryService(new SqliteSaleDao());
    private final ReturnService returns = new ReturnService(new SqliteReturnDao());
    private final PosAuthorizationService authorizationService = new PosAuthorizationService();
    private final ReturnReceiptExportService exportService = new ReturnReceiptExportService();
    private final SettingsService settings = new SettingsService(new SqliteSettingsDao());
    private final DateTimeFormatter dateTime = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final NumberFormat money = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"));

    @FXML private void initialize() {
        mx.com.bienestarpos.service.AccessControlService.require(mx.com.bienestarpos.model.Permission.RETURNS);
        folioColumn.setCellValueFactory(c -> text(c.getValue().folio()));
        dateColumn.setCellValueFactory(c -> text(c.getValue().soldAt().format(dateTime)));
        cashierColumn.setCellValueFactory(c -> text(c.getValue().cashierName() + " · " + c.getValue().cashierUsername()));
        paymentColumn.setCellValueFactory(c -> text(c.getValue().paymentMethod().label()));
        totalColumn.setCellValueFactory(c -> text(money(c.getValue().total())));
        statusColumn.setCellValueFactory(c -> text(c.getValue().status()));
        returnFolioColumn.setCellValueFactory(c -> text(c.getValue().folio()));
        returnDateColumn.setCellValueFactory(c -> text(c.getValue().returnedAt().format(dateTime)));
        returnUserColumn.setCellValueFactory(c -> text(c.getValue().cashierName() + " · " + c.getValue().username()));
        returnReasonColumn.setCellValueFactory(c -> text(c.getValue().reason()));
        returnTotalColumn.setCellValueFactory(c -> text(money(c.getValue().totalRefund())));
        queryField.textProperty().addListener((o, old, value) -> search());
        salesTable.getSelectionModel().selectedItemProperty().addListener((o, old, value) -> loadReturnHistory());
        search();
    }

    @FXML private void search() {
        try {
            var rows = sales.search(new SaleSearchFilter(queryField.getText(), fromDate.getValue(), toDate.getValue(), null));
            salesTable.setItems(FXCollections.observableArrayList(rows));
            saleCountLabel.setText(rows.size() + (rows.size() == 1 ? " venta" : " ventas"));
            feedbackLabel.setText("Ventas completadas; el saldo disponible se valida al abrir el detalle.");
        } catch (RuntimeException exception) { showError(exception); }
    }

    @FXML private void clearFilters() { queryField.clear(); fromDate.setValue(null); toDate.setValue(null); search(); }

    @FXML private void loadReturnHistory() {
        SaleListItem sale = selectedSale(false);
        returnsTable.getItems().clear();
        if (sale == null) return;
        try { returnsTable.setItems(FXCollections.observableArrayList(returns.history(sale.id()))); }
        catch (RuntimeException exception) { showError(exception); }
    }

    @FXML private void showSaleDetails() {
        SaleListItem sale = selectedSale(true); if (sale == null) return;
        TextArea detail = new TextArea(ReceiptRenderer.asText(sales.details(sale.id()),settings.ticketConfiguration())); detail.setEditable(false); detail.setWrapText(false);
        showDialog("Productos vendidos · " + sale.folio(), detail);
    }

    @FXML private void showReturnDetails() {
        ReturnReceipt receipt = returnsTable.getSelectionModel().getSelectedItem();
        if (receipt == null) { info("Selecciona una devolución del historial."); return; }
        TextArea detail = new TextArea(ReturnReceiptRenderer.asText(receipt)); detail.setEditable(false); detail.setWrapText(false);
        Button export = new Button("Exportar comprobante HTML"); export.getStyleClass().add("primary-button");
        Label feedback = new Label(); feedback.getStyleClass().add("success-text");
        Dialog<Void> dialog = baseDialog("Devolución · " + receipt.folio());
        export.setOnAction(event -> export(receipt, dialog.getOwner(), feedback));
        dialog.getDialogPane().setContent(new VBox(8, detail, new HBox(8, export, feedback)));
        dialog.showAndWait();
    }

    @FXML private void startReturn() {
        SaleListItem sale = selectedSale(true); if (sale == null) return;
        List<ReturnedSaleLine> lines;
        try { lines = returns.returnableLines(sale.id()); }
        catch (RuntimeException exception) { showError(exception); return; }
        if (lines.isEmpty()) { info("Esta venta no tiene cantidades pendientes de devolución."); return; }
        createReturn(sale, lines);
    }

    private void createReturn(SaleListItem sale, List<ReturnedSaleLine> availableLines) {
        Dialog<ReturnReceipt> dialog = new Dialog<>(); dialog.initOwner(salesTable.getScene().getWindow());
        dialog.setTitle("Registrar devolución · " + sale.folio());
        dialog.setHeaderText("Selecciona artículos y cantidades pendientes; elige si regresan al inventario.");
        ButtonType confirm = new ButtonType("Confirmar devolución", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(confirm, ButtonType.CANCEL);

        TableView<ReturnedSaleLine> available = new TableView<>(FXCollections.observableArrayList(availableLines)); available.setPrefHeight(170);
        TableColumn<ReturnedSaleLine, String> product = column("Producto", 205, r -> r.productName());
        TableColumn<ReturnedSaleLine, String> sold = column("Vendida", 70, r -> quantity(r.soldQuantity()));
        TableColumn<ReturnedSaleLine, String> returned = column("Devuelta", 75, r -> quantity(r.previouslyReturned()));
        TableColumn<ReturnedSaleLine, String> balance = column("Pendiente", 75, r -> quantity(r.returnableQuantity()));
        available.getColumns().setAll(product, sold, returned, balance);

        TextField amount = new TextField(); amount.setPromptText("Cantidad"); amount.setPrefWidth(95);
        ComboBox<ReturnDisposition> disposition = new ComboBox<>(FXCollections.observableArrayList(ReturnDisposition.values())); disposition.getSelectionModel().select(ReturnDisposition.RESTOCK);
        Button add = new Button("Agregar"); add.getStyleClass().add("secondary-button");
        TableView<DraftLine> draft = new TableView<>(); draft.setPrefHeight(135);
        draft.getColumns().setAll(column("Producto", 195, d -> d.source().productName()),
                column("Cantidad", 75, d -> quantity(d.amount())),
                column("Disposición", 170, d -> d.disposition().label()),
                column("Reembolso", 95, d -> money(d.refund())));
        TextArea reason = new TextArea(); reason.setPromptText("Motivo (3 a 500 caracteres)"); reason.setPrefRowCount(2); reason.setWrapText(true);
        ComboBox<RefundMethod> refundMethod = new ComboBox<>(FXCollections.observableArrayList(RefundMethod.values())); refundMethod.getSelectionModel().select(RefundMethod.CASH);
        Label status = new Label(); status.getStyleClass().add("error-text");
        add.setOnAction(event -> addReturnLine(available, draft, amount, disposition, status));
        Button remove = new Button("Quitar seleccionado"); remove.getStyleClass().add("danger-button");
        remove.setOnAction(event -> { DraftLine selected = draft.getSelectionModel().getSelectedItem(); if (selected != null) draft.getItems().remove(selected); });
        VBox content = new VBox(8, new Label("Productos pendientes"), available,
                new HBox(8, amount, disposition, add), new Label("Devolución preparada"), draft, remove,
                new Label("Método de reembolso"), refundMethod, new Label("Motivo"), reason, status);
        content.setPrefWidth(690); dialog.getDialogPane().setContent(content);
        dialog.setResultConverter(button -> null);
        Button confirmButton = (Button) dialog.getDialogPane().lookupButton(confirm);
        confirmButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            try {
                if (draft.getItems().isEmpty()) throw new IllegalArgumentException("Agrega al menos un producto.");
                if (reason.getText() == null || reason.getText().trim().length() < 3) throw new IllegalArgumentException("Escribe el motivo de devolución (mínimo 3 caracteres).");
                BigDecimal total = draft.getItems().stream().map(DraftLine::refund).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                        "Se registrará un reembolso de " + money(total) + ". Los artículos descartados no aumentan existencias.", ButtonType.CANCEL, ButtonType.OK);
                alert.initOwner(dialog.getDialogPane().getScene().getWindow()); alert.setTitle("Confirmar operación"); alert.setHeaderText("Devolución asociada a " + sale.folio());
                if (alert.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;
                String authDetails = "venta=" + sale.folio() + "; reembolso=" + total.toPlainString() + "; metodo=" + refundMethod.getValue();
                if (SupervisorAuthorizationDialog.request(dialog.getDialogPane().getScene().getWindow(),
                        authorizationService, "PROCESS_RETURN", null, authDetails).isEmpty()) {
                    status.setText("Se requiere autorización de Encargado o Administrador para registrar la devolución.");
                    return;
                }
                List<ReturnLineRequest> requests = draft.getItems().stream().map(d -> new ReturnLineRequest(d.source().saleLineId(), d.amount(), d.disposition())).toList();
                ReturnReceipt receipt = returns.process(sale.id(), reason.getText(), requests, refundMethod.getValue());
                dialog.setResult(receipt); dialog.close();
            } catch (RuntimeException exception) { status.setText(exception.getMessage()); }
        });
        dialog.showAndWait().ifPresent(receipt -> {
            loadReturnHistory(); showReturnReceipt(receipt);
        });
    }

    private void addReturnLine(TableView<ReturnedSaleLine> available, TableView<DraftLine> draft, TextField amount,
                               ComboBox<ReturnDisposition> disposition, Label status) {
        ReturnedSaleLine line = available.getSelectionModel().getSelectedItem();
        if (line == null) { status.setText("Selecciona un producto vendido."); return; }
        try {
            BigDecimal value = new BigDecimal(amount.getText().trim().replace(',', '.'));
            if (value.signum() <= 0 || value.scale() > 4 || value.compareTo(line.returnableQuantity()) > 0)
                throw new IllegalArgumentException("La cantidad debe ser positiva y no superar el saldo pendiente.");
            if (draft.getItems().stream().anyMatch(d -> d.source().saleLineId() == line.saleLineId()))
                throw new IllegalArgumentException("Ese renglón ya está agregado.");
            BigDecimal refund = refundEstimate(line, value);
            draft.getItems().add(new DraftLine(line, value, disposition.getValue(), refund)); amount.clear(); status.setText("");
        } catch (RuntimeException exception) { status.setText(exception.getMessage()); }
    }

    private BigDecimal refundEstimate(ReturnedSaleLine line, BigDecimal amount) {
        if (amount.compareTo(line.returnableQuantity()) == 0) return line.remainingRefund();
        BigDecimal estimate = line.unitPrice().multiply(amount).setScale(2, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100).subtract(line.discountPercent()))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return estimate.min(line.remainingRefund());
    }

    private void showReturnReceipt(ReturnReceipt receipt) {
        TextArea preview = new TextArea(ReturnReceiptRenderer.asText(receipt)); preview.setEditable(false); preview.setWrapText(false);
        Button export = new Button("Exportar comprobante HTML"); export.getStyleClass().add("primary-button");
        Label status = new Label(); status.getStyleClass().add("success-text");
        Dialog<Void> dialog = baseDialog("Devolución registrada · " + receipt.folio());
        export.setOnAction(event -> export(receipt, dialog.getOwner(), status));
        dialog.getDialogPane().setContent(new VBox(8, preview, new HBox(8, export, status))); dialog.showAndWait();
    }

    private void export(ReturnReceipt receipt, javafx.stage.Window owner, Label status) {
        FileChooser chooser = new FileChooser(); chooser.setTitle("Guardar comprobante de devolución"); chooser.setInitialFileName(receipt.folio() + ".html");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Comprobante HTML imprimible", "*.html"));
        var file = chooser.showSaveDialog(owner); if (file == null) return;
        try { exportService.exportHtml(receipt, file.toPath()); status.setText("Comprobante guardado: " + file.getName()); }
        catch (RuntimeException | java.io.IOException exception) { showError(exception); }
    }

    private void showDialog(String title, TextArea content) { Dialog<Void> dialog = baseDialog(title); dialog.getDialogPane().setContent(content); dialog.showAndWait(); }
    private Dialog<Void> baseDialog(String title) {
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(salesTable.getScene().getWindow()); dialog.setTitle(title);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE); return dialog;
    }
    private SaleListItem selectedSale(boolean alertWhenEmpty) {
        SaleListItem sale = salesTable.getSelectionModel().getSelectedItem();
        if (sale == null && alertWhenEmpty) info("Selecciona una venta."); return sale;
    }
    private <T> TableColumn<T, String> column(String title, double width, java.util.function.Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(title); column.setPrefWidth(width);
        column.setCellValueFactory(c -> text(value.apply(c.getValue()))); return column;
    }
    private SimpleStringProperty text(String value) { return new SimpleStringProperty(value == null ? "" : value); }
    private String money(BigDecimal amount) { return money.format(amount.setScale(2, RoundingMode.HALF_UP)); }
    private String quantity(BigDecimal amount) { return amount.stripTrailingZeros().toPlainString(); }
    private void info(String message) { Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK); if (salesTable.getScene() != null) alert.initOwner(salesTable.getScene().getWindow()); alert.showAndWait(); }
    private void showError(Throwable exception) { feedbackLabel.setText(exception.getMessage()); Alert alert = new Alert(Alert.AlertType.ERROR, exception.getMessage(), ButtonType.OK); if (salesTable.getScene() != null) alert.initOwner(salesTable.getScene().getWindow()); alert.setHeaderText("Devoluciones"); alert.showAndWait(); }

    private record DraftLine(ReturnedSaleLine source, BigDecimal amount, ReturnDisposition disposition, BigDecimal refund) { }
}

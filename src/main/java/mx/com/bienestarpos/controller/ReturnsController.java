package mx.com.bienestarpos.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import mx.com.bienestarpos.dao.impl.SqliteReturnDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteSettingsDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.service.AccessControlService;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Flujo dedicado e intuitivo para localizar ventas, registrar devoluciones y consultar su historial. */
public class ReturnsController {
    @FXML private TabPane returnsTabs;
    @FXML private Tab historyTab;
    @FXML private TextField queryField;
    @FXML private DatePicker fromDate, toDate;
    @FXML private TableView<SaleListItem> salesTable;
    @FXML private TableColumn<SaleListItem, String> folioColumn, dateColumn, cashierColumn, paymentColumn, totalColumn, statusColumn;
    @FXML private Label saleCountLabel, feedbackLabel, returnsHeaderLabel, returnCountLabel;
    @FXML private Label previewTitleLabel, previewSubtitleLabel, previewReturnsInfo;
    @FXML private ListView<String> previewItemsList;
    @FXML private Button startReturnButton, viewTicketButton;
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
        AccessControlService.require(Permission.RETURNS);
        salesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        returnsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        folioColumn.setCellValueFactory(c -> text(c.getValue().folio()));
        folioColumn.setCellFactory(col -> boldTextCell());
        dateColumn.setCellValueFactory(c -> text(c.getValue().soldAt().format(dateTime)));
        cashierColumn.setCellValueFactory(c -> text(c.getValue().cashierName()));
        paymentColumn.setCellValueFactory(c -> text(c.getValue().paymentMethod().label()));
        paymentColumn.setCellFactory(col -> pillCell("dash-avg-chip"));
        totalColumn.setCellValueFactory(c -> text(money(c.getValue().total())));
        totalColumn.setCellFactory(col -> moneyRightCell());
        statusColumn.setCellValueFactory(c -> text("COMPLETED".equals(c.getValue().status()) ? "Completada" : c.getValue().status()));
        statusColumn.setCellFactory(col -> pillCell("dash-qty-pill"));

        returnFolioColumn.setCellValueFactory(c -> text(c.getValue().folio()));
        returnFolioColumn.setCellFactory(col -> boldTextCell());
        returnDateColumn.setCellValueFactory(c -> text(c.getValue().returnedAt().format(dateTime)));
        returnUserColumn.setCellValueFactory(c -> text(c.getValue().cashierName()));
        returnReasonColumn.setCellValueFactory(c -> text(c.getValue().reason()));
        returnTotalColumn.setCellValueFactory(c -> text(money(c.getValue().totalRefund())));
        returnTotalColumn.setCellFactory(col -> moneyRightCell());

        queryField.textProperty().addListener((o, old, value) -> search());
        salesTable.getSelectionModel().selectedItemProperty().addListener((o, old, value) -> updateSalePreview(value));
        salesTable.setOnMouseClicked(e -> { if (e.getClickCount() == 2 && selectedSale(false) != null) startReturn(); });
        returnsTable.setOnMouseClicked(e -> { if (e.getClickCount() == 2 && returnsTable.getSelectionModel().getSelectedItem() != null) showReturnDetails(); });
        search();
        loadReturnHistory();
        if (!salesTable.getItems().isEmpty()) {
            salesTable.getSelectionModel().selectFirst();
        }
    }

    private void updateSalePreview(SaleListItem sale) {
        if (sale == null) {
            previewTitleLabel.setText("Detalle de la venta");
            previewSubtitleLabel.setText("Selecciona una venta de la lista para ver sus productos.");
            previewItemsList.getItems().clear();
            previewReturnsInfo.setText("");
            startReturnButton.setDisable(true);
            viewTicketButton.setDisable(true);
            return;
        }
        previewTitleLabel.setText(sale.folio());
        previewSubtitleLabel.setText(sale.soldAt().format(dateTime) + " · " + sale.cashierName() + " · " + money(sale.total()));
        viewTicketButton.setDisable(false);
        try {
            var lines = returns.returnableLines(sale.id());
            var existing = returns.history(sale.id());
            List<String> rows = new ArrayList<>();
            boolean anyReturnable = false;
            for (ReturnedSaleLine l : lines) {
                boolean available = l.returnableQuantity().signum() > 0;
                if (available) anyReturnable = true;
                String statusText = available
                        ? "Disponible: " + quantity(l.returnableQuantity()) + " de " + quantity(l.soldQuantity())
                        : "Ya devuelto";
                rows.add(l.productName() + "\n   " + statusText + " · " + money(l.unitPrice()) + " c/u");
            }
            previewItemsList.setItems(FXCollections.observableArrayList(rows));
            startReturnButton.setDisable(!anyReturnable);
            previewReturnsInfo.setText(existing.isEmpty()
                    ? (anyReturnable ? "Lista para devolución parcial o total." : "Sin saldo pendiente.")
                    : "Esta venta ya tiene " + existing.size() + (existing.size() == 1 ? " devolución registrada." : " devoluciones registradas."));
        } catch (RuntimeException exception) {
            previewItemsList.getItems().clear();
            previewReturnsInfo.setText("No se pudo cargar el detalle: " + exception.getMessage());
            startReturnButton.setDisable(true);
        }
    }

    @FXML private void search() {
        try {
            var rows = sales.search(new SaleSearchFilter(queryField.getText(), fromDate.getValue(), toDate.getValue(), null));
            salesTable.setItems(FXCollections.observableArrayList(rows));
            saleCountLabel.setText(rows.size() + (rows.size() == 1 ? " venta" : " ventas"));
            feedbackLabel.setText("Haz doble clic en una venta o pulsa “Devolver productos”.");
        } catch (RuntimeException exception) { showError(exception); }
    }

    @FXML private void clearFilters() { queryField.clear(); fromDate.setValue(null); toDate.setValue(null); search(); }

    @FXML private void showAllReturns() {
        loadReturnHistory();
    }

    @FXML private void loadReturnHistory() {
        try {
            List<ReturnReceipt> list = returns.recentHistory();
            returnsHeaderLabel.setText("Historial de devoluciones");
            returnsTable.setItems(FXCollections.observableArrayList(list));
            returnCountLabel.setText(list.size() + (list.size() == 1 ? " devolución" : " devoluciones"));
            if (historyTab != null) {
                historyTab.setText("☰  Historial de Devoluciones (" + list.size() + ")");
            }
        } catch (RuntimeException exception) { showError(exception); }
    }

    private <T> TableCell<T, String> boldTextCell() {
        return new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                getStyleClass().removeAll("friendly-folio-cell");
                if (!empty) getStyleClass().add("friendly-folio-cell");
            }
        };
    }

    private <T> TableCell<T, String> moneyRightCell() {
        return new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setAlignment(Pos.CENTER_RIGHT);
                getStyleClass().removeAll("dash-sale-total-cell");
                if (!empty) getStyleClass().add("dash-sale-total-cell");
            }
        };
    }

    private <T> TableCell<T, String> pillCell(String styleClass) {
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

    @FXML private void showSaleDetails() {
        SaleListItem sale = selectedSale(true); if (sale == null) return;
        TextArea detail = new TextArea(ReceiptRenderer.asText(sales.details(sale.id()), settings.ticketConfiguration()));
        detail.setEditable(false); detail.setWrapText(false);
        showDialog("Ticket de venta · " + sale.folio(), detail);
    }

    @FXML private void showReturnDetails() {
        ReturnReceipt receipt = returnsTable.getSelectionModel().getSelectedItem();
        if (receipt == null) { info("Selecciona una devolución del historial."); return; }
        TextArea detail = new TextArea(ReturnReceiptRenderer.asText(receipt)); detail.setEditable(false); detail.setWrapText(false);
        Button export = new Button("Exportar comprobante HTML"); export.getStyleClass().add("pos-modal-primary");
        Label feedback = new Label(); feedback.getStyleClass().add("success-text");
        Dialog<Void> dialog = baseDialog("Comprobante de devolución · " + receipt.folio());
        export.setOnAction(event -> export(receipt, dialog.getOwner(), feedback));
        dialog.getDialogPane().setContent(new VBox(10, detail, new HBox(10, export, feedback)));
        dialog.showAndWait();
    }

    @FXML private void startReturn() {
        SaleListItem sale = selectedSale(true); if (sale == null) return;
        List<ReturnedSaleLine> lines;
        try { lines = returns.returnableLines(sale.id()); }
        catch (RuntimeException exception) { showError(exception); return; }
        if (lines.isEmpty()) { info("Esta venta ya fue devuelta en su totalidad."); return; }
        createReturnDialog(sale, lines);
    }

    private void createReturnDialog(SaleListItem sale, List<ReturnedSaleLine> availableLines) {
        Dialog<ReturnReceipt> dialog = new Dialog<>();
        dialog.initOwner(salesTable.getScene().getWindow());
        dialog.setTitle("Devolver productos · " + sale.folio());
        var css = getClass().getResource("/css/app.css");
        if (css != null) dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        dialog.getDialogPane().getStyleClass().add("pos-dialog-pane");

        ReturnReceipt[] completed = new ReturnReceipt[1];
        dialog.setResultConverter(btn -> completed[0]);

        // Encabezado
        Label icon = new Label("↩");
        icon.getStyleClass().add("pos-modal-icon");
        Label title = new Label("Devolver Productos");
        title.getStyleClass().add("pos-modal-title");
        Label folioBadge = new Label(sale.folio());
        folioBadge.getStyleClass().add("pos-badge");
        Button returnAllBtn = new Button("Devolver todo");
        returnAllBtn.getStyleClass().add("secondary-button");
        Button closeX = new Button("×");
        closeX.getStyleClass().add("pos-modal-close");
        closeX.setOnAction(e -> { completed[0] = null; dialog.setResult(null); dialog.close(); });
        HBox headerRow = new HBox(10, icon, title, folioBadge, spacer(), returnAllBtn, closeX);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        Label subtitle = new Label("Marca los artículos a devolver, ajusta la cantidad con − / + y elige si regresan al inventario.");
        subtitle.getStyleClass().add("pos-modal-subtitle");

        // Totales en vivo
        Label totalRefundCaption = new Label("TOTAL A REEMBOLSAR");
        totalRefundCaption.getStyleClass().add("pos-change-box-caption");
        Label totalRefundValue = new Label(money(BigDecimal.ZERO));
        totalRefundValue.getStyleClass().add("pos-change-box-value");
        Label selectedCountLabel = new Label("0 artículos seleccionados");
        selectedCountLabel.getStyleClass().add("pos-modal-subtitle");
        VBox refundBox = new VBox(4, totalRefundCaption, totalRefundValue, selectedCountLabel);
        refundBox.setAlignment(Pos.CENTER);
        refundBox.getStyleClass().add("pos-change-box");
        refundBox.setMinWidth(230);

        List<LineControl> controls = new ArrayList<>();
        Runnable updateTotals = () -> {
            BigDecimal sum = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            int count = 0;
            for (LineControl ctrl : controls) {
                BigDecimal lineRefund = ctrl.selectedRefund();
                if (lineRefund.signum() > 0) {
                    sum = sum.add(lineRefund);
                    count++;
                }
            }
            totalRefundValue.setText(money(sum));
            selectedCountLabel.setText(count + (count == 1 ? " artículo seleccionado" : " artículos seleccionados"));
        };

        VBox itemsBox = new VBox(8);
        for (ReturnedSaleLine line : availableLines) {
            LineControl ctrl = new LineControl(line, updateTotals);
            controls.add(ctrl);
            itemsBox.getChildren().add(ctrl.node);
        }

        returnAllBtn.setOnAction(e -> {
            for (LineControl ctrl : controls) ctrl.selectMax();
            updateTotals.run();
        });

        ScrollPane itemsScroll = new ScrollPane(itemsBox);
        itemsScroll.setFitToWidth(true);
        itemsScroll.setPrefViewportHeight(230);
        itemsScroll.getStyleClass().add("pos-catalog-scroll");

        // Método de reembolso (botones segmentados)
        ToggleGroup refundGroup = new ToggleGroup();
        ToggleButton cashBtn = methodToggle("💵  Efectivo", RefundMethod.CASH, refundGroup);
        ToggleButton cardBtn = methodToggle("💳  Tarjeta", RefundMethod.CARD, refundGroup);
        ToggleButton transferBtn = methodToggle("⇄  Transferencia", RefundMethod.TRANSFER, refundGroup);
        cashBtn.setSelected(true);
        refundGroup.selectedToggleProperty().addListener((o, oldT, newT) -> {
            if (newT == null && oldT != null) oldT.setSelected(true);
        });
        HBox methodRow = new HBox(8, cashBtn, cardBtn, transferBtn);

        // Motivo con chips rápidos
        TextField reasonField = new TextField();
        reasonField.setPromptText("Escribe o selecciona un motivo...");
        reasonField.getStyleClass().add("pos-auth-input");

        HBox quickReasons = new HBox(6);
        for (String quick : List.of("Producto dañado", "Error de cobro", "Cambio de opinión", "Caducado")) {
            Button chip = new Button(quick);
            chip.getStyleClass().add("pos-quick-amount");
            chip.setOnAction(e -> { reasonField.setText(quick); reasonField.positionCaret(quick.length()); });
            quickReasons.getChildren().add(chip);
        }

        Label authNote = new Label(AccessControlService.canAuthorizePosOverrides()
                ? "Tu cuenta puede confirmar esta devolución directamente."
                : "🔒 Al confirmar se solicitará autorización de un Encargado o Administrador.");
        authNote.getStyleClass().add("pos-modal-subtitle");
        authNote.setWrapText(true);

        VBox leftBottom = new VBox(8,
                sectionLabel("Método de reembolso"), methodRow,
                sectionLabel("Motivo de la devolución"), quickReasons, reasonField, authNote);
        HBox.setHgrow(leftBottom, Priority.ALWAYS);

        HBox bottomRow = new HBox(16, leftBottom, refundBox);
        bottomRow.setAlignment(Pos.CENTER_LEFT);

        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("error-text");
        errorLabel.setWrapText(true);

        VBox content = new VBox(12, headerRow, new Separator(), subtitle, itemsScroll, bottomRow, errorLabel);
        content.getStyleClass().add("pos-modal-container");
        content.setPrefWidth(760);

        ButtonType confirmType = new ButtonType("Confirmar Devolución", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, confirmType);
        Button cancelBtn = (Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelBtn.setText("Cancelar");
        cancelBtn.getStyleClass().add("pos-modal-cancel");
        Button confirmBtn = (Button) dialog.getDialogPane().lookupButton(confirmType);
        confirmBtn.getStyleClass().add("pos-modal-primary");
        dialog.getDialogPane().setContent(content);

        confirmBtn.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            errorLabel.setText("");
            try {
                List<ReturnLineRequest> requests = new ArrayList<>();
                BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                for (LineControl ctrl : controls) {
                    if (ctrl.isSelected()) {
                        BigDecimal qty = ctrl.parsedQuantity();
                        if (qty.signum() <= 0 || qty.compareTo(ctrl.source.returnableQuantity()) > 0) {
                            throw new IllegalArgumentException("Cantidad inválida para " + ctrl.source.productName() + ".");
                        }
                        requests.add(new ReturnLineRequest(ctrl.source.saleLineId(), qty, ctrl.disposition()));
                        total = total.add(ctrl.selectedRefund());
                    }
                }
                if (requests.isEmpty()) {
                    throw new IllegalArgumentException("Marca al menos un artículo para devolver.");
                }
                if (reasonField.getText() == null || reasonField.getText().trim().length() < 3) {
                    throw new IllegalArgumentException("Selecciona o escribe un motivo de devolución (mínimo 3 caracteres).");
                }
                RefundMethod method = (RefundMethod) refundGroup.getSelectedToggle().getUserData();

                Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION,
                        "Venta: " + sale.folio()
                                + "\nArtículos: " + requests.size()
                                + "\nReembolso (" + method.label() + "): " + money(total)
                                + "\n\n¿Confirmar esta devolución?",
                        ButtonType.CANCEL, ButtonType.OK);
                confirmAlert.initOwner(dialog.getDialogPane().getScene().getWindow());
                confirmAlert.setTitle("Confirmar devolución");
                if (confirmAlert.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;

                String authDetails = "venta=" + sale.folio() + "; reembolso=" + total.toPlainString() + "; metodo=" + method;
                if (SupervisorAuthorizationDialog.request(dialog.getDialogPane().getScene().getWindow(),
                        authorizationService, "PROCESS_RETURN", null, authDetails).isEmpty()) {
                    errorLabel.setText("Se requiere autorización de Encargado o Administrador para completar la devolución.");
                    return;
                }

                ReturnReceipt receipt = returns.process(sale.id(), reasonField.getText(), requests, method);
                completed[0] = receipt;
                dialog.setResult(receipt);
                dialog.close();
            } catch (RuntimeException exception) {
                errorLabel.setText(exception.getMessage() == null ? "No se pudo registrar la devolución." : exception.getMessage());
            }
        });

        dialog.showAndWait();
        if (completed[0] != null) {
            loadReturnHistory();
            updateSalePreview(selectedSale(false));
            showReturnReceipt(completed[0]);
        }
    }

    private class LineControl {
        final ReturnedSaleLine source;
        final CheckBox check = new CheckBox();
        final TextField qtyField = new TextField("0");
        final ComboBox<ReturnDisposition> dispositionBox = new ComboBox<>(FXCollections.observableArrayList(ReturnDisposition.values()));
        final Label refundLabel = new Label(money(BigDecimal.ZERO));
        final HBox node;

        LineControl(ReturnedSaleLine source, Runnable onChange) {
            this.source = source;
            dispositionBox.getSelectionModel().select(ReturnDisposition.RESTOCK);
            dispositionBox.setPrefWidth(195);

            Label name = new Label(source.productName());
            name.getStyleClass().add("pos-item-name");
            Label detail = new Label("Vendido: " + quantity(source.soldQuantity())
                    + " · Disponible: " + quantity(source.returnableQuantity())
                    + " · " + money(source.unitPrice()) + " c/u");
            detail.getStyleClass().add("pos-item-unit");
            VBox info = new VBox(2, name, detail);
            HBox.setHgrow(info, Priority.ALWAYS);

            Button minus = new Button("−");
            minus.getStyleClass().add("pos-line-action-button");
            qtyField.setPrefWidth(54);
            qtyField.setAlignment(Pos.CENTER);
            qtyField.getStyleClass().add("pos-auth-input");
            Button plus = new Button("+");
            plus.getStyleClass().add("pos-line-action-button");

            Runnable refreshRow = () -> {
                BigDecimal refund = selectedRefund();
                refundLabel.setText(money(refund));
                onChange.run();
            };

            check.selectedProperty().addListener((o, was, now) -> {
                if (now && parsedQuantity().signum() <= 0) {
                    BigDecimal initial = source.returnableQuantity().compareTo(BigDecimal.ONE) >= 0
                            ? BigDecimal.ONE : source.returnableQuantity();
                    qtyField.setText(quantity(initial));
                } else if (!now) {
                    qtyField.setText("0");
                }
                refreshRow.run();
            });

            plus.setOnAction(e -> {
                BigDecimal next = parsedQuantity().add(BigDecimal.ONE).min(source.returnableQuantity());
                qtyField.setText(quantity(next));
                if (next.signum() > 0 && !check.isSelected()) check.setSelected(true);
                refreshRow.run();
            });

            minus.setOnAction(e -> {
                BigDecimal next = parsedQuantity().subtract(BigDecimal.ONE).max(BigDecimal.ZERO);
                qtyField.setText(quantity(next));
                if (next.signum() <= 0 && check.isSelected()) check.setSelected(false);
                refreshRow.run();
            });

            qtyField.textProperty().addListener((o, a, b) -> {
                BigDecimal q = parsedQuantity();
                if (q.signum() > 0 && !check.isSelected()) check.setSelected(true);
                refreshRow.run();
            });

            refundLabel.getStyleClass().add("pos-item-total");
            refundLabel.setMinWidth(82);
            refundLabel.setAlignment(Pos.CENTER_RIGHT);

            HBox qtyBox = new HBox(4, minus, qtyField, plus);
            qtyBox.setAlignment(Pos.CENTER);

            node = new HBox(10, check, info, qtyBox, dispositionBox, refundLabel);
            node.setAlignment(Pos.CENTER_LEFT);
            node.getStyleClass().add("pos-action-tile");
        }

        void selectMax() {
            qtyField.setText(quantity(source.returnableQuantity()));
            check.setSelected(true);
        }

        boolean isSelected() { return check.isSelected() && parsedQuantity().signum() > 0; }
        ReturnDisposition disposition() { return dispositionBox.getValue(); }

        BigDecimal parsedQuantity() {
            try {
                BigDecimal v = new BigDecimal(qtyField.getText().trim().replace(',', '.'));
                return v.signum() < 0 ? BigDecimal.ZERO : v;
            } catch (RuntimeException ignored) {
                return BigDecimal.ZERO;
            }
        }

        BigDecimal selectedRefund() {
            if (!isSelected()) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal q = parsedQuantity().min(source.returnableQuantity());
            return refundEstimate(source, q);
        }
    }

    private ToggleButton methodToggle(String label, RefundMethod method, ToggleGroup group) {
        ToggleButton btn = new ToggleButton(label);
        btn.setToggleGroup(group);
        btn.setUserData(method);
        btn.getStyleClass().add("pos-method-toggle");
        return btn;
    }

    private Label sectionLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("form-label");
        return l;
    }

    private Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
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
        Button export = new Button("Exportar comprobante HTML"); export.getStyleClass().add("pos-modal-primary");
        Label status = new Label(); status.getStyleClass().add("success-text");
        Dialog<Void> dialog = baseDialog("Devolución registrada · " + receipt.folio());
        export.setOnAction(event -> export(receipt, dialog.getOwner(), status));
        dialog.getDialogPane().setContent(new VBox(10, preview, new HBox(10, export, status))); dialog.showAndWait();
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
    private SimpleStringProperty text(String value) { return new SimpleStringProperty(value == null ? "" : value); }
    private String money(BigDecimal amount) { return money.format(amount.setScale(2, RoundingMode.HALF_UP)); }
    private String quantity(BigDecimal amount) { return amount.stripTrailingZeros().toPlainString(); }
    private void info(String message) { Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK); if (salesTable.getScene() != null) alert.initOwner(salesTable.getScene().getWindow()); alert.showAndWait(); }
    private void showError(Throwable exception) { feedbackLabel.setText(exception.getMessage()); Alert alert = new Alert(Alert.AlertType.ERROR, exception.getMessage(), ButtonType.OK); if (salesTable.getScene() != null) alert.initOwner(salesTable.getScene().getWindow()); alert.setHeaderText("Devoluciones"); alert.showAndWait(); }
}

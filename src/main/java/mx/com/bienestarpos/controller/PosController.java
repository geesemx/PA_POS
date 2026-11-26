package mx.com.bienestarpos.controller;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteSettingsDao;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.PricedSaleLine;
import mx.com.bienestarpos.model.SaleCartLine;
import mx.com.bienestarpos.model.SaleLineRequest;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.model.ShoppingCart;
import mx.com.bienestarpos.service.ProductService;
import mx.com.bienestarpos.service.SaleService;
import mx.com.bienestarpos.service.TicketExportService;
import mx.com.bienestarpos.service.SettingsService;
import mx.com.bienestarpos.util.CurrentSession;
import mx.com.bienestarpos.util.ReceiptRenderer;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class PosController {
    @FXML private VBox posRoot;
    @FXML private TextField searchField;
    @FXML private TextField barcodeField;
    @FXML private TableView<Product> productTable;
    @FXML private TableColumn<Product, String> productCodeColumn;
    @FXML private TableColumn<Product, String> productNameColumn;
    @FXML private TableColumn<Product, String> productPriceColumn;
    @FXML private TableColumn<Product, String> productStockColumn;
    @FXML private TableView<SaleCartLine> cartTable;
    @FXML private TableColumn<SaleCartLine, String> cartCodeColumn;
    @FXML private TableColumn<SaleCartLine, String> cartNameColumn;
    @FXML private TableColumn<SaleCartLine, String> cartQuantityColumn;
    @FXML private TableColumn<SaleCartLine, String> cartUnitPriceColumn;
    @FXML private TableColumn<SaleCartLine, String> cartDiscountColumn;
    @FXML private TableColumn<SaleCartLine, String> cartTotalColumn;
    @FXML private Label scanFeedback;
    @FXML private Label lineCountLabel;
    @FXML private Label subtotalLabel;
    @FXML private Label discountLabel;
    @FXML private Label totalLabel;
    @FXML private Label cashierLabel;
    @FXML private Button finalizeButton;

    private final ProductService productService = new ProductService(new SqliteProductDao());
    private final SaleService saleService = new SaleService(new SqliteProductDao(), new SqliteSaleDao());
    private final SettingsService settingsService = new SettingsService(new SqliteSettingsDao());
    private final TicketExportService ticketExportService = new TicketExportService(settingsService);
    private final ShoppingCart cart = new ShoppingCart();
    private String idempotencyKey = SaleService.newIdempotencyKey();
    private boolean finalizing;

    @FXML private void initialize() {
        productCodeColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().internalCode()));
        productNameColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().name()));
        productPriceColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(money(c.getValue().salePrice())));
        productStockColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(quantity(c.getValue().stock()) + " " + c.getValue().unit()));
        cartCodeColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().product().internalCode()));
        cartNameColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().product().name()));
        cartQuantityColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(quantity(c.getValue().quantity())));
        cartUnitPriceColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(money(c.getValue().product().salePrice())));
        cartDiscountColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().discountPercent().signum() == 0 ? "—" : c.getValue().discountPercent().stripTrailingZeros().toPlainString() + "%"));
        cartTotalColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(money(c.getValue().total())));
        productTable.setRowFactory(table -> { TableRow<Product> row = new TableRow<>(); row.setOnMouseClicked(event -> { if (event.getClickCount() == 2 && !row.isEmpty()) addProduct(row.getItem()); }); return row; });
        cartTable.setRowFactory(table -> { TableRow<SaleCartLine> row = new TableRow<>(); row.setOnMouseClicked(event -> { if (event.getClickCount() == 2 && !row.isEmpty()) editQuantity(row.getItem()); }); return row; });
        searchField.textProperty().addListener((o,a,b) -> refreshProducts());
        CurrentSession.user().ifPresent(user -> cashierLabel.setText(user.displayName() + " · " + user.role()));
        posRoot.addEventFilter(KeyEvent.KEY_PRESSED, this::handleShortcut);
        Platform.runLater(() -> barcodeField.requestFocus());
        refreshProducts(); refreshCart();
    }

    @FXML private void refreshProducts() {
        try { productTable.getItems().setAll(productService.search(searchField.getText(), null, "name", true)); scanFeedback.setText(""); }
        catch (RuntimeException exception) { scanFeedback.setText(exception.getMessage()); }
    }

    @FXML private void scanBarcode() {
        String scanned = barcodeField.getText().trim();
        if (scanned.isEmpty()) return;
        try {
            Optional<Product> match = productService.search(scanned, null, "name", true).stream()
                    .filter(product -> product.barcode() != null && product.barcode().equalsIgnoreCase(scanned)).findFirst();
            if (match.isEmpty()) { scanFeedback.setText("No se encontró el código de barras “" + scanned + "”."); barcodeField.clear(); barcodeField.requestFocus(); return; }
            addProduct(match.get());
            scanFeedback.setText("Agregado: " + match.get().name());
        } catch (RuntimeException exception) { scanFeedback.setText(exception.getMessage()); }
        barcodeField.clear(); barcodeField.requestFocus();
    }

    @FXML private void addSelectedProduct() {
        Product selected = productTable.getSelectionModel().getSelectedItem();
        if (selected == null) { scanFeedback.setText("Selecciona un producto para agregarlo."); return; }
        addProduct(selected);
    }

    private void addProduct(Product product) {
        try { cart.add(product); refreshCart(); scanFeedback.setText("Agregado: " + product.name()); }
        catch (RuntimeException exception) { scanFeedback.setText(exception.getMessage()); }
    }

    @FXML private void editSelectedQuantity() { SaleCartLine selected = cartTable.getSelectionModel().getSelectedItem(); if (selected == null) { scanFeedback.setText("Selecciona una línea del carrito."); return; } editQuantity(selected); }
    private void editQuantity(SaleCartLine line) {
        TextInputDialog dialog = new TextInputDialog(line.quantity().stripTrailingZeros().toPlainString());
        dialog.initOwner(cartTable.getScene().getWindow()); dialog.setTitle("Cambiar cantidad"); dialog.setHeaderText(line.product().name()); dialog.setContentText("Cantidad:");
        dialog.showAndWait().ifPresent(value -> {
            try { cart.setQuantity(line.product().id(), new BigDecimal(value.trim().replace(',', '.'))); refreshCart(); scanFeedback.setText(""); }
            catch (RuntimeException exception) { showError(exception.getMessage()); }
        });
    }

    @FXML private void applyDiscount() {
        SaleCartLine selected = cartTable.getSelectionModel().getSelectedItem();
        if (selected == null) { scanFeedback.setText("Selecciona una línea para aplicar un descuento."); return; }
        TextInputDialog dialog = new TextInputDialog(selected.discountPercent().stripTrailingZeros().toPlainString());
        dialog.initOwner(cartTable.getScene().getWindow()); dialog.setTitle("Descuento de línea"); dialog.setHeaderText("Descuento para " + selected.product().name()); dialog.setContentText("Porcentaje (0–100):");
        dialog.showAndWait().ifPresent(value -> {
            try { cart.setDiscountPercent(selected.product().id(), new BigDecimal(value.trim().replace(',', '.'))); refreshCart(); }
            catch (RuntimeException exception) { showError(exception.getMessage()); }
        });
    }

    @FXML private void removeSelected() {
        SaleCartLine selected = cartTable.getSelectionModel().getSelectedItem();
        if (selected == null) { scanFeedback.setText("Selecciona una línea para eliminarla."); return; }
        cart.remove(selected.product().id()); refreshCart();
    }

    @FXML private void cancelSale() {
        if (cart.isEmpty()) { searchField.clear(); barcodeField.clear(); scanFeedback.setText("Venta cancelada."); barcodeField.requestFocus(); return; }
        boolean accepted = !settingsService.salesPreferences().confirmBeforeCancel() || confirmAction("Se quitarán todos los artículos del carrito. No se registrará ninguna venta.", "Cancelar venta", "¿Cancelar la operación actual?");
        if (accepted) {
            cart.clear(); idempotencyKey = SaleService.newIdempotencyKey(); refreshCart(); searchField.clear(); barcodeField.clear(); barcodeField.requestFocus(); scanFeedback.setText("Venta cancelada.");
        }
    }

    @FXML private void finalizeSale() {
        if (finalizing) return;
        if (cart.isEmpty()) { showError("Agrega productos antes de finalizar la venta."); return; }
        if (CurrentSession.user().isEmpty()) { showError("Inicia sesión antes de cobrar."); return; }
        if (settingsService.salesPreferences().confirmBeforeSale() && !confirmAction("Total de la venta: "+money(cart.total()), "Confirmar venta", "¿Continuar al cobro?") ) return;
        finalizing = true; finalizeButton.setDisable(true);
        try {
            Optional<SaleReceipt> receipt = collectCashPayment();
            receipt.ifPresent(this::completeUiAfterSale);
        } finally { finalizing = false; finalizeButton.setDisable(cart.isEmpty()); }
    }

    private Optional<SaleReceipt> collectCashPayment() {
        Dialog<SaleReceipt> dialog = new Dialog<>(); dialog.initOwner(cartTable.getScene().getWindow()); dialog.setTitle("Cobrar en efectivo"); dialog.setHeaderText("Confirma el total y el efectivo recibido");
        ButtonType chargeType = new ButtonType("Cobrar y finalizar · F4", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(chargeType, ButtonType.CANCEL);
        TextField cashField = new TextField(); cashField.setPromptText("Efectivo recibido");
        Label totalValue = new Label(money(cart.total())); totalValue.getStyleClass().add("payment-total");
        Label changeValue = new Label("—"); changeValue.getStyleClass().add("change-value");
        Label error = new Label(); error.getStyleClass().add("error-text");
        VBox form = new VBox(9, fieldLabel("Forma de pago"), new Label("Efectivo"), fieldLabel("Total a cobrar"), totalValue,
                fieldLabel("Efectivo recibido"), cashField, fieldLabel("Cambio"), changeValue, error);
        form.getStyleClass().add("payment-form"); dialog.getDialogPane().setContent(form); dialog.getDialogPane().setPrefWidth(430);
        Runnable updateChange = () -> {
            try { BigDecimal cash = new BigDecimal(cashField.getText().trim().replace(',', '.')); BigDecimal change = cash.subtract(cart.total()); changeValue.setText(change.signum() < 0 ? "Faltan " + money(change.abs()) : money(change)); }
            catch (RuntimeException exception) { changeValue.setText("—"); }
        };
        cashField.textProperty().addListener((o,a,b) -> updateChange.run()); updateChange.run();
        Button charge = (Button) dialog.getDialogPane().lookupButton(chargeType);
        dialog.getDialogPane().addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.F4) { charge.fire(); event.consume(); }
        });
        charge.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            try {
                BigDecimal amount = new BigDecimal(cashField.getText().trim().replace(',', '.'));
                List<SaleLineRequest> request = cart.lines().stream().map(line -> new SaleLineRequest(line.product().id(), line.quantity(), line.discountPercent())).toList();
                SaleReceipt result = saleService.checkoutCashFromSession(request, amount, idempotencyKey);
                dialog.setResult(result); dialog.close();
            } catch (NumberFormatException exception) { error.setText("Ingresa un importe de efectivo válido."); }
            catch (RuntimeException exception) { error.setText(exception.getMessage()); }
        });
        Platform.runLater(cashField::requestFocus);
        return dialog.showAndWait();
    }

    private void completeUiAfterSale(SaleReceipt receipt) {
        cart.clear(); idempotencyKey = SaleService.newIdempotencyKey(); refreshCart(); refreshProducts();
        showReceipt(receipt);
        barcodeField.requestFocus();
    }

    private void showReceipt(SaleReceipt receipt) {
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(cartTable.getScene().getWindow()); dialog.setTitle("Ticket de venta"); dialog.setHeaderText("Venta completada · " + receipt.folio()); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        Label logo = new Label("B"); logo.getStyleClass().add("receipt-logo");
        var ticket=settingsService.ticketConfiguration();
        Label business = new Label(ticket.businessName()); business.getStyleClass().add("receipt-business");
        TextArea preview = new TextArea(ReceiptRenderer.asText(receipt,ticket)); preview.setEditable(false); preview.setWrapText(false); preview.getStyleClass().add("receipt-preview"); preview.setPrefColumnCount(46); preview.setPrefRowCount(26);
        Button export = new Button("Exportar ticket imprimible (HTML)"); export.getStyleClass().add("primary-button");
        Label feedback = new Label(); feedback.getStyleClass().add("success-text");
        export.setOnAction(event -> exportReceipt(receipt, dialog.getOwner(), feedback));
        VBox content = new VBox(9, new HBox(9, logo, business), preview, export, feedback); content.getStyleClass().add("receipt-dialog");
        dialog.getDialogPane().setContent(content); dialog.getDialogPane().setPrefWidth(500); dialog.showAndWait();
    }

    private void exportReceipt(SaleReceipt receipt, Window owner, Label feedback) {
        FileChooser chooser = new FileChooser(); chooser.setTitle("Guardar ticket imprimible"); chooser.setInitialFileName(receipt.folio() + ".html"); chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Ticket HTML imprimible", "*.html"));
        var file = chooser.showSaveDialog(owner);
        if (file == null) return;
        try { ticketExportService.exportHtml(receipt, file.toPath()); feedback.setText("Ticket guardado: " + file.getAbsolutePath()); }
        catch (Exception exception) { showError("No se pudo exportar el ticket: " + exception.getMessage()); }
    }

    private void refreshCart() {
        cartTable.getItems().setAll(cart.lines());
        lineCountLabel.setText(cart.lines().size() + (cart.lines().size() == 1 ? " línea" : " líneas"));
        subtotalLabel.setText(money(cart.subtotal())); discountLabel.setText("−" + money(cart.discountTotal())); totalLabel.setText(money(cart.total()));
        finalizeButton.setDisable(cart.isEmpty() || finalizing);
    }

    private boolean confirmAction(String message,String title,String header) {
        Alert confirm=new Alert(Alert.AlertType.CONFIRMATION,message,ButtonType.CANCEL,ButtonType.OK); confirm.initOwner(cartTable.getScene().getWindow()); confirm.setTitle(title); confirm.setHeaderText(header); return confirm.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    private void handleShortcut(KeyEvent event) {
        if (event.getCode() == KeyCode.F2) { searchField.requestFocus(); searchField.selectAll(); event.consume(); }
        else if (event.getCode() == KeyCode.F4) { finalizeSale(); event.consume(); }
        else if (event.getCode() == KeyCode.DELETE && cartTable.isFocused()) { removeSelected(); event.consume(); }
        else if (event.getCode() == KeyCode.ESCAPE) { cancelSale(); event.consume(); }
    }

    private void showError(String message) { Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK); if (cartTable.getScene() != null) alert.initOwner(cartTable.getScene().getWindow()); alert.setHeaderText("Punto de venta"); alert.showAndWait(); }
    private Label fieldLabel(String text) { Label label = new Label(text); label.getStyleClass().add("form-label"); return label; }
    private String money(BigDecimal amount) { return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(amount.setScale(2, java.math.RoundingMode.HALF_UP)); }
    private String quantity(BigDecimal amount) { return amount.stripTrailingZeros().toPlainString(); }
}

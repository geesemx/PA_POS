package mx.com.bienestarpos.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import mx.com.bienestarpos.dao.impl.SqliteInventoryDao;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;
import mx.com.bienestarpos.model.InventoryItem;
import mx.com.bienestarpos.model.InventoryMovement;
import mx.com.bienestarpos.model.MovementType;
import mx.com.bienestarpos.service.InventoryService;
import mx.com.bienestarpos.service.ProductService;
import mx.com.bienestarpos.util.CurrentSession;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class InventoryController {
    @FXML private Label activeProductsValue;
    @FXML private Label availableValue;
    @FXML private Label lowStockValue;
    @FXML private Label outOfStockValue;
    @FXML private TextField stockSearchField;
    @FXML private ComboBox<InventoryItem.StockStatus> stockStatusFilter;
    @FXML private TableView<InventoryItem> stockTable;
    @FXML private TableColumn<InventoryItem, String> stockCodeColumn;
    @FXML private TableColumn<InventoryItem, String> stockNameColumn;
    @FXML private TableColumn<InventoryItem, String> stockCategoryColumn;
    @FXML private TableColumn<InventoryItem, String> stockAmountColumn;
    @FXML private TableColumn<InventoryItem, String> minimumColumn;
    @FXML private TableColumn<InventoryItem, String> stockStateColumn;
    @FXML private Label stockMessage;
    @FXML private TextField historySearchField;
    @FXML private ComboBox<MovementType> movementTypeFilter;
    @FXML private TableView<InventoryMovement> movementTable;
    @FXML private TableColumn<InventoryMovement, String> movementDateColumn;
    @FXML private TableColumn<InventoryMovement, String> movementProductColumn;
    @FXML private TableColumn<InventoryMovement, String> movementTypeColumn;
    @FXML private TableColumn<InventoryMovement, String> movementQuantityColumn;
    @FXML private TableColumn<InventoryMovement, String> movementPreviousColumn;
    @FXML private TableColumn<InventoryMovement, String> movementNewColumn;
    @FXML private TableColumn<InventoryMovement, String> movementUserColumn;
    @FXML private Label historyMessage;

    private final InventoryService inventory = new InventoryService(new SqliteInventoryDao());
    private final ProductService products = new ProductService(new SqliteProductDao());
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-MX"));

    @FXML private void initialize() {
        mx.com.bienestarpos.service.AccessControlService.require(mx.com.bienestarpos.model.Permission.INVENTORY_READ);
        stockCodeColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().internalCode()));
        stockNameColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().name()));
        stockCategoryColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().categoryName() + (c.getValue().subcategoryName() == null ? "" : " / " + c.getValue().subcategoryName())));
        stockAmountColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(quantity(c.getValue().stock()) + " " + c.getValue().unit()));
        minimumColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(quantity(c.getValue().minimumStock()) + " " + c.getValue().unit()));
        stockStateColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().status().label()));
        stockStateColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty); setText(empty ? null : item); getStyleClass().removeAll("stock-warning", "stock-out", "stock-ok");
                if (!empty) getStyleClass().add("Agotado".equals(item) ? "stock-out" : "Bajo stock".equals(item) ? "stock-warning" : "stock-ok");
            }
        });
        movementDateColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().occurredAt().format(DATE_FORMAT)));
        movementProductColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().productName()));
        movementTypeColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().type().label()));
        movementQuantityColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(quantity(c.getValue().quantity())));
        movementPreviousColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(quantity(c.getValue().previousStock())));
        movementNewColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(quantity(c.getValue().newStock())));
        movementUserColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().displayName()));

        stockStatusFilter.setItems(FXCollections.observableArrayList(InventoryItem.StockStatus.values()));
        stockStatusFilter.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(InventoryItem.StockStatus value) { return value == null ? "Todos los estados" : value.label(); }
            @Override public InventoryItem.StockStatus fromString(String value) { return null; }
        });
        stockStatusFilter.getItems().add(0, null);
        stockStatusFilter.getSelectionModel().selectFirst();
        movementTypeFilter.setItems(FXCollections.observableArrayList(MovementType.values()));
        movementTypeFilter.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(MovementType value) { return value == null ? "Todos los movimientos" : value.label(); }
            @Override public MovementType fromString(String value) { return null; }
        });
        movementTypeFilter.getItems().add(0, null);
        movementTypeFilter.getSelectionModel().selectFirst();
        stockSearchField.textProperty().addListener((o,a,b) -> refreshStock());
        stockStatusFilter.valueProperty().addListener((o,a,b) -> refreshStock());
        historySearchField.textProperty().addListener((o,a,b) -> refreshHistory());
        movementTypeFilter.valueProperty().addListener((o,a,b) -> refreshHistory());
        movementTable.setRowFactory(table -> { TableRow<InventoryMovement> row = new TableRow<>(); row.setOnMouseClicked(event -> { if (event.getClickCount() == 2 && !row.isEmpty()) showDetails(row.getItem()); }); return row; });
        refreshStock(); refreshHistory();
    }

    @FXML private void refreshStock() {
        try {
            List<InventoryItem> all = inventory.stock("", null);
            stockTable.getItems().setAll(inventory.stock(stockSearchField.getText(), stockStatusFilter.getValue()));
            activeProductsValue.setText(Integer.toString(all.size()));
            availableValue.setText(Long.toString(all.stream().filter(i -> i.status() == InventoryItem.StockStatus.AVAILABLE).count()));
            lowStockValue.setText(Long.toString(all.stream().filter(i -> i.status() == InventoryItem.StockStatus.LOW_STOCK).count()));
            outOfStockValue.setText(Long.toString(all.stream().filter(i -> i.status() == InventoryItem.StockStatus.OUT_OF_STOCK).count()));
            stockMessage.setText("");
        } catch (RuntimeException exception) { stockMessage.setText(exception.getMessage()); }
    }

    @FXML private void refreshHistory() {
        try { movementTable.getItems().setAll(inventory.movements(historySearchField.getText(), movementTypeFilter.getValue())); historyMessage.setText(""); }
        catch (RuntimeException exception) { historyMessage.setText(exception.getMessage()); }
    }

    @FXML private void registerEntry() { showMovementForm(MovementType.ENTRY); }
    @FXML private void registerExit() { showMovementForm(MovementType.EXIT); }
    @FXML private void registerIncrease() { showMovementForm(MovementType.ADJUSTMENT_INCREASE); }
    @FXML private void registerDecrease() { showMovementForm(MovementType.ADJUSTMENT_DECREASE); }

    private void showMovementForm(MovementType type) {
        if (CurrentSession.user().isEmpty()) { showError("Inicia sesión para registrar movimientos con un usuario responsable."); return; }
        List<InventoryItem> items = inventory.stock("", null);
        if (items.isEmpty()) { showError("No hay productos activos. Registra productos antes de mover existencias."); return; }
        Dialog<InventoryMovement> dialog = new Dialog<>(); dialog.initOwner(stockTable.getScene().getWindow()); dialog.setTitle(type.label()); dialog.setHeaderText("Registra el movimiento de inventario");
        ButtonType applyType = new ButtonType("Registrar movimiento", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(applyType, ButtonType.CANCEL);
        ComboBox<InventoryItem> productBox = new ComboBox<>(FXCollections.observableArrayList(items)); productBox.setMaxWidth(Double.MAX_VALUE); productBox.setPromptText("Selecciona producto");
        productBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(InventoryItem item) { return item == null ? "" : item.internalCode() + " — " + item.name() + " (" + quantity(item.stock()) + " " + item.unit() + ")"; }
            @Override public InventoryItem fromString(String value) { return null; }
        });
        InventoryItem selected = stockTable.getSelectionModel().getSelectedItem();
        if (selected != null) productBox.getItems().stream().filter(item -> item.productId() == selected.productId()).findFirst().ifPresent(productBox::setValue);
        TextField quantityField = new TextField(); quantityField.setPromptText("Cantidad mayor que cero");
        TextArea reasonField = new TextArea(); reasonField.setPromptText("Motivo del movimiento"); reasonField.setPrefRowCount(2); reasonField.setWrapText(true);
        TextField referenceField = new TextField(); referenceField.setPromptText("Referencia opcional (folio, documento)");
        Label validation = new Label(); validation.getStyleClass().add("error-text");
        VBox form = new VBox(8, fieldLabel("Producto *"), productBox, fieldLabel("Tipo"), new Label(type.label()), fieldLabel("Cantidad *"), quantityField, fieldLabel("Motivo *"), reasonField, fieldLabel("Referencia"), referenceField, validation);
        form.getStyleClass().add("movement-form"); dialog.getDialogPane().setContent(form); dialog.getDialogPane().setPrefWidth(500);
        Button applyButton = (Button) dialog.getDialogPane().lookupButton(applyType);
        applyButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            try {
                if (productBox.getValue() == null) throw new IllegalArgumentException("Selecciona un producto.");
                BigDecimal quantity = new BigDecimal(quantityField.getText().trim().replace(',', '.'));
                InventoryMovement saved = inventory.applyFromSession(productBox.getValue().productId(), type, quantity, reasonField.getText(), referenceField.getText());
                dialog.setResult(saved); dialog.close(); refreshStock(); refreshHistory();
            } catch (NumberFormatException exception) { validation.setText("Ingresa una cantidad numérica válida."); }
            catch (RuntimeException exception) { validation.setText(exception.getMessage()); }
        });
        dialog.showAndWait();
    }

    @FXML private void showMovementDetails() {
        InventoryMovement movement = movementTable.getSelectionModel().getSelectedItem();
        if (movement == null) { showError("Selecciona un movimiento para consultar sus detalles."); return; }
        showDetails(movement);
    }

    private void showDetails(InventoryMovement movement) {
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(movementTable.getScene().getWindow()); dialog.setTitle("Detalle del movimiento"); dialog.setHeaderText(movement.type().label()); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox details = new VBox(9, detailLine("Producto", movement.productName()), detailLine("Código", movement.productCode()), detailLine("Tipo", movement.type().label()), detailLine("Cantidad", quantity(movement.quantity())), detailLine("Existencia anterior", quantity(movement.previousStock())), detailLine("Existencia posterior", quantity(movement.newStock())), detailLine("Fecha", movement.occurredAt().format(DATE_FORMAT)), detailLine("Responsable", movement.displayName() + " (" + movement.username() + ")"), detailLine("Motivo", movement.reason()), detailLine("Referencia", movement.reference().isBlank() ? "—" : movement.reference()));
        details.getStyleClass().add("detail-content"); dialog.getDialogPane().setContent(details); dialog.getDialogPane().setPrefWidth(460); dialog.showAndWait();
    }

    private HBox detailLine(String key, String value) { Label k = fieldLabel(key); k.setMinWidth(130); Label v = new Label(value); v.getStyleClass().add("detail-value"); v.setWrapText(true); return new HBox(9, k, v); }
    private Label fieldLabel(String text) { Label label = new Label(text); label.getStyleClass().add("form-label"); return label; }
    private String quantity(BigDecimal value) { return value.stripTrailingZeros().toPlainString(); }
    private void showError(String message) { Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK); if (stockTable.getScene() != null) alert.initOwner(stockTable.getScene().getWindow()); alert.setHeaderText("Inventario"); alert.showAndWait(); }
}

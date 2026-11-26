package mx.com.bienestarpos.controller;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.exception.GlobalExceptionHandler;
import mx.com.bienestarpos.exception.ProductValidationException;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.Subcategory;
import mx.com.bienestarpos.service.ProductService;
import mx.com.bienestarpos.util.ProductImageStorage;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ProductCatalogController {
    @FXML private TextField searchField;
    @FXML private ComboBox<Category> categoryFilter;
    @FXML private ComboBox<String> sortFilter;
    @FXML private TableView<Product> productsTable;
    @FXML private TableColumn<Product, String> codeColumn;
    @FXML private TableColumn<Product, String> nameColumn;
    @FXML private TableColumn<Product, String> categoryColumn;
    @FXML private TableColumn<Product, BigDecimal> priceColumn;
    @FXML private TableColumn<Product, BigDecimal> stockColumn;
    @FXML private TableColumn<Product, String> statusColumn;
    @FXML private Label resultCount;
    @FXML private Label errorLabel;
    @FXML private javafx.scene.control.Button newProductButton, editButton, deactivateButton, categoriesButton;

    private final ProductService service = new ProductService(new SqliteProductDao());
    private final ProductImageStorage imageStorage = new ProductImageStorage();
    private final ScheduledExecutorService searchExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "product-search"); thread.setDaemon(true); return thread;
    });
    private volatile long searchGeneration;

    @FXML private void initialize() {
        boolean canManage = mx.com.bienestarpos.service.AccessControlService.allows(mx.com.bienestarpos.model.Permission.PRODUCT_WRITE);
        newProductButton.setDisable(!canManage); editButton.setDisable(!canManage); deactivateButton.setDisable(!canManage);
        categoriesButton.setDisable(!mx.com.bienestarpos.service.AccessControlService.allows(mx.com.bienestarpos.model.Permission.CATEGORY_WRITE));
        codeColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().internalCode()));
        nameColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().name()));
        categoryColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().categoryName()
                + (cell.getValue().subcategoryName() == null ? "" : " / " + cell.getValue().subcategoryName())));
        priceColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().salePrice()));
        priceColumn.setCellFactory(column -> new TableCell<>() { @Override protected void updateItem(BigDecimal item, boolean empty) { super.updateItem(item, empty); setText(empty || item == null ? "" : money(item)); } });
        stockColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue().stock()));
        statusColumn.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(stockStatus(cell.getValue())));
        statusColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) { super.updateItem(item, empty); setText(empty ? null : item); getStyleClass().removeAll("stock-warning", "stock-out", "stock-ok"); if (!empty) getStyleClass().add("Agotado".equals(item) ? "stock-out" : "Bajo stock".equals(item) ? "stock-warning" : "stock-ok"); }
        });
        sortFilter.setItems(FXCollections.observableArrayList("Nombre A–Z", "Nombre Z–A", "Código", "Precio menor", "Existencias"));
        sortFilter.getSelectionModel().selectFirst();
        categoryFilter.setItems(FXCollections.observableArrayList(service.categories()));
        categoryFilter.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Category category) { return category == null ? "Todas las categorías" : category.name(); }
            @Override public Category fromString(String value) { return null; }
        });
        categoryFilter.getItems().add(0, null);
        categoryFilter.getSelectionModel().selectFirst();
        categoryFilter.valueProperty().addListener((obs, oldValue, value) -> reload());
        sortFilter.valueProperty().addListener((obs, oldValue, value) -> reload());
        searchField.textProperty().addListener((obs, oldValue, value) -> scheduleSearch());
        productsTable.setRowFactory(table -> {
            TableRow<Product> row = new TableRow<>();
            row.setOnMouseClicked(event -> { if (event.getClickCount() == 2 && !row.isEmpty()) showDetails(row.getItem()); });
            return row;
        });
        reload();
    }

    @FXML private void newProduct() { if (!mx.com.bienestarpos.service.AccessControlService.allows(mx.com.bienestarpos.model.Permission.PRODUCT_WRITE)) { showError("No tienes permiso para crear productos."); return; } showProductForm(null); }
    @FXML private void editSelected() { if (!mx.com.bienestarpos.service.AccessControlService.allows(mx.com.bienestarpos.model.Permission.PRODUCT_WRITE)) { showError("No tienes permiso para editar productos."); return; } Product p = productsTable.getSelectionModel().getSelectedItem(); if (p == null) showMessage("Selecciona un producto para editar."); else showProductForm(p); }
    @FXML private void detailsSelected() { Product p = productsTable.getSelectionModel().getSelectedItem(); if (p == null) showMessage("Selecciona un producto para consultar sus detalles."); else showDetails(p); }

    @FXML private void deactivateSelected() {
        if (!mx.com.bienestarpos.service.AccessControlService.allows(mx.com.bienestarpos.model.Permission.PRODUCT_WRITE)) { showError("No tienes permiso para dar de baja productos."); return; }
        Product product = productsTable.getSelectionModel().getSelectedItem();
        if (product == null) { showMessage("Selecciona un producto para darlo de baja."); return; }
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION, "Se ocultará “" + product.name() + "” del catálogo. No se borrará físicamente.", ButtonType.CANCEL, ButtonType.OK);
        confirmation.setTitle("Baja lógica"); confirmation.setHeaderText("¿Dar de baja este producto?"); confirmation.initOwner(productsTable.getScene().getWindow());
        if (confirmation.showAndWait().filter(ButtonType.OK::equals).isPresent()) runAction(() -> { service.deactivate(product.id()); reload(); });
    }

    @FXML private void manageCategories() { if (!mx.com.bienestarpos.service.AccessControlService.allows(mx.com.bienestarpos.model.Permission.CATEGORY_WRITE)) { showError("No tienes permiso para administrar categorías."); return; } showCategoryManager(); }

    private void showProductForm(Product current) {
        Dialog<Product> dialog = new Dialog<>();
        dialog.initOwner(productsTable.getScene().getWindow());
        dialog.setTitle(current == null ? "Nuevo producto" : "Editar producto");
        dialog.setHeaderText(current == null ? "Registra un producto en el catálogo" : "Actualiza la información del producto");
        ButtonType saveType = new ButtonType(current == null ? "Registrar" : "Guardar cambios", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);

        TextField code = field(current == null ? "Código interno" : current.internalCode());
        TextField barcode = field(current == null ? "Opcional" : value(current.barcode()));
        TextField name = field(current == null ? "Nombre del producto" : current.name());
        TextArea description = new TextArea(current == null ? "" : value(current.description())); description.setPromptText("Descripción"); description.setPrefRowCount(2); description.setWrapText(true);
        ComboBox<Category> category = new ComboBox<>(FXCollections.observableArrayList(service.categories())); category.setPromptText("Selecciona categoría"); category.setMaxWidth(Double.MAX_VALUE); category.setConverter(categoryFilter.getConverter());
        ComboBox<Subcategory> subcategory = new ComboBox<>(); subcategory.setPromptText("Opcional"); subcategory.setMaxWidth(Double.MAX_VALUE); subcategory.setConverter(new javafx.util.StringConverter<>() { @Override public String toString(Subcategory value) { return value == null ? "" : value.name(); } @Override public Subcategory fromString(String value) { return null; }});
        TextField purchase = field(current == null ? "0.00" : current.purchasePrice().toPlainString());
        TextField sale = field(current == null ? "0.00" : current.salePrice().toPlainString());
        TextField stock = field(current == null ? "0" : current.stock().toPlainString());
        stock.setEditable(false);
        TextField minimum = field(current == null ? "0" : current.minimumStock().toPlainString());
        ComboBox<String> unit = new ComboBox<>(FXCollections.observableArrayList("Pieza", "Kilogramo", "Gramo", "Litro", "Mililitro", "Paquete", "Caja", "Botella", "Lata")); unit.setPromptText("Unidad"); unit.setMaxWidth(Double.MAX_VALUE);
        if (current != null) { category.getSelectionModel().select(findCategory(current.categoryId())); unit.setValue(current.unit()); }
        Runnable loadSubcategories = () -> { Category selected = category.getValue(); subcategory.getItems().setAll(selected == null ? List.of() : service.subcategories(selected.id())); if (current != null && subcategory.getValue() == null) subcategory.getItems().stream().filter(s -> s.id() == current.subcategoryId()).findFirst().ifPresent(subcategory::setValue); };
        category.valueProperty().addListener((obs, oldValue, newValue) -> { subcategory.getItems().setAll(newValue == null ? List.of() : service.subcategories(newValue.id())); subcategory.setValue(null); });
        loadSubcategories.run();
        if (current != null && current.subcategoryId() != null) subcategory.getItems().stream().filter(s -> s.id().equals(current.subcategoryId())).findFirst().ifPresent(subcategory::setValue);

        ImageView preview = new ImageView(); preview.setFitWidth(92); preview.setFitHeight(78); preview.setPreserveRatio(true); preview.getStyleClass().add("product-image-preview");
        preview.setImage(defaultImage());
        Label imagePathLabel = new Label(current == null || current.imagePath() == null ? "Imagen predeterminada" : current.imagePath()); imagePathLabel.getStyleClass().add("image-path-label");
        java.util.concurrent.atomic.AtomicReference<Path> selectedImage = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicBoolean imageChanged = new java.util.concurrent.atomic.AtomicBoolean(false);
        if (current != null && current.imagePath() != null) previewStored(preview, current.imagePath());
        Button chooseImage = new Button("Seleccionar imagen"); chooseImage.getStyleClass().add("secondary-button");
        chooseImage.setOnAction(event -> { var selected = imageStorage.chooser().showOpenDialog(dialog.getOwner()); if (selected != null) { try { Path path = selected.toPath(); preview.setImage(imageStorage.preview(path)); selectedImage.set(path); imageChanged.set(true); imagePathLabel.setText(path.getFileName().toString()); } catch (RuntimeException ex) { showError(ex.getMessage()); } } });
        HBox imageRow = new HBox(12, preview, new VBox(8, chooseImage, imagePathLabel)); imageRow.getStyleClass().add("image-picker-row");

        VBox form = formGrid(
                "Código interno *", code, "Código de barras", barcode,
                "Nombre *", name, "Categoría *", category,
                "Subcategoría", subcategory, "Precio de compra *", purchase,
                "Precio de venta *", sale, "Existencias", stock,
                "Stock mínimo *", minimum, "Unidad *", unit);
        form.getChildren().addAll(label("Descripción"), description, label("Imagen del producto"), imageRow);
        form.getChildren().add(new Label("Las existencias se modifican desde Inventario para conservar el historial."));
        ScrollPane scroll = new ScrollPane(form); scroll.setFitToWidth(true); scroll.setPrefViewportHeight(490); scroll.getStyleClass().add("form-scroll");
        dialog.getDialogPane().setContent(scroll); dialog.getDialogPane().setPrefWidth(660);
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType); saveButton.setDisable(true);
        Runnable check = () -> saveButton.setDisable(name.getText().isBlank() || code.getText().isBlank() || category.getValue() == null || unit.getValue() == null || purchase.getText().isBlank() || sale.getText().isBlank() || minimum.getText().isBlank());
        name.textProperty().addListener((o,a,b)->check.run()); code.textProperty().addListener((o,a,b)->check.run()); category.valueProperty().addListener((o,a,b)->check.run()); unit.valueProperty().addListener((o,a,b)->check.run()); sale.textProperty().addListener((o,a,b)->check.run()); purchase.textProperty().addListener((o,a,b)->check.run()); minimum.textProperty().addListener((o,a,b)->check.run()); check.run();

        saveButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            Product candidate = null;
            try {
                candidate = buildProduct(current, code, barcode, name, description, category, subcategory, purchase, sale, stock, minimum, unit, selectedImage.get(), imageChanged.get(), current == null ? null : current.imagePath());
                Product saved = service.save(candidate);
                dialog.setResult(saved);
                dialog.close();
                reload();
                if (current != null && !java.util.Objects.equals(current.imagePath(), saved.imagePath())) {
                    try { imageStorage.deleteManaged(current.imagePath()); }
                    catch (IOException exception) { showError("El producto se guardó, pero no se pudo retirar la imagen anterior: " + exception.getMessage()); }
                }
            } catch (RuntimeException exception) {
                if (candidate != null && (current == null || !java.util.Objects.equals(current.imagePath(), candidate.imagePath()))) {
                    try { imageStorage.deleteManaged(candidate.imagePath()); }
                    catch (IOException cleanupFailure) { exception.addSuppressed(cleanupFailure); }
                }
                showError(exception.getMessage());
            }
        });
        dialog.showAndWait();
    }

    private Product buildProduct(Product current, TextField code, TextField barcode, TextField name, TextArea description, ComboBox<Category> category, ComboBox<Subcategory> subcategory, TextField purchase, TextField sale, TextField stock, TextField minimum, ComboBox<String> unit, Path selectedImage, boolean imageChanged, String oldImage) {
        BigDecimal purchasePrice = decimal(purchase.getText(), "precio de compra");
        BigDecimal salePrice = decimal(sale.getText(), "precio de venta");
        BigDecimal stockAmount = decimal(stock.getText().isBlank() ? "0" : stock.getText(), "existencias");
        BigDecimal minimumStock = decimal(minimum.getText(), "stock mínimo");
        String imagePath = imageChanged && selectedImage != null ? storeImage(selectedImage) : oldImage;
        return new Product(current == null ? null : current.id(), code.getText(), blankToNull(barcode.getText()), name.getText(), description.getText(), category.getValue().id(), category.getValue().name(), subcategory.getValue() == null ? null : subcategory.getValue().id(), subcategory.getValue() == null ? null : subcategory.getValue().name(), purchasePrice, salePrice, stockAmount, minimumStock, unit.getValue(), imagePath, true, current == null ? null : current.createdAt(), null);
    }

    private String storeImage(Path image) {
        try { return imageStorage.store(image); }
        catch (IOException exception) { throw new IllegalStateException("No se pudo guardar la imagen seleccionada.", exception); }
    }

    private void showDetails(Product product) {
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(productsTable.getScene().getWindow()); dialog.setTitle("Detalle del producto"); dialog.setHeaderText(product.name()); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox details = new VBox(9); details.getStyleClass().add("detail-content");
        ImageView image = new ImageView(defaultImage()); image.setFitWidth(170); image.setFitHeight(130); image.setPreserveRatio(true); if (product.imagePath() != null) previewStored(image, product.imagePath());
        details.getChildren().addAll(image, detailLine("Código interno", product.internalCode()), detailLine("Código de barras", value(product.barcode())), detailLine("Categoría", product.categoryName()), detailLine("Subcategoría", value(product.subcategoryName())), detailLine("Precio de compra", money(product.purchasePrice())), detailLine("Precio de venta", money(product.salePrice())), detailLine("Existencias", product.stock() + " " + product.unit()), detailLine("Stock mínimo", product.minimumStock() + " " + product.unit()), detailLine("Estado", product.active() ? "Activo" : "Inactivo"), detailLine("Descripción", value(product.description())), detailLine("Creado", String.valueOf(product.createdAt())), detailLine("Modificado", String.valueOf(product.updatedAt())));
        ScrollPane scroll = new ScrollPane(details); scroll.setFitToWidth(true); scroll.setPrefViewportHeight(470); dialog.getDialogPane().setContent(scroll); dialog.getDialogPane().setPrefWidth(440); dialog.showAndWait();
    }

    private void showCategoryManager() {
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(productsTable.getScene().getWindow()); dialog.setTitle("Categorías y subcategorías"); dialog.setHeaderText("Administra las clasificaciones del catálogo"); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        TableView<Category> categories = new TableView<>(FXCollections.observableArrayList(service.categories())); categories.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        TableColumn<Category,String> categoryName = new TableColumn<>("Categoría"); categoryName.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().name()));
        TableColumn<Category,String> categoryState = new TableColumn<>("Estado"); categoryState.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().active() ? "Activa" : "Inactiva")); categories.getColumns().addAll(categoryName, categoryState); categories.setPrefHeight(160);
        TableView<Subcategory> subcategories = new TableView<>(); subcategories.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        TableColumn<Subcategory,String> subName = new TableColumn<>("Subcategoría"); subName.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().name())); subcategories.getColumns().add(subName); subcategories.setPrefHeight(145);
        categories.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> subcategories.getItems().setAll(selected == null ? List.of() : service.subcategories(selected.id())));
        if (!categories.getItems().isEmpty()) categories.getSelectionModel().selectFirst();
        Button addCategory = new Button("Nueva categoría"); Button editCategory = new Button("Editar"); Button disableCategory = new Button("Dar de baja");
        Button addSub = new Button("Nueva subcategoría"); Button editSub = new Button("Editar"); Button disableSub = new Button("Dar de baja");
        addCategory.setOnAction(e -> categoryForm(null).ifPresent(c -> { runAction(() -> { service.saveCategory(c); categories.getItems().setAll(service.categories()); reload(); }); }));
        editCategory.setOnAction(e -> { Category c = categories.getSelectionModel().getSelectedItem(); if (c != null) categoryForm(c).ifPresent(value -> runAction(() -> { service.saveCategory(value); categories.getItems().setAll(service.categories()); reload(); })); });
        disableCategory.setOnAction(e -> { Category c = categories.getSelectionModel().getSelectedItem(); if (c != null && confirm("Dar de baja categoría y sus subcategorías asociadas?")) runAction(() -> { service.deactivateCategory(c.id()); categories.getItems().setAll(service.categories()); subcategories.getItems().clear(); reload(); }); });
        addSub.setOnAction(e -> { Category c = categories.getSelectionModel().getSelectedItem(); if (c == null) { showMessage("Selecciona una categoría primero."); return; } subcategoryForm(c, null).ifPresent(s -> runAction(() -> { service.saveSubcategory(s); subcategories.getItems().setAll(service.subcategories(c.id())); })); });
        editSub.setOnAction(e -> { Category c = categories.getSelectionModel().getSelectedItem(); Subcategory s = subcategories.getSelectionModel().getSelectedItem(); if (c != null && s != null) subcategoryForm(c,s).ifPresent(value -> runAction(() -> { service.saveSubcategory(value); subcategories.getItems().setAll(service.subcategories(c.id())); })); });
        disableSub.setOnAction(e -> { Category c = categories.getSelectionModel().getSelectedItem(); Subcategory s = subcategories.getSelectionModel().getSelectedItem(); if (c != null && s != null && confirm("Dar de baja la subcategoría seleccionada?")) runAction(() -> { service.deactivateSubcategory(s.id(), c.id()); subcategories.getItems().setAll(service.subcategories(c.id())); }); });
        VBox categoryPanel = new VBox(8, label("Categorías"), categories, new HBox(7, addCategory, editCategory, disableCategory));
        VBox subcategoryPanel = new VBox(8, label("Subcategorías de la categoría seleccionada"), subcategories, new HBox(7, addSub, editSub, disableSub));
        VBox content = new VBox(16, categoryPanel, new Separator(), subcategoryPanel); content.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(content); dialog.getDialogPane().setPrefWidth(690); dialog.getDialogPane().setPrefHeight(650); dialog.showAndWait();
    }

    private Optional<Category> categoryForm(Category current) {
        TextInputDialog dialog = new TextInputDialog(current == null ? "" : current.name()); dialog.initOwner(productsTable.getScene().getWindow()); dialog.setTitle(current == null ? "Nueva categoría" : "Editar categoría"); dialog.setHeaderText("Nombre de categoría"); dialog.setContentText("Nombre:");
        return dialog.showAndWait().map(name -> new Category(current == null ? null : current.id(), name, current == null ? "" : current.description(), true));
    }
    private Optional<Subcategory> subcategoryForm(Category category, Subcategory current) {
        TextInputDialog dialog = new TextInputDialog(current == null ? "" : current.name()); dialog.initOwner(productsTable.getScene().getWindow()); dialog.setTitle(current == null ? "Nueva subcategoría" : "Editar subcategoría"); dialog.setHeaderText("Categoría: " + category.name()); dialog.setContentText("Nombre:");
        return dialog.showAndWait().map(name -> new Subcategory(current == null ? null : current.id(), category.id(), category.name(), name, current == null ? "" : current.description(), true));
    }

    private Category findCategory(long id) { return service.categories().stream().filter(c -> c.id() == id).findFirst().orElse(null); }
    private void scheduleSearch() { long generation = ++searchGeneration; searchExecutor.schedule(() -> { if (generation == searchGeneration) Platform.runLater(this::reload); }, 250, TimeUnit.MILLISECONDS); }
    private void reload() {
        try {
            String sort = switch (sortFilter == null ? "" : sortFilter.getValue()) { case "Nombre Z–A" -> "name"; case "Código" -> "code"; case "Precio menor" -> "price"; case "Existencias" -> "stock"; default -> "name"; };
            boolean ascending = sortFilter == null || !List.of("Nombre Z–A").contains(sortFilter.getValue());
            Long category = categoryFilter == null || categoryFilter.getValue() == null ? null : categoryFilter.getValue().id();
            productsTable.getItems().setAll(service.search(searchField == null ? "" : searchField.getText(), category, sort, ascending));
            resultCount.setText(productsTable.getItems().size() + (productsTable.getItems().size() == 1 ? " producto" : " productos"));
            errorLabel.setText("");
        } catch (RuntimeException exception) { errorLabel.setText(exception.getMessage()); }
    }
    private void runAction(Runnable action) { try { action.run(); errorLabel.setText(""); } catch (RuntimeException exception) { showError(exception.getMessage()); } }
    private void showError(String message) { Alert alert = new Alert(Alert.AlertType.ERROR, message == null ? "Ocurrió un error." : message, ButtonType.OK); alert.initOwner(productsTable.getScene().getWindow()); alert.setHeaderText("No se pudo completar la operación"); alert.showAndWait(); }
    private void showMessage(String message) { Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK); alert.initOwner(productsTable.getScene().getWindow()); alert.setHeaderText(null); alert.showAndWait(); }
    private boolean confirm(String message) { Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.OK); alert.initOwner(productsTable.getScene().getWindow()); return alert.showAndWait().filter(ButtonType.OK::equals).isPresent(); }
    private void previewStored(ImageView image, String relative) { try { Path base = Path.of(System.getProperty("bienestarpos.data.dir", "data")).toAbsolutePath().normalize(); Path stored = Path.of(relative); if (stored.isAbsolute()) { image.setImage(defaultImage()); return; } Path path = base.resolve(stored).normalize(); if (path.startsWith(base) && java.nio.file.Files.isRegularFile(path)) { javafx.scene.image.Image loaded = new javafx.scene.image.Image(path.toUri().toString(), false); image.setImage(loaded.isError() ? defaultImage() : loaded); } else image.setImage(defaultImage()); } catch (RuntimeException exception) { image.setImage(defaultImage()); } }
    private javafx.scene.image.Image defaultImage() {
        var resource = getClass().getResource("/images/product-placeholder.png");
        if (resource != null) {
            var image = new javafx.scene.image.Image(resource.toExternalForm(), false);
            if (!image.isError()) return image;
        }
        // La vista del catálogo sigue siendo utilizable aun si el recurso de respaldo falta.
        return new javafx.scene.image.WritableImage(1, 1);
    }
    private TextField field(String prompt) { TextField f = new TextField(); f.setPromptText(prompt); return f; }
    private Label label(String text) { Label label = new Label(text); label.getStyleClass().add("form-label"); return label; }
    private VBox formGrid(Object... pairs) { VBox box = new VBox(7); for (int i=0;i<pairs.length;i+=2) box.getChildren().addAll(label((String)pairs[i]), (javafx.scene.Node)pairs[i+1]); box.getStyleClass().add("product-form"); return box; }
    private HBox detailLine(String key, String value) { Label k = new Label(key); k.getStyleClass().add("detail-key"); Label v = new Label(value); v.getStyleClass().add("detail-value"); v.setWrapText(true); HBox row = new HBox(8, k, v); row.getStyleClass().add("detail-row"); return row; }
    private BigDecimal decimal(String value, String field) { try { return new BigDecimal(value.trim().replace(',', '.')); } catch (RuntimeException e) { throw new ProductValidationException("Ingresa un valor numérico válido para " + field + "."); } }
    private String money(BigDecimal value) { return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(value); }
    private String stockStatus(Product product) { if (product.stock().compareTo(BigDecimal.ZERO) <= 0) return "Agotado"; if (product.stock().compareTo(product.minimumStock()) <= 0) return "Bajo stock"; return "Disponible"; }
    private String value(String value) { return value == null || value.isBlank() ? "—" : value; }
    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    @FXML private void clearFilters() { searchField.clear(); categoryFilter.getSelectionModel().selectFirst(); sortFilter.getSelectionModel().selectFirst(); }
}

package mx.com.bienestarpos.controller;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.Duration;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteSettingsDao;
import mx.com.bienestarpos.model.CashCountLine;
import mx.com.bienestarpos.model.CashSession;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.PaymentAllocation;
import mx.com.bienestarpos.model.PaymentMethod;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.SaleCartLine;
import mx.com.bienestarpos.model.SaleLineRequest;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.model.ShoppingCart;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.service.AccessControlService;
import mx.com.bienestarpos.service.CashService;
import mx.com.bienestarpos.service.PosAuthorizationService;
import mx.com.bienestarpos.service.ProductService;
import mx.com.bienestarpos.service.SaleService;
import mx.com.bienestarpos.service.SettingsService;
import mx.com.bienestarpos.service.TicketExportService;
import mx.com.bienestarpos.util.CurrentSession;
import mx.com.bienestarpos.util.NavigationManager;
import mx.com.bienestarpos.util.ReceiptRenderer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class PosController {
    @FXML
    private VBox posRoot;
    @FXML
    private TextField barcodeField;
    @FXML
    private ListView<SaleCartLine> cartList;
    @FXML
    private Label scanFeedback;
    @FXML
    private Label lineCountLabel;
    @FXML
    private HBox discountBanner;
    @FXML
    private Label subtotalLabel;
    @FXML
    private Label discountLabel;
    @FXML
    private Label totalLabel;
    @FXML
    private Label cashierLabel;
    @FXML
    private Label cashStatusLabel;
    @FXML
    private Label clockLabel;
    @FXML
    private Label dateLabel;
    @FXML
    private Label cashOpenLabel;
    @FXML
    private Button finalizeButton;
    @FXML
    private TextField catalogSearchField;
    @FXML
    private Label catalogCountLabel;
    @FXML
    private HBox categoryPillsBox;
    @FXML
    private ScrollPane catalogScroll;
    @FXML
    private FlowPane productGrid;

    private final ProductService productService = new ProductService(new SqliteProductDao());
    private final SaleService saleService = new SaleService(new SqliteProductDao(), new SqliteSaleDao());
    private final CashService cashService = new CashService();
    private final PosAuthorizationService authorizationService = new PosAuthorizationService();
    private final SettingsService settingsService = new SettingsService(new SqliteSettingsDao());
    private final TicketExportService ticketExportService = new TicketExportService(settingsService);
    private final ShoppingCart cart = new ShoppingCart();
    private final ToggleGroup categoryGroup = new ToggleGroup();
    private final Map<String, Image> imageCache = new HashMap<>();
    private final Path dataRoot = Path.of(System.getProperty("bienestarpos.data.dir", "data")).toAbsolutePath()
            .normalize();
    private List<Product> visibleProducts = List.of();
    private Image placeholderImage;
    private String idempotencyKey = SaleService.newIdempotencyKey();
    private boolean finalizing;
    private boolean cashTurnOpen;
    private Timeline clock;
    private Consumer<String> navigator = target -> {
    };

    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public void setNavigator(Consumer<String> navigator) {
        this.navigator = navigator == null ? target -> {
        } : navigator;
    }

    @FXML
    private void initialize() {
        configureCartList();
        configureCatalog();
        refreshCashStatus();
        clock = new Timeline(new KeyFrame(Duration.ZERO, e -> updateClock()),
                new KeyFrame(Duration.seconds(1), e -> updateClock()));
        clock.setCycleCount(Timeline.INDEFINITE);
        clock.play();
        posRoot.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null && clock != null)
                clock.stop();
        });
        posRoot.addEventFilter(KeyEvent.KEY_PRESSED, this::handleShortcut);
        Platform.runLater(() -> barcodeField.requestFocus());
        refreshCart();
    }

    private void configureCartList() {
        cartList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(SaleCartLine item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label qtyBadge = new Label(quantity(item.quantity()));
                qtyBadge.getStyleClass().add("pos-qty-circle");

                Label nameLabel = new Label(item.product().name());
                nameLabel.getStyleClass().add("pos-item-name");
                String unitText = money(item.product().salePrice()) + " c/u";
                if (item.discountPercent().signum() > 0) {
                    unitText += "  ·  -" + item.discountPercent().stripTrailingZeros().toPlainString() + "%";
                }
                Label unitLabel = new Label(unitText);
                unitLabel.getStyleClass().add("pos-item-unit");
                VBox details = new VBox(2, nameLabel, unitLabel);
                HBox.setHgrow(details, Priority.ALWAYS);

                Label lineTotal = new Label(money(item.total()));
                lineTotal.getStyleClass().add("pos-item-total");

                HBox row = new HBox(12, qtyBadge, details, lineTotal);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("pos-cart-row");
                setGraphic(row);
                setText(null);
            }
        });
        cartList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                SaleCartLine selected = cartList.getSelectionModel().getSelectedItem();
                if (selected != null)
                    editQuantity(selected);
            }
        });
    }

    // --- Catálogo visual en cuadros con imagen ---

    private void configureCatalog() {
        categoryPillsBox.getChildren().clear();
        ToggleButton allPill = createCategoryPill("Todos", null, categoryGroup);
        allPill.setSelected(true);
        categoryPillsBox.getChildren().add(allPill);
        for (Category cat : productService.categories()) {
            categoryPillsBox.getChildren().add(createCategoryPill(cat.name(), cat.id(), categoryGroup));
        }
        categoryGroup.selectedToggleProperty().addListener((o, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                oldToggle.setSelected(true);
                return;
            }
            loadCatalogCards();
        });
        catalogSearchField.textProperty().addListener((o, a, b) -> loadCatalogCards());
        loadCatalogCards();
    }

    private void loadCatalogCards() {
        try {
            Toggle selected = categoryGroup.getSelectedToggle();
            Long categoryId = selected == null ? null : (Long) selected.getUserData();
            visibleProducts = productService.search(catalogSearchField.getText(), categoryId, "name", true);
            productGrid.getChildren().clear();
            catalogCountLabel
                    .setText(visibleProducts.size() + (visibleProducts.size() == 1 ? " producto" : " productos"));
            if (visibleProducts.isEmpty()) {
                Label empty = new Label("No se encontraron productos con ese filtro.");
                empty.getStyleClass().add("empty-state-description");
                productGrid.getChildren().add(empty);
                return;
            }
            for (Product product : visibleProducts) {
                productGrid.getChildren().add(buildProductCard(product));
            }
        } catch (RuntimeException failure) {
            productGrid.getChildren().clear();
            catalogCountLabel.setText("Error");
            scanFeedback.setText("No se pudo cargar el catálogo: " + failure.getMessage());
        }
    }

    private VBox buildProductCard(Product product) {
        boolean outOfStock = product.stock().signum() <= 0;

        ImageView imageView = new ImageView(loadProductImage(product.imagePath()));
        imageView.setFitWidth(118);
        imageView.setFitHeight(82);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);

        StackPane imageWrap = new StackPane(imageView);
        imageWrap.getStyleClass().add("pos-card-image-wrap");
        imageWrap.setPrefSize(140, 90);

        Label stockBadge = new Label(quantity(product.stock()) + " "
                + (product.unit().isBlank() ? "pzas" : product.unit().toLowerCase(Locale.ROOT)));
        stockBadge.getStyleClass().add("pos-stock-pill");
        if (outOfStock)
            stockBadge.getStyleClass().add("pos-stock-pill-out");
        else if (product.stock().compareTo(product.minimumStock()) <= 0)
            stockBadge.getStyleClass().add("pos-stock-pill-low");
        else
            stockBadge.getStyleClass().add("pos-stock-pill-ok");
        StackPane.setAlignment(stockBadge, Pos.TOP_RIGHT);
        imageWrap.getChildren().add(stockBadge);

        Label name = new Label(product.name());
        name.getStyleClass().add("pos-grid-card-name");
        name.setWrapText(true);
        name.setMaxHeight(36);

        Label code = new Label(product.barcode() != null && !product.barcode().isBlank()
                ? product.barcode()
                : product.internalCode());
        code.getStyleClass().add("pos-grid-card-code");

        Label price = new Label(money(product.salePrice()));
        price.getStyleClass().add("pos-grid-card-price");

        VBox card = new VBox(6, imageWrap, name, code, price);
        card.setPrefWidth(156);
        card.setMinWidth(148);
        card.setMaxWidth(164);
        card.getStyleClass().add("pos-grid-card");
        if (outOfStock) {
            card.getStyleClass().add("pos-grid-card-disabled");
            card.setDisable(true);
        } else {
            card.setOnMouseClicked(event -> {
                if (addProduct(product)) {
                    selectCartProduct(product.id());
                    cartList.requestFocus();
                }
            });
        }
        return card;
    }

    private Image loadProductImage(String relativePath) {
        if (relativePath != null && !relativePath.isBlank()) {
            Image cached = imageCache.get(relativePath);
            if (cached != null)
                return cached;
            try {
                Path candidate = dataRoot.resolve(relativePath).normalize();
                if (candidate.startsWith(dataRoot) && Files.isRegularFile(candidate)) {
                    Image loaded = new Image(candidate.toUri().toString(), 140, 100, true, true, true);
                    if (!loaded.isError()) {
                        imageCache.put(relativePath, loaded);
                        return loaded;
                    }
                }
            } catch (RuntimeException ignored) {
                // Usa placeholder si la ruta no es accesible.
            }
        }
        if (placeholderImage == null) {
            var res = getClass().getResource("/images/product-placeholder.png");
            placeholderImage = res != null ? new Image(res.toExternalForm(), 120, 90, true, true) : null;
        }
        return placeholderImage;
    }

    @FXML
    private void clearCatalogSearch() {
        catalogSearchField.clear();
        catalogSearchField.requestFocus();
    }

    @FXML
    private void addFirstCatalogMatch() {
        visibleProducts.stream()
                .filter(p -> p.stock().signum() > 0)
                .findFirst()
                .ifPresentOrElse(product -> {
                    if (addProduct(product)) {
                        selectCartProduct(product.id());
                        catalogSearchField.selectAll();
                    }
                }, () -> scanFeedback.setText("No hay productos disponibles en el filtro actual."));
    }

    private ToggleButton createCategoryPill(String name, Long id, ToggleGroup group) {
        ToggleButton pill = new ToggleButton(name);
        pill.setToggleGroup(group);
        pill.setUserData(id);
        pill.getStyleClass().add("pos-category-pill");
        return pill;
    }

    // --- Estado de turno y reloj ---

    private void showCashStatus(CashSession session) {
        cashOpenLabel.setText("●");
        cashOpenLabel.getStyleClass().setAll("pos-status-dot-open");
        String userName = CurrentSession.user().map(User::displayName).orElse(session.cashierName());
        cashierLabel.setText(userName + " · " + session.terminalCode());
        try {
            var snapshot = cashService.snapshot().orElseThrow();
            cashStatusLabel.setText("Apertura " + session.openedAt().format(CLOCK_FORMAT) + " · Esperado "
                    + money(snapshot.expectedCash()));
        } catch (RuntimeException failure) {
            cashStatusLabel
                    .setText("Turno " + session.folio() + " · Apertura " + session.openedAt().format(CLOCK_FORMAT));
        }
        cashStatusLabel.setTooltip(new Tooltip("Turno: " + session.folio() + " · Caja: " + session.terminalCode()));
    }

    private void updateClock() {
        LocalDateTime now = LocalDateTime.now();
        clockLabel.setText(now.format(CLOCK_FORMAT));
        dateLabel.setText(now.format(DATE_FORMAT));
    }

    // --- Opciones Gerenciales y flujo OXXO ---

    @FXML
    private void managementOptions() {
        Dialog<Runnable> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Opciones Gerenciales");
        applyDialogStyles(dialog);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        Node closeBtn = dialog.getDialogPane().lookupButton(ButtonType.CLOSE);
        if (closeBtn instanceof Button b) {
            b.setText("Cerrar");
            b.getStyleClass().add("pos-modal-cancel");
        }
        dialog.setResultConverter(btn -> null);

        Runnable dismiss = () -> {
            dialog.setResult(null);
            dialog.close();
        };
        VBox header = modalHeader("⚙", "Opciones Gerenciales", "Menú", dismiss);
        Label subtitle = new Label(cashTurnOpen
                ? "Operaciones de caja, cortes de turno y navegación a módulos del sistema"
                : "No hay un turno abierto en esta caja");
        subtitle.getStyleClass().add("pos-modal-subtitle");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(50);
        c1.setHgrow(Priority.ALWAYS);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(50);
        c2.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().setAll(c1, c2);

        Consumer<Runnable> choose = action -> {
            dialog.setResult(action);
            dialog.close();
        };

        int row = 0;
        grid.add(actionTile("↓  Entrada de efectivo", "F6 · Registrar ingreso",
                () -> choose.accept(() -> cashMovementDialog(false)), false), 0, row);
        grid.add(actionTile("↑  Retiro de efectivo", "F7 · Encargado / Admin",
                () -> choose.accept(() -> cashMovementDialog(true)), false), 1, row++);
        grid.add(actionTile("▤  Corte X (Parcial)", "F8 · Consulta sin cerrar turno",
                () -> choose.accept(this::cutXFromPos), false), 0, row);
        grid.add(actionTile("✓  Arqueo y Corte Z", "F9 · Cierre definitivo de caja",
                () -> choose.accept(() -> cutZFromPos(false)), false), 1, row++);
        grid.add(actionTile("⇄  Cambio de turno", "Corte Z y cerrar sesión",
                () -> choose.accept(() -> cutZFromPos(true)), true), 0, row);
        grid.add(actionTile("☰  Movimientos del turno", "Ver historial de caja actual",
                () -> choose.accept(this::showCashMovements), false), 1, row++);
        grid.add(actionTile("💵  Control de caja", "Panel de turnos y cortes X/Z",
                () -> choose.accept(() -> navigateTo("cash")), false), 0, row);
        grid.add(actionTile("◫  Productos", "Catálogo y precios", () -> choose.accept(() -> navigateTo("products")),
                false), 1, row++);
        grid.add(actionTile("↗  Historial de ventas", "Consultar y reimprimir tickets",
                () -> choose.accept(() -> navigateTo("sales")), false), 0, row);

        if (AccessControlService.allows(Permission.DASHBOARD)) {
            grid.add(actionTile("▦  Dashboard", "Métricas y alertas del día",
                    () -> choose.accept(() -> navigateTo("dashboard")), false), 1, row++);
            grid.add(actionTile("▥  Inventario", "Existencias y movimientos",
                    () -> choose.accept(() -> navigateTo("inventory")), false), 0, row);
            grid.add(actionTile("↩  Devoluciones", "Gestionar devoluciones",
                    () -> choose.accept(() -> navigateTo("returns")), false), 1, row++);
            grid.add(actionTile("▧  Reportes y Análisis", "PDF, CSV y reabastecimiento",
                    () -> choose.accept(() -> navigateTo("reports")), false), 0, row);
            grid.add(actionTile("⚙  Usuarios y Config.", "Cuentas, roles y respaldos",
                    () -> choose.accept(() -> navigateTo("users")), false), 1, row++);
        } else if (AccessControlService.allows(Permission.RETURNS)) {
            grid.add(actionTile("↩  Devoluciones", "Gestionar devoluciones",
                    () -> choose.accept(() -> navigateTo("returns")), false), 1, row++);
            grid.add(actionTile("↪  Cerrar sesión", "Requiere cerrar turno antes",
                    () -> choose.accept(this::logoutFromPos), false), 0, row++);
        } else {
            grid.add(actionTile("↪  Cerrar sesión", "Requiere cerrar turno antes",
                    () -> choose.accept(this::logoutFromPos), false), 1, row++);
        }

        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(380);
        scroll.getStyleClass().add("pos-breakdown-scroll");

        VBox body = new VBox(12, header, subtitle, scroll);
        body.getStyleClass().add("pos-modal-container");
        body.setPrefWidth(580);
        dialog.getDialogPane().setContent(body);

        Optional<Runnable> selectedAction = dialog.showAndWait();
        selectedAction.ifPresent(Runnable::run);
        if (posRoot.getScene() != null) {
            barcodeField.requestFocus();
        }
    }

    private void navigateTo(String target) {
        navigator.accept(target);
    }

    private void logoutFromPos() {
        if (cashTurnOpen) {
            showError(
                    "Tienes un turno abierto. Usa “Cambio de turno” para realizar el Corte Z antes de cerrar sesión.");
            return;
        }
        CurrentSession.clear();
        NavigationManager.showLogin();
    }

    private Button actionTile(String title, String subtitle, Runnable action, boolean accent) {
        Label titleLbl = new Label(title);
        titleLbl.getStyleClass().add("pos-action-tile-title");
        Label subLbl = new Label(subtitle);
        subLbl.getStyleClass().add("pos-action-tile-sub");
        VBox box = new VBox(3, titleLbl, subLbl);
        box.setAlignment(Pos.CENTER_LEFT);
        Button button = new Button();
        button.setGraphic(box);
        button.setMaxWidth(Double.MAX_VALUE);
        button.getStyleClass().add(accent ? "pos-action-tile-accent" : "pos-action-tile");
        button.setOnAction(e -> action.run());
        return button;
    }

    // --- Escaneo y edición de carrito (con soporte de flechas → y ←) ---

    @FXML
    private void scanBarcode() {
        String scanned = barcodeField.getText().trim();
        if (scanned.isEmpty())
            return;
        try {
            Optional<Product> match = productService.search(scanned, null, "name", true).stream()
                    .filter(product -> (product.barcode() != null && product.barcode().equalsIgnoreCase(scanned))
                            || product.internalCode().equalsIgnoreCase(scanned))
                    .findFirst();
            if (match.isEmpty()) {
                scanFeedback.setText("No se encontró el código “" + scanned + "”.");
                barcodeField.clear();
                barcodeField.requestFocus();
                return;
            }
            if (addProduct(match.get())) {
                selectCartProduct(match.get().id());
            }
        } catch (RuntimeException exception) {
            scanFeedback.setText(exception.getMessage());
        }
        barcodeField.clear();
        barcodeField.requestFocus();
    }

    private boolean addProduct(Product product) {
        try {
            cart.add(product);
            refreshCart();
            scanFeedback.setText("Agregado: " + product.name());
            return true;
        } catch (RuntimeException exception) {
            scanFeedback.setText(exception.getMessage());
            return false;
        }
    }

    private void selectCartProduct(long productId) {
        for (int i = 0; i < cartList.getItems().size(); i++) {
            if (cartList.getItems().get(i).product().id() == productId) {
                cartList.getSelectionModel().select(i);
                cartList.scrollTo(i);
                return;
            }
        }
    }

    private void stepSelectedQuantity(int delta) {
        if (cart.isEmpty())
            return;
        SaleCartLine selected = cartList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            cartList.getSelectionModel().selectFirst();
            selected = cartList.getSelectionModel().getSelectedItem();
        }
        if (selected == null)
            return;
        long productId = selected.product().id();
        BigDecimal next = selected.quantity().add(BigDecimal.valueOf(delta));
        if (delta > 0) {
            try {
                cart.setQuantity(productId, next);
                refreshCart();
                selectCartProduct(productId);
                scanFeedback.setText("+1 " + selected.product().name());
            } catch (RuntimeException exception) {
                scanFeedback.setText(exception.getMessage());
            }
        } else {
            if (next.signum() <= 0) {
                String details = "Producto=" + selected.product().name() + "; código="
                        + selected.product().internalCode()
                        + "; cantidad_anterior=" + selected.quantity().toPlainString() + "; cantidad_nueva=0";
                if (requestAuthorization("REMOVE_PRODUCT", productId, details).isEmpty())
                    return;
                cart.remove(productId);
                refreshCart();
                scanFeedback.setText("Eliminado: " + selected.product().name());
            } else {
                String details = "Producto=" + selected.product().name() + "; código="
                        + selected.product().internalCode()
                        + "; cantidad_anterior=" + selected.quantity().toPlainString() + "; cantidad_nueva="
                        + next.toPlainString();
                if (requestAuthorization("DECREASE_QUANTITY", productId, details).isEmpty())
                    return;
                cart.setQuantity(productId, next);
                refreshCart();
                selectCartProduct(productId);
                scanFeedback.setText("−1 " + selected.product().name());
            }
        }
    }

    @FXML
    private void editSelectedQuantity() {
        SaleCartLine selected = cartList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            scanFeedback.setText("Selecciona un artículo del carrito.");
            return;
        }
        editQuantity(selected);
    }

    private void editQuantity(SaleCartLine line) {
        TextInputDialog dialog = new TextInputDialog(line.quantity().stripTrailingZeros().toPlainString());
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Cambiar cantidad");
        dialog.setHeaderText(line.product().name());
        dialog.setContentText("Cantidad:");
        dialog.showAndWait().ifPresent(value -> {
            try {
                BigDecimal next = new BigDecimal(value.trim().replace(',', '.'));
                if (next.signum() <= 0 || next.scale() > 4 || next.precision() > 14) {
                    throw new IllegalArgumentException(
                            "La cantidad debe ser mayor que cero y usar hasta cuatro decimales.");
                }
                if (next.compareTo(line.quantity()) < 0) {
                    String details = "Producto=" + line.product().name() + "; código=" + line.product().internalCode()
                            + "; cantidad_anterior=" + line.quantity().toPlainString() + "; cantidad_nueva="
                            + next.toPlainString();
                    if (requestAuthorization("DECREASE_QUANTITY", line.product().id(), details).isEmpty())
                        return;
                }
                cart.setQuantity(line.product().id(), next);
                refreshCart();
                selectCartProduct(line.product().id());
                scanFeedback.setText("");
            } catch (RuntimeException exception) {
                showError(exception.getMessage());
            }
        });
    }

    @FXML
    private void applyDiscount() {
        SaleCartLine selected = cartList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            scanFeedback.setText("Selecciona un artículo para aplicar descuento.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog(selected.discountPercent().stripTrailingZeros().toPlainString());
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Descuento de línea");
        dialog.setHeaderText("Descuento para " + selected.product().name());
        dialog.setContentText("Porcentaje (0–100):");
        dialog.showAndWait().ifPresent(value -> {
            try {
                BigDecimal next = new BigDecimal(value.trim().replace(',', '.'));
                if (next.signum() < 0 || next.compareTo(BigDecimal.valueOf(100)) > 0 || next.scale() > 2) {
                    throw new IllegalArgumentException(
                            "El descuento debe estar entre 0 y 100% con hasta dos decimales.");
                }
                if (next.compareTo(selected.discountPercent()) > 0) {
                    String details = "Producto=" + selected.product().name()
                            + "; descuento_anterior=" + selected.discountPercent().toPlainString()
                            + "%; descuento_nuevo=" + next.toPlainString() + "%";
                    if (requestAuthorization("APPLY_DISCOUNT", selected.product().id(), details).isEmpty())
                        return;
                }
                cart.setDiscountPercent(selected.product().id(), next);
                refreshCart();
                selectCartProduct(selected.product().id());
            } catch (RuntimeException exception) {
                showError(exception.getMessage());
            }
        });
    }

    @FXML
    private void removeSelected() {
        SaleCartLine selected = cartList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            scanFeedback.setText("Selecciona un artículo para quitarlo.");
            return;
        }
        String details = "Producto=" + selected.product().name() + "; código=" + selected.product().internalCode()
                + "; cantidad_anterior=" + selected.quantity().toPlainString() + "; cantidad_nueva=0";
        if (requestAuthorization("REMOVE_PRODUCT", selected.product().id(), details).isEmpty())
            return;
        cart.remove(selected.product().id());
        refreshCart();
    }

    @FXML
    private void cancelSale() {
        if (cart.isEmpty()) {
            barcodeField.clear();
            scanFeedback.setText("Venta cancelada.");
            barcodeField.requestFocus();
            return;
        }
        boolean accepted = !settingsService.salesPreferences().confirmBeforeCancel()
                || confirmAction("Se quitarán todos los artículos del carrito. No se registrará ninguna venta.",
                        "Cancelar venta", "¿Cancelar la operación actual?");
        if (accepted) {
            String details = "carrito=" + cart.lines().stream()
                    .map(line -> line.product().internalCode() + "×" + line.quantity().toPlainString())
                    .collect(Collectors.joining(",")) + "; total=" + cart.total().toPlainString();
            if (requestAuthorization("CANCEL_SALE", null, details).isEmpty())
                return;
            cart.clear();
            idempotencyKey = SaleService.newIdempotencyKey();
            refreshCart();
            barcodeField.clear();
            barcodeField.requestFocus();
            scanFeedback.setText("Venta cancelada.");
        }
    }

    // --- Autorización de Encargado / Administrador ---

    private Optional<User> requestAuthorization(String action, Long productId, String operationDetails) {
        if (AccessControlService.canAuthorizePosOverrides()) {
            return CurrentSession.user();
        }
        TextField username = new TextField();
        username.setPromptText("Usuario encargado o administrador");
        username.getStyleClass().add("pos-auth-input");
        PasswordField password = new PasswordField();
        password.setPromptText("Contraseña");
        password.getStyleClass().add("pos-auth-input");
        TextField reason = new TextField();
        reason.setPromptText("Motivo de la operación (obligatorio)");
        reason.getStyleClass().add("pos-auth-input");
        Label error = new Label();
        error.getStyleClass().add("error-text");

        Dialog<User> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Autorización de Encargado / Admin");
        applyDialogStyles(dialog);

        User[] approved = new User[1];
        dialog.setResultConverter(btn -> approved[0]);

        VBox header = modalHeader("🔒", "Autorización Requerida", "ENCARGADO / ADMIN", () -> {
            approved[0] = null;
            dialog.setResult(null);
            dialog.close();
        });
        Label info = new Label("Esta operación requiere credenciales de una cuenta ENCARGADO o ADMIN activa y queda auditada en el turno.");
        info.setWrapText(true);
        info.getStyleClass().add("pos-modal-subtitle");

        VBox form = new VBox(10, header, info,
                fieldLabel("Usuario administrador"), username,
                fieldLabel("Contraseña"), password,
                fieldLabel("Motivo"), reason,
                error);
        form.getStyleClass().add("pos-modal-container");
        form.setPrefWidth(440);

        ButtonType approveType = new ButtonType("Autorizar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, approveType);
        Button cancelBtn = (Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelBtn.setText("Cancelar");
        cancelBtn.getStyleClass().add("pos-modal-cancel");
        Button approve = (Button) dialog.getDialogPane().lookupButton(approveType);
        approve.getStyleClass().add("pos-modal-primary");

        dialog.getDialogPane().setContent(form);
        approve.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            if (reason.getText().isBlank()) {
                error.setText("El motivo es obligatorio para la auditoría.");
                reason.requestFocus();
                return;
            }
            char[] secret = password.getText().toCharArray();
            password.clear();
            try {
                var authorizer = authorizationService.authorize(username.getText(), secret, action, productId,
                        operationDetails + "; motivo=" + reason.getText().trim());
                approved[0] = authorizer;
                dialog.setResult(authorizer);
                dialog.close();
            } catch (RuntimeException failure) {
                error.setText(failure.getMessage() == null ? "No se pudo autorizar la operación." : failure.getMessage());
                username.requestFocus();
            }
        });
        Platform.runLater(username::requestFocus);
        dialog.showAndWait();
        return Optional.ofNullable(approved[0]);
    }

    // --- Cobrar Venta (F12) ---

    @FXML
    private void finalizeSale() {
        if (finalizing)
            return;
        if (cart.isEmpty()) {
            showError("Agrega productos antes de cobrar la venta.");
            return;
        }
        if (CurrentSession.user().isEmpty()) {
            showError("Inicia sesión antes de cobrar.");
            return;
        }
        try {
            if (cashService.currentForCurrentUser().isEmpty()) {
                showError("Abre tu turno de caja antes de realizar ventas.");
                return;
            }
        } catch (RuntimeException unavailable) {
            showError(unavailable.getMessage());
            return;
        }
        if (settingsService.salesPreferences().confirmBeforeSale()
                && !confirmAction("Total de la venta: " + money(cart.total()), "Confirmar venta",
                        "¿Continuar al cobro?")) {
            return;
        }
        finalizing = true;
        finalizeButton.setDisable(true);
        try {
            Optional<CheckoutOutcome> outcome = collectPaymentDialog();
            outcome.ifPresent(result -> completeUiAfterSale(result.receipt(), result.autoPrint()));
        } finally {
            finalizing = false;
            finalizeButton.setDisable(cart.isEmpty() || !cashTurnOpen);
        }
    }

    private record CheckoutOutcome(SaleReceipt receipt, boolean autoPrint) {
    }

    private Optional<CheckoutOutcome> collectPaymentDialog() {
        Dialog<CheckoutOutcome> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Cobrar Venta · F12");
        applyDialogStyles(dialog);

        CheckoutOutcome[] completed = new CheckoutOutcome[1];
        dialog.setResultConverter(btn -> completed[0]);

        ButtonType chargeType = new ButtonType("Confirmar Cobro", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, chargeType);
        Button cancelBtn = (Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelBtn.setText("Cancelar");
        cancelBtn.getStyleClass().add("pos-modal-cancel");
        Button chargeBtn = (Button) dialog.getDialogPane().lookupButton(chargeType);
        chargeBtn.getStyleClass().add("pos-modal-primary");

        VBox header = modalHeader("👛", "Cobrar Venta", "F12", () -> {
            completed[0] = null;
            dialog.setResult(null);
            dialog.close();
        });

        HBox subRow = summaryRow("Subtotal", money(cart.subtotal()), "pos-pay-row-value");
        HBox discRow = summaryRow("Descuento oferta", "−" + money(cart.discountTotal()), "pos-pay-row-discount");
        discRow.setVisible(cart.discountTotal().signum() > 0);
        discRow.setManaged(cart.discountTotal().signum() > 0);
        Separator sep = new Separator();
        Label totalCaption = new Label("TOTAL A PAGAR");
        totalCaption.getStyleClass().add("pos-pay-total-caption");
        Label totalVal = new Label(money(cart.total()));
        totalVal.getStyleClass().add("pos-pay-total-value");
        HBox totalRow = new HBox(totalCaption, spacer(), totalVal);
        totalRow.setAlignment(Pos.CENTER_LEFT);
        VBox summaryBox = new VBox(10, subRow, discRow, sep, totalRow);
        summaryBox.getStyleClass().add("pos-pay-summary-box");

        ToggleGroup methodGroup = new ToggleGroup();
        ToggleButton cashMethod = paymentMethodButton("💵  Efectivo", methodGroup);
        ToggleButton cardMethod = paymentMethodButton("💳  Tarjeta", methodGroup);
        ToggleButton mixedMethod = paymentMethodButton("⇄  Mixto", methodGroup);
        cashMethod.setSelected(true);
        HBox methodsBox = new HBox(8, cashMethod, cardMethod, mixedMethod);

        CheckBox autoPrintCheck = new CheckBox("Imprimir ticket automáticamente");
        autoPrintCheck.setSelected(true);
        autoPrintCheck.getStyleClass().add("pos-pay-checkbox");

        VBox leftCol = new VBox(14, summaryBox, fieldLabel("Método de pago"), methodsBox, autoPrintCheck);
        leftCol.setPrefWidth(300);

        TextField cashField = new TextField();
        cashField.setPromptText("0.00");
        cashField.getStyleClass().add("pos-pay-amount-input");
        HBox.setHgrow(cashField, Priority.ALWAYS);
        Label dollarPrefix = new Label("$");
        dollarPrefix.getStyleClass().add("pos-pay-dollar");
        HBox cashInputBox = new HBox(6, dollarPrefix, cashField);
        cashInputBox.setAlignment(Pos.CENTER_LEFT);
        cashInputBox.getStyleClass().add("pos-pay-amount-box");

        TextField cardField = new TextField();
        cardField.setPromptText("Importe con tarjeta");
        cardField.getStyleClass().add("pos-auth-input");
        TextField referenceField = new TextField();
        referenceField.setPromptText("Referencia / autorización (opcional)");
        referenceField.getStyleClass().add("pos-auth-input");

        Label cashLbl = fieldLabel("Monto recibido");
        Label cardLbl = fieldLabel("Monto con tarjeta");
        Label refLbl = fieldLabel("Referencia de tarjeta");

        HBox quickRow = new HBox(8);
        Button exactBtn = quickAmountButton("Exacto", () -> {
            if (mixedMethod.isSelected()) {
                BigDecimal half = cart.total().divide(BigDecimal.valueOf(2), 2, RoundingMode.DOWN);
                cardField.setText(half.toPlainString());
                cashField.setText(cart.total().subtract(half).toPlainString());
            } else if (cardMethod.isSelected()) {
                cardField.setText(cart.total().toPlainString());
            } else {
                cashField.setText(cart.total().toPlainString());
            }
        });
        quickRow.getChildren().add(exactBtn);
        for (String preset : List.of("100", "200", "500")) {
            quickRow.getChildren().add(quickAmountButton("$" + preset, () -> {
                cashField.setText(preset + ".00");
                cashField.requestFocus();
                cashField.positionCaret(cashField.getText().length());
            }));
        }

        Label changeCaption = new Label("CAMBIO A ENTREGAR");
        changeCaption.getStyleClass().add("pos-change-box-caption");
        Label changeValue = new Label(money(BigDecimal.ZERO));
        changeValue.getStyleClass().add("pos-change-box-value");
        VBox changeBox = new VBox(4, changeCaption, changeValue);
        changeBox.setAlignment(Pos.CENTER);
        changeBox.getStyleClass().add("pos-change-box");

        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);

        VBox rightCol = new VBox(10, cashLbl, cashInputBox, quickRow, cardLbl, cardField, refLbl, referenceField,
                changeBox, error);
        rightCol.setPrefWidth(320);
        HBox.setHgrow(rightCol, Priority.ALWAYS);

        Runnable updatePreview = () -> {
            error.setText("");
            changeBox.getStyleClass().removeAll("pos-change-box-warn");
            try {
                if (cashMethod.isSelected()) {
                    if (cashField.getText().isBlank()) {
                        changeCaption.setText("CAMBIO A ENTREGAR");
                        changeValue.setText(money(BigDecimal.ZERO));
                        return;
                    }
                    BigDecimal cash = parseCashAmount(cashField.getText());
                    BigDecimal change = cash.subtract(cart.total());
                    if (change.signum() < 0) {
                        changeCaption.setText("MONTO FALTANTE");
                        changeValue.setText(money(change.abs()));
                        changeBox.getStyleClass().add("pos-change-box-warn");
                    } else {
                        changeCaption.setText("CAMBIO A ENTREGAR");
                        changeValue.setText(money(change));
                    }
                } else if (cardMethod.isSelected()) {
                    BigDecimal card = parseCashAmount(cardField.getText());
                    if (card.compareTo(cart.total()) == 0) {
                        changeCaption.setText("COBRO CON TARJETA");
                        changeValue.setText(money(card));
                    } else {
                        changeCaption.setText("DIFERENCIA");
                        changeValue.setText(money(cart.total().subtract(card).abs()));
                        changeBox.getStyleClass().add("pos-change-box-warn");
                    }
                } else {
                    BigDecimal card = parseCashAmount(cardField.getText());
                    BigDecimal cash = parseCashAmount(cashField.getText());
                    BigDecimal cashDue = cart.total().subtract(card);
                    if (cashDue.signum() <= 0) {
                        changeCaption.setText("PAGO MIXTO");
                        changeValue.setText("Ajustar montos");
                        changeBox.getStyleClass().add("pos-change-box-warn");
                    } else if (cash.compareTo(cashDue) < 0) {
                        changeCaption.setText("FALTAN EN EFECTIVO");
                        changeValue.setText(money(cashDue.subtract(cash)));
                        changeBox.getStyleClass().add("pos-change-box-warn");
                    } else {
                        changeCaption.setText("CAMBIO A ENTREGAR");
                        changeValue.setText(money(cash.subtract(cashDue)));
                    }
                }
            } catch (RuntimeException invalid) {
                changeCaption.setText("CAMBIO A ENTREGAR");
                changeValue.setText(money(BigDecimal.ZERO));
            }
        };

        Runnable updateFields = () -> {
            boolean showCash = cashMethod.isSelected() || mixedMethod.isSelected();
            boolean showCard = cardMethod.isSelected() || mixedMethod.isSelected();
            boolean showQuickCash = cashMethod.isSelected();
            cashLbl.setVisible(showCash);
            cashLbl.setManaged(showCash);
            cashInputBox.setVisible(showCash);
            cashInputBox.setManaged(showCash);
            quickRow.setVisible(showQuickCash || mixedMethod.isSelected());
            quickRow.setManaged(showQuickCash || mixedMethod.isSelected());
            for (int i = 1; i < quickRow.getChildren().size(); i++) {
                quickRow.getChildren().get(i).setVisible(showQuickCash);
                quickRow.getChildren().get(i).setManaged(showQuickCash);
            }
            cardLbl.setVisible(showCard);
            cardLbl.setManaged(showCard);
            cardField.setVisible(showCard);
            cardField.setManaged(showCard);
            refLbl.setVisible(showCard);
            refLbl.setManaged(showCard);
            referenceField.setVisible(showCard);
            referenceField.setManaged(showCard);
            if (cardMethod.isSelected() && cardField.getText().isBlank()) {
                cardField.setText(cart.total().toPlainString());
            }
            updatePreview.run();
        };

        methodGroup.selectedToggleProperty().addListener((o, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                oldToggle.setSelected(true);
                return;
            }
            updateFields.run();
        });
        cashField.textProperty().addListener((o, a, b) -> updatePreview.run());
        cardField.textProperty().addListener((o, a, b) -> updatePreview.run());
        updateFields.run();

        HBox columns = new HBox(20, leftCol, new Separator(javafx.geometry.Orientation.VERTICAL), rightCol);
        HBox hints = new HBox(12, keyHint("Esc", "Cancelar"), keyHint("Enter", "Confirmar"));
        hints.setAlignment(Pos.CENTER_LEFT);

        VBox content = new VBox(16, header, columns, hints);
        content.getStyleClass().add("pos-modal-container");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setPrefWidth(700);

        dialog.getDialogPane().addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.F12 || event.getCode() == KeyCode.ENTER) {
                chargeBtn.fire();
                event.consume();
            }
        });

        chargeBtn.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            try {
                List<PaymentAllocation> payments;
                if (cashMethod.isSelected()) {
                    BigDecimal tender = parseCashAmount(cashField.getText());
                    payments = List.of(new PaymentAllocation(PaymentMethod.CASH, cart.total(), tender,
                            tender.subtract(cart.total()), ""));
                } else if (cardMethod.isSelected()) {
                    BigDecimal card = parseCashAmount(cardField.getText());
                    payments = List.of(new PaymentAllocation(PaymentMethod.CARD, card, card, BigDecimal.ZERO,
                            referenceField.getText()));
                } else {
                    BigDecimal card = parseCashAmount(cardField.getText());
                    BigDecimal tender = parseCashAmount(cashField.getText());
                    BigDecimal cashDue = cart.total().subtract(card);
                    if (card.compareTo(cart.total()) >= 0 || cashDue.signum() <= 0) {
                        throw new IllegalArgumentException(
                                "El pago mixto requiere importes positivos en efectivo y tarjeta.");
                    }
                    payments = List.of(
                            new PaymentAllocation(PaymentMethod.CASH, cashDue, tender, tender.subtract(cashDue), ""),
                            new PaymentAllocation(PaymentMethod.CARD, card, card, BigDecimal.ZERO,
                                    referenceField.getText()));
                }
                List<SaleLineRequest> request = cart.lines().stream()
                        .map(line -> new SaleLineRequest(line.product().id(), line.quantity(), line.discountPercent()))
                        .toList();
                SaleReceipt result = saleService.checkoutFromSession(request, payments, idempotencyKey);
                completed[0] = new CheckoutOutcome(result, autoPrintCheck.isSelected());
                dialog.setResult(completed[0]);
                dialog.close();
            } catch (NumberFormatException exception) {
                error.setText("Ingresa importes válidos para el pago.");
            } catch (RuntimeException exception) {
                error.setText(exception.getMessage());
            }
        });

        Platform.runLater(cashField::requestFocus);
        dialog.showAndWait();
        return Optional.ofNullable(completed[0]);
    }

    private ToggleButton paymentMethodButton(String text, ToggleGroup group) {
        ToggleButton btn = new ToggleButton(text);
        btn.setToggleGroup(group);
        btn.getStyleClass().add("pos-method-toggle");
        return btn;
    }

    private Button quickAmountButton(String text, Runnable action) {
        Button btn = new Button(text);
        btn.getStyleClass().add("pos-quick-amount");
        btn.setOnAction(e -> action.run());
        return btn;
    }

    private HBox summaryRow(String label, String value, String valueStyle) {
        Label l = new Label(label);
        l.getStyleClass().add("pos-pay-row-label");
        Label v = new Label(value);
        v.getStyleClass().add(valueStyle);
        HBox row = new HBox(l, spacer(), v);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private void completeUiAfterSale(SaleReceipt receipt, boolean autoPrint) {
        cart.clear();
        idempotencyKey = SaleService.newIdempotencyKey();
        refreshCashStatus();
        loadCatalogCards();
        if (autoPrint) {
            tryPrintReceipt(receipt);
        }
        showReceipt(receipt);
        barcodeField.requestFocus();
    }

    private void tryPrintReceipt(SaleReceipt receipt) {
        try {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null)
                return;
            var ticket = settingsService.ticketConfiguration();
            Label printable = new Label(ReceiptRenderer.asText(receipt, ticket));
            printable.setStyle("-fx-font-family: Monospaced; -fx-font-size: 9px;");
            if (job.printPage(printable))
                job.endJob();
            else
                job.cancelJob();
        } catch (RuntimeException ignored) {
            // Si no hay impresora predeterminada, el usuario conserva la vista previa y
            // exportación HTML.
        }
    }

    // --- Operaciones de Caja desde POS ---

    private void cashMovementDialog(boolean withdrawal) {
        if (!requireOpenCashTurn())
            return;
        TextField amount = new TextField();
        amount.setPromptText("0.00");
        amount.getStyleClass().add("pos-auth-input");
        TextField concept = new TextField();
        concept.setPromptText(withdrawal ? "Motivo obligatorio del retiro" : "Concepto obligatorio de la entrada");
        concept.getStyleClass().add("pos-auth-input");
        TextArea notes = new TextArea();
        notes.setPromptText("Observaciones opcionales");
        notes.setPrefRowCount(2);
        Label error = new Label();
        error.getStyleClass().add("error-text");

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle(withdrawal ? "Retiro de efectivo" : "Entrada de efectivo");
        applyDialogStyles(dialog);

        VBox header = modalHeader(withdrawal ? "↑" : "↓",
                withdrawal ? "Retiro de Efectivo" : "Entrada de Efectivo",
                withdrawal ? "F7" : "F6", () -> {
                    dialog.setResult(null);
                    dialog.close();
                });
        VBox form = new VBox(10, header,
                fieldLabel("Importe en efectivo ($)"), amount,
                fieldLabel(withdrawal ? "Motivo del retiro" : "Concepto de la entrada"), concept,
                fieldLabel("Observaciones"), notes, error);
        form.getStyleClass().add("pos-modal-container");
        form.setPrefWidth(440);

        ButtonType saveType = new ButtonType(withdrawal
                ? (AccessControlService.canAuthorizePosOverrides() ? "Registrar retiro" : "Continuar a autorización")
                : "Registrar entrada", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, saveType);
        Button cancelBtn = (Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelBtn.setText("Cancelar");
        cancelBtn.getStyleClass().add("pos-modal-cancel");
        Button save = (Button) dialog.getDialogPane().lookupButton(saveType);
        save.getStyleClass().add("pos-modal-primary");
        dialog.getDialogPane().setContent(form);

        save.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            try {
                BigDecimal value = parseCashAmount(amount.getText());
                if (concept.getText().isBlank())
                    throw new IllegalArgumentException("El concepto o motivo es obligatorio.");
                if (withdrawal) {
                    String details = "importe=" + value.toPlainString() + "; motivo=" + concept.getText().trim();
                    if (requestAuthorization("CASH_OUT", null, details).isEmpty())
                        return;
                    cashService.cashOut(value, concept.getText(), notes.getText());
                } else {
                    cashService.cashIn(value, concept.getText(), notes.getText());
                }
                dialog.setResult(saveType);
                dialog.close();
                refreshCashStatus();
                scanFeedback.setText(withdrawal ? "Retiro registrado y auditado." : "Entrada de efectivo registrada.");
            } catch (RuntimeException failure) {
                error.setText(
                        failure.getMessage() == null ? "No se pudo registrar el movimiento." : failure.getMessage());
            }
        });
        Platform.runLater(amount::requestFocus);
        dialog.showAndWait();
    }

    private void cutXFromPos() {
        if (!requireOpenCashTurn())
            return;
        try {
            var report = cashService.cutX();
            TextArea detail = new TextArea(report.snapshotJson());
            detail.setEditable(false);
            detail.setWrapText(true);
            detail.setPrefColumnCount(72);
            detail.setPrefRowCount(20);
            Alert result = new Alert(Alert.AlertType.INFORMATION);
            result.initOwner(ownerWindow());
            result.setTitle("Corte X generado");
            result.setHeaderText(report.folio() + " · El turno sigue abierto");
            result.getDialogPane().setContent(detail);
            result.getButtonTypes().setAll(ButtonType.OK);
            result.setResizable(true);
            result.showAndWait();
            refreshCashStatus();
        } catch (RuntimeException failure) {
            showError("No se pudo generar corte X: " + failure.getMessage());
        }
    }

    private void cutZFromPos(boolean shiftHandover) {
        if (!requireOpenCashTurn())
            return;
        if (!cart.isEmpty()) {
            showError("Resuelve o cancela la venta actual antes de cerrar la caja.");
            return;
        }
        var state = cashService.snapshot().orElseThrow(() -> new IllegalStateException("No hay un turno abierto."));
        var denominations = cashService.denominations();
        var fields = new ArrayList<TextField>();
        VBox rows = new VBox(6);
        Label summaryTotalLabel = new Label();
        summaryTotalLabel.getStyleClass().add("pos-pay-total-value");
        Label error = new Label();
        error.getStyleClass().add("error-text");

        Runnable recalculate = () -> {
            BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            try {
                for (int i = 0; i < fields.size(); i++) {
                    String text = fields.get(i).getText().trim();
                    int count = text.isEmpty() ? 0 : Integer.parseInt(text);
                    total = total.add(denominations.get(i).value().multiply(BigDecimal.valueOf(count)));
                }
                BigDecimal delta = total.subtract(state.expectedCash());
                summaryTotalLabel.setText("Contado: " + money(total) + " · "
                        + (delta.signum() < 0 ? "Faltante " : delta.signum() > 0 ? "Sobrante " : "Exacto ")
                        + money(delta.abs()));
                error.setText("");
            } catch (NumberFormatException invalid) {
                summaryTotalLabel.setText("Conteo no válido");
                error.setText("Usa cantidades enteras no negativas.");
            }
        };

        for (var denomination : denominations) {
            TextField count = new TextField();
            count.setPromptText("0");
            count.setPrefWidth(85);
            count.setTextFormatter(new TextFormatter<String>(
                    change -> change.getControlNewText().matches("\\d{0,6}") ? change : null));
            count.textProperty().addListener((o, a, b) -> recalculate.run());
            fields.add(count);
            Label denomLbl = new Label(denomination.label());
            denomLbl.setPrefWidth(140);
            Label valLbl = new Label(money(denomination.value()));
            valLbl.setPrefWidth(90);
            HBox row = new HBox(10, denomLbl, valLbl, count, new Label("pzas."));
            row.setAlignment(Pos.CENTER_LEFT);
            rows.getChildren().add(row);
        }

        TextArea notes = new TextArea();
        notes.setPromptText("Obligatorio si existe sobrante o faltante");
        notes.setPrefRowCount(2);
        ScrollPane scroll = new ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(280);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle(shiftHandover ? "Cambio de turno · Corte Z" : "Arqueo y cierre Z");
        applyDialogStyles(dialog);

        VBox header = modalHeader(shiftHandover ? "⇄" : "✓",
                shiftHandover ? "Cambio de Turno (Corte Z)" : "Arqueo y Corte Z",
                "F9", () -> {
                    dialog.setResult(null);
                    dialog.close();
                });
        Label info = new Label("Turno " + state.session().folio() + " · Efectivo esperado: "
                + money(state.expectedCash())
                + (shiftHandover
                        ? "\nAl confirmar el cierre Z se cerrará tu sesión para que el siguiente cajero inicie turno."
                        : ""));
        info.setWrapText(true);
        info.getStyleClass().add("pos-modal-subtitle");

        VBox content = new VBox(10, header, info, scroll, summaryTotalLabel, notes, error);
        content.getStyleClass().add("pos-modal-container");
        content.setPrefWidth(520);

        ButtonType closeType = new ButtonType(shiftHandover ? "Cerrar turno y salir" : "Confirmar Corte Z",
                ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, closeType);
        Button cancelBtn = (Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelBtn.setText("Cancelar");
        cancelBtn.getStyleClass().add("pos-modal-cancel");
        Button close = (Button) dialog.getDialogPane().lookupButton(closeType);
        close.getStyleClass().add("pos-modal-primary");
        dialog.getDialogPane().setContent(content);
        recalculate.run();

        close.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            try {
                var counts = new ArrayList<CashCountLine>();
                BigDecimal counted = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                for (int i = 0; i < denominations.size(); i++) {
                    int quantity = Integer.parseInt(fields.get(i).getText().isBlank() ? "0" : fields.get(i).getText());
                    var d = denominations.get(i);
                    var line = new CashCountLine(d.denominationCode(), d.label(), d.value(), quantity);
                    counts.add(line);
                    counted = counted.add(line.subtotal());
                }
                BigDecimal difference = counted.subtract(state.expectedCash());
                if (difference.signum() != 0 && notes.getText().isBlank()) {
                    throw new IllegalArgumentException("Describe el sobrante o faltante antes de cerrar.");
                }
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        "Esperado: " + money(state.expectedCash())
                                + "\nContado: " + money(counted)
                                + "\nDiferencia: " + money(difference)
                                + "\n\nEl cierre es definitivo."
                                + (shiftHandover ? " Se cerrará la sesión al finalizar." : ""),
                        ButtonType.CANCEL, ButtonType.OK);
                confirm.initOwner(ownerWindow());
                confirm.setTitle("Confirmar corte Z");
                if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty())
                    return;

                var report = cashService.closeZ(counts, notes.getText());
                cashTurnOpen = false;
                cashOpenLabel.setText("●");
                cashOpenLabel.getStyleClass().setAll("pos-status-dot-closed");
                cashStatusLabel.setText(report.folio() + " · Turno cerrado");
                finalizeButton.setDisable(true);
                dialog.setResult(closeType);
                dialog.close();

                showTextMessage("Corte Z completado",
                        report.folio() + "\nEsperado: " + money(report.expectedCash())
                                + "\nContado: " + money(report.countedCash())
                                + "\nDiferencia: " + money(report.difference()));
                if (shiftHandover) {
                    CurrentSession.clear();
                    NavigationManager.showLogin();
                }
            } catch (RuntimeException failure) {
                error.setText(failure.getMessage() == null ? "No se pudo cerrar el turno." : failure.getMessage());
            }
        });
        dialog.showAndWait();
    }

    private void showCashMovements() {
        try {
            var state = cashService.snapshot().orElseThrow(() -> new IllegalStateException("No hay turno abierto."));
            String text = state.movements().reversed().stream()
                    .map(m -> m.occurredAt().format(DateTimeFormatter.ofPattern("dd/MM HH:mm:ss"))
                            + "  " + m.type() + "  " + money(m.amount()) + "  " + m.concept())
                    .collect(Collectors.joining("\n"));
            TextArea area = new TextArea(text.isBlank() ? "Este turno todavía no tiene movimientos." : text);
            area.setEditable(false);
            area.setWrapText(true);
            area.setPrefColumnCount(64);
            area.setPrefRowCount(16);
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(ownerWindow());
            alert.setTitle("Movimientos · " + state.session().folio());
            alert.setHeaderText("Turno " + state.session().folio() + " · Esperado: " + money(state.expectedCash()));
            alert.getDialogPane().setContent(area);
            alert.getButtonTypes().setAll(ButtonType.OK);
            alert.setResizable(true);
            alert.showAndWait();
        } catch (RuntimeException failure) {
            showError("No se pudieron consultar movimientos: " + failure.getMessage());
        }
    }

    private boolean requireOpenCashTurn() {
        try {
            var session = cashService.currentForCurrentUser();
            if (session.isEmpty()) {
                cashTurnOpen = false;
                showError("No hay un turno de caja abierto. Inicia uno desde Control de caja.");
                return false;
            }
            cashTurnOpen = true;
            return true;
        } catch (RuntimeException failure) {
            showError(failure.getMessage());
            return false;
        }
    }

    private void refreshCashStatus() {
        cashService.currentForCurrentUser().ifPresentOrElse(session -> {
            cashTurnOpen = true;
            showCashStatus(session);
        }, () -> {
            cashTurnOpen = false;
            cashOpenLabel.setText("●");
            cashOpenLabel.getStyleClass().setAll("pos-status-dot-closed");
            String userName = CurrentSession.user().map(User::displayName).orElse("Sin usuario");
            cashierLabel.setText(userName + " · " + cashService.terminalCode());
            cashStatusLabel.setText("Turno cerrado");
        });
        refreshCart();
    }

    private void showReceipt(SaleReceipt receipt) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Ticket de venta");
        dialog.setHeaderText("Venta completada · " + receipt.folio());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        Label logo = new Label("WB");
        logo.getStyleClass().add("pos-brand-mark");
        var ticket = settingsService.ticketConfiguration();
        Label business = new Label(ticket.businessName());
        business.getStyleClass().add("receipt-business");
        TextArea preview = new TextArea(ReceiptRenderer.asText(receipt, ticket));
        preview.setEditable(false);
        preview.setWrapText(false);
        preview.getStyleClass().add("receipt-preview");
        preview.setPrefColumnCount(46);
        preview.setPrefRowCount(26);
        Button export = new Button("Exportar ticket imprimible (HTML)");
        export.getStyleClass().add("pos-modal-primary");
        Label feedback = new Label();
        feedback.getStyleClass().add("success-text");
        export.setOnAction(event -> exportReceipt(receipt, dialog.getOwner(), feedback));
        HBox top = new HBox(10, logo, business);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox content = new VBox(10, top, preview, export, feedback);
        content.getStyleClass().add("receipt-dialog");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setPrefWidth(500);
        dialog.showAndWait();
    }

    private void exportReceipt(SaleReceipt receipt, Window owner, Label feedback) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Guardar ticket imprimible");
        chooser.setInitialFileName(receipt.folio() + ".html");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Ticket HTML imprimible", "*.html"));
        var file = chooser.showSaveDialog(owner);
        if (file == null)
            return;
        try {
            ticketExportService.exportHtml(receipt, file.toPath());
            feedback.setText("Ticket guardado: " + file.getAbsolutePath());
        } catch (Exception exception) {
            showError("No se pudo exportar el ticket: " + exception.getMessage());
        }
    }

    private void refreshCart() {
        SaleCartLine previous = cartList.getSelectionModel().getSelectedItem();
        cartList.getItems().setAll(cart.lines());
        if (previous != null)
            selectCartProduct(previous.product().id());
        else if (!cart.isEmpty())
            cartList.getSelectionModel().selectFirst();

        int totalUnits = cart.lines().stream()
                .map(SaleCartLine::quantity)
                .mapToInt(BigDecimal::intValue)
                .sum();
        int count = Math.max(cart.lines().size(), totalUnits);
        lineCountLabel.setText(count + (count == 1 ? " artículo" : " artículos"));

        boolean hasDiscount = cart.discountTotal().signum() > 0;
        discountBanner.setVisible(hasDiscount);
        discountBanner.setManaged(hasDiscount);
        discountLabel.setText("Descuento aplicado: −" + money(cart.discountTotal()));
        subtotalLabel.setText("Subtotal " + money(cart.subtotal()));
        totalLabel.setText(money(cart.total()));

        finalizeButton.setDisable(cart.isEmpty() || finalizing || !cashTurnOpen);
    }

    private void handleShortcut(KeyEvent event) {
        boolean typing = event.getTarget() instanceof TextInputControl;
        if (event.getCode() == KeyCode.F2) {
            catalogSearchField.requestFocus();
            catalogSearchField.selectAll();
            event.consume();
            return;
        }
        if (event.getCode() == KeyCode.F12) {
            finalizeSale();
            event.consume();
            return;
        }
        if (event.getCode() == KeyCode.F6 && !typing) {
            cashMovementDialog(false);
            event.consume();
            return;
        }
        if (event.getCode() == KeyCode.F7 && !typing) {
            cashMovementDialog(true);
            event.consume();
            return;
        }
        if (event.getCode() == KeyCode.F8 && !typing) {
            cutXFromPos();
            event.consume();
            return;
        }
        if (event.getCode() == KeyCode.F9 && !typing) {
            cutZFromPos(false);
            event.consume();
            return;
        }
        if (event.getCode() == KeyCode.ESCAPE && !typing) {
            cancelSale();
            event.consume();
            return;
        }

        // Control por teclado en los artículos del carrito: ↑/↓ selecciona, → +1, ← -1
        // (con autorización Admin), Supr quita
        if (!typing && !cart.isEmpty()) {
            if (event.getCode() == KeyCode.RIGHT) {
                stepSelectedQuantity(1);
                event.consume();
            } else if (event.getCode() == KeyCode.LEFT) {
                stepSelectedQuantity(-1);
                event.consume();
            } else if (event.getCode() == KeyCode.DELETE) {
                removeSelected();
                event.consume();
            } else if ((event.getCode() == KeyCode.UP || event.getCode() == KeyCode.DOWN) && !cartList.isFocused()) {
                int idx = cartList.getSelectionModel().getSelectedIndex();
                int next = event.getCode() == KeyCode.DOWN
                        ? Math.min(cartList.getItems().size() - 1, idx + 1)
                        : Math.max(0, idx - 1);
                cartList.getSelectionModel().select(next);
                cartList.scrollTo(next);
                cartList.requestFocus();
                event.consume();
            }
        }
    }

    // --- Utilidades de UI ---

    private VBox modalHeader(String iconText, String titleText, String badgeText, Runnable onClose) {
        Label icon = new Label(iconText);
        icon.getStyleClass().add("pos-modal-icon");
        Label title = new Label(titleText);
        title.getStyleClass().add("pos-modal-title");
        Label badge = new Label(badgeText);
        badge.getStyleClass().add("pos-badge");
        Button close = new Button("×");
        close.getStyleClass().add("pos-modal-close");
        close.setOnAction(e -> onClose.run());
        HBox row = new HBox(10, icon, title, badge, spacer(), close);
        row.setAlignment(Pos.CENTER_LEFT);
        return new VBox(8, row, new Separator());
    }

    private HBox keyHint(String key, String label) {
        Label k = new Label(key);
        k.getStyleClass().add("pos-key-hint-chip");
        Label l = new Label(label);
        l.getStyleClass().add("pos-key-hint-text");
        HBox box = new HBox(5, k, l);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private void applyDialogStyles(Dialog<?> dialog) {
        var css = getClass().getResource("/css/app.css");
        if (css != null)
            dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        dialog.getDialogPane().getStyleClass().add("pos-dialog-pane");
    }

    private Window ownerWindow() {
        return posRoot != null && posRoot.getScene() != null ? posRoot.getScene().getWindow() : null;
    }

    private boolean confirmAction(String message, String title, String header) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.OK);
        confirm.initOwner(ownerWindow());
        confirm.setTitle(title);
        confirm.setHeaderText(header);
        return confirm.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    private BigDecimal parseCashAmount(String raw) {
        try {
            BigDecimal value = new BigDecimal(raw == null ? "" : raw.trim().replace(',', '.'));
            if (value.scale() > 2 || value.precision() > 14 || value.signum() <= 0) {
                throw new IllegalArgumentException("El importe debe ser mayor que cero y usar hasta dos decimales.");
            }
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException failure) {
            throw new IllegalArgumentException("Escribe un importe válido con hasta dos decimales.");
        }
    }

    private void showTextMessage(String title, String text) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, text, ButtonType.OK);
        alert.initOwner(ownerWindow());
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.showAndWait();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK);
        if (ownerWindow() != null)
            alert.initOwner(ownerWindow());
        alert.setHeaderText("Punto de venta");
        alert.showAndWait();
    }

    private Label fieldLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("form-label");
        return label;
    }

    private String money(BigDecimal amount) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
                .format(amount.setScale(2, RoundingMode.HALF_UP));
    }

    private String quantity(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString();
    }
}

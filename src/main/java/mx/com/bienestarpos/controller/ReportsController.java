package mx.com.bienestarpos.controller;

import javafx.beans.binding.Bindings;
import javafx.concurrent.Task;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.*;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import mx.com.bienestarpos.dao.impl.SqliteReportDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.service.ReportService;
import mx.com.bienestarpos.util.ReportPreviewRenderer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ReportsController {
    private static final Logger LOGGER = Logger.getLogger(ReportsController.class.getName());
    @FXML private ComboBox<ReportDefinition> reportSelector;
    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private ComboBox<ReportFilterOption> categorySelector;
    @FXML private ComboBox<ReportFilterOption> subcategorySelector;
    @FXML private ComboBox<ReportFilterOption> userSelector;
    @FXML private ComboBox<ReportFilterOption> productSelector;
    @FXML private ComboBox<PaymentMethod> paymentSelector;
    @FXML private Spinner<Integer> resultLimit;
    @FXML private Button generateButton;
    @FXML private ProgressIndicator progressIndicator;
    @FXML private Label statusLabel;
    @FXML private Button exportButton;
    @FXML private Button exportCsvButton;

    private final ReportService reports = new ReportService(new SqliteReportDao());
    private GeneratedReport lastGenerated;

    @FXML private void initialize() {
        mx.com.bienestarpos.service.AccessControlService.require(mx.com.bienestarpos.model.Permission.REPORTS);
        reportSelector.setItems(FXCollections.observableArrayList(ReportDefinition.values()));
        reportSelector.getSelectionModel().selectFirst();
        categorySelector.getItems().add(new ReportFilterOption(null, "Todas las categorías"));
        categorySelector.getItems().addAll(new SqliteReportDao().categories());
        categorySelector.getSelectionModel().selectFirst();
        subcategorySelector.getItems().setAll(new ReportFilterOption(null, "Todas las subcategorías"));
        subcategorySelector.getSelectionModel().selectFirst(); subcategorySelector.setDisable(true);
        userSelector.getItems().add(new ReportFilterOption(null, "Todos los usuarios"));
        userSelector.getItems().addAll(new SqliteReportDao().users()); userSelector.getSelectionModel().selectFirst();
        productSelector.getItems().add(new ReportFilterOption(null, "Todos los productos"));
        productSelector.getItems().addAll(new SqliteReportDao().products()); productSelector.getSelectionModel().selectFirst();
        paymentSelector.setItems(FXCollections.observableArrayList(PaymentMethod.values()));
        resultLimit.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 1000, 20));
        categorySelector.valueProperty().addListener((observable, oldValue, value) -> updateSubcategories(value));
        reportSelector.valueProperty().addListener((observable, oldValue, value) -> updateApplicableFilters(value));
        updateApplicableFilters(reportSelector.getValue());
        progressIndicator.setVisible(false); progressIndicator.setManaged(false); exportButton.setDisable(true); exportCsvButton.setDisable(true);
    }

    private void updateSubcategories(ReportFilterOption category) {
        subcategorySelector.getItems().setAll(new ReportFilterOption(null, "Todas las subcategorías"));
        subcategorySelector.getSelectionModel().selectFirst();
        if (category == null || category.id() == null) { subcategorySelector.setDisable(true); return; }
        subcategorySelector.getItems().addAll(new SqliteReportDao().subcategories(category.id()));
        subcategorySelector.setDisable(false);
    }

    private void updateApplicableFilters(ReportDefinition definition) {
        boolean inventory = definition != null && definition.group().equals("Inventario");
        fromDate.setDisable(inventory); toDate.setDisable(inventory); userSelector.setDisable(inventory);
        paymentSelector.setDisable(inventory);
    }

    @FXML private void generate() {
        ReportDefinition definition = reportSelector.getValue();
        if (definition == null) { statusLabel.setText("Selecciona un reporte."); return; }
        ReportFilter filter = selectedFilter();
        generateButton.setDisable(true); progressIndicator.setVisible(true); progressIndicator.setManaged(true); statusLabel.setText("Consultando la base de datos y generando el reporte…");
        Task<GeneratedReport> task = new Task<>() { @Override protected GeneratedReport call() { return reports.generate(definition, filter); } };
        task.setOnSucceeded(event -> {
            lastGenerated = task.getValue(); generateButton.setDisable(false); progressIndicator.setVisible(false); progressIndicator.setManaged(false); exportButton.setDisable(false); exportCsvButton.setDisable(false);
            statusLabel.setText(lastGenerated.rows().size() + (lastGenerated.rows().size() == 1 ? " fila encontrada." : " filas encontradas."));
            showPreview(lastGenerated);
        });
        task.setOnFailed(event -> {
            generateButton.setDisable(false); progressIndicator.setVisible(false); progressIndicator.setManaged(false); exportButton.setDisable(lastGenerated == null);
            Throwable cause = task.getException(); statusLabel.setText(cause == null ? "No se pudo generar el reporte." : cause.getMessage());
            showError("No se pudo generar el reporte.", cause);
        });
        Thread worker = new Thread(task, "bienestarpos-report-generator"); worker.setDaemon(true); worker.start();
    }

    @FXML private void exportPdf() { if (lastGenerated != null) choosePdfDestination(lastGenerated, statusLabel); }
    @FXML private void exportCsv() { if (lastGenerated != null) chooseCsvDestination(lastGenerated); }

    @FXML private void clearFilters() {
        fromDate.setValue(null); toDate.setValue(null);
        categorySelector.getSelectionModel().selectFirst(); subcategorySelector.getSelectionModel().selectFirst();
        userSelector.getSelectionModel().selectFirst(); productSelector.getSelectionModel().selectFirst();
        paymentSelector.getSelectionModel().clearSelection(); resultLimit.getValueFactory().setValue(20);
        statusLabel.setText("Filtros limpiados.");
    }

    private ReportFilter selectedFilter() {
        ReportFilterOption category = categorySelector.getValue(), subcategory = subcategorySelector.getValue(), user = userSelector.getValue(), product = productSelector.getValue();
        return new ReportFilter(fromDate.getValue(), toDate.getValue(), category == null ? null : category.id(),
                subcategory == null ? null : subcategory.id(), user == null ? null : user.id(), resultLimit.getValue(),
                product == null ? null : product.id(), paymentSelector.getValue());
    }

    private void showPreview(GeneratedReport generated) {
        Window owner = generateButton.getScene().getWindow();
        Rectangle2D screenBounds = resolveScreenBounds(owner);
        double dialogWidth = Math.min(screenBounds.getWidth() - 48, Math.min(960, Math.max(640, screenBounds.getWidth() * 0.82)));
        double dialogHeight = Math.min(screenBounds.getHeight() - 48, Math.min(720, Math.max(480, screenBounds.getHeight() * 0.82)));

        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Vista previa · " + generated.definition().title());
        dialog.setResizable(true);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox pages = new VBox(16);
        pages.setAlignment(Pos.TOP_CENTER);
        pages.setStyle("-fx-padding: 18px; -fx-background-color: #E9EEF5;");
        ScrollPane scroll = new ScrollPane(pages);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportWidth(Math.max(320, dialogWidth - 48));
        scroll.setPrefViewportHeight(Math.max(240, dialogHeight - 140));
        VBox.setVgrow(scroll, Priority.ALWAYS);

        try {
            List<byte[]> rendered = ReportPreviewRenderer.renderPngPages(generated.document(), 1.0f);
            for (byte[] bytes : rendered) {
                Image image = new Image(new ByteArrayInputStream(bytes));
                ImageView page = new ImageView(image);
                page.setPreserveRatio(true);
                page.setSmooth(true);
                page.fitWidthProperty().bind(Bindings.createDoubleBinding(
                        () -> {
                            double viewportWidth = scroll.getViewportBounds().getWidth();
                            double available = viewportWidth > 0 ? viewportWidth - 40 : dialogWidth - 96;
                            return Math.max(320, Math.min(available, 1000));
                        },
                        scroll.viewportBoundsProperty()
                ));
                page.setStyle("-fx-effect: dropshadow(gaussian, rgba(15, 23, 42, 0.18), 12, 0.15, 0, 3);");
                pages.getChildren().add(page);
            }
        } catch (RuntimeException exception) {
            showError("No se pudo mostrar la vista previa.", exception);
            return;
        }

        Node chart = createChart(generated);
        if (chart != null) pages.getChildren().add(0, chart);

        Button export = new Button("Exportar PDF");
        export.getStyleClass().add("primary-button");
        Label feedback = new Label();
        feedback.getStyleClass().add("success-text");
        export.setOnAction(event -> choosePdfDestination(generated, feedback));

        HBox actions = new HBox(10, export, feedback);
        actions.setAlignment(Pos.CENTER_LEFT);
        VBox content = new VBox(9, scroll, actions);
        content.setFillWidth(true);

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setMinSize(Math.min(560, dialogWidth), Math.min(400, dialogHeight));
        dialog.getDialogPane().setPrefSize(dialogWidth, dialogHeight);

        dialog.setOnShown(event -> {
            Window dialogWindow = dialog.getDialogPane().getScene().getWindow();
            if (dialogWindow instanceof Stage stage) {
                stage.setMinWidth(Math.min(560, dialogWidth));
                stage.setMinHeight(Math.min(400, dialogHeight));
                stage.setWidth(dialogWidth);
                stage.setHeight(dialogHeight);
                stage.setX(screenBounds.getMinX() + Math.max(0, (screenBounds.getWidth() - dialogWidth) / 2));
                stage.setY(screenBounds.getMinY() + Math.max(0, (screenBounds.getHeight() - dialogHeight) / 2));
            }
        });

        dialog.showAndWait();
    }

    private Rectangle2D resolveScreenBounds(Window owner) {
        if (owner != null && !Double.isNaN(owner.getX()) && !Double.isNaN(owner.getY())) {
            List<Screen> screens = Screen.getScreensForRectangle(
                    owner.getX(), owner.getY(), Math.max(1, owner.getWidth()), Math.max(1, owner.getHeight()));
            if (!screens.isEmpty()) return screens.get(0).getVisualBounds();
        }
        return Screen.getPrimary().getVisualBounds();
    }

    private Node createChart(GeneratedReport generated) {
        ReportDefinition definition = generated.definition();
        boolean daily = definition == ReportDefinition.DAILY_SALES;
        boolean supported = daily || definition == ReportDefinition.SALES_CATEGORY
                || definition == ReportDefinition.TOP_PRODUCTS || definition == ReportDefinition.SALES_BY_CASHIER
                || definition == ReportDefinition.SALES_BY_PAYMENT;
        if (!supported || generated.rows().isEmpty()) return null;
        CategoryAxis categories = new CategoryAxis(); categories.setLabel(daily ? "Fecha" : "Grupo");
        NumberAxis values = new NumberAxis();
        boolean byQuantity = definition == ReportDefinition.TOP_PRODUCTS;
        values.setLabel(byQuantity ? "Unidades vendidas" : "Importe (MXN)");
        XYChart<String, Number> chart = daily
                ? new LineChart<>(categories, values) : new BarChart<>(categories, values);
        chart.setTitle(definition.title()); chart.setLegendVisible(false); chart.setAnimated(false);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        generated.rows().stream().limit(definition == ReportDefinition.TOP_PRODUCTS ? 15 : 100)
                .forEach(row -> series.getData().add(new XYChart.Data<>(row.item(),
                        byQuantity ? safeDouble(row.quantity()) : safeDouble(row.amount()))));
        chart.getData().add(series); chart.setPrefHeight(310); chart.setMinHeight(260);
        return chart;
    }

    private double safeDouble(java.math.BigDecimal value) { return value == null ? 0d : value.doubleValue(); }

    private void choosePdfDestination(GeneratedReport report, Label feedback) {
        FileChooser chooser = new FileChooser(); chooser.setTitle("Guardar reporte PDF");
        chooser.setInitialFileName(report.definition().id() + "-" + LocalDate.now() + ".pdf"); chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documento PDF", "*.pdf"));
        var file = chooser.showSaveDialog(generateButton.getScene().getWindow()); if (file == null) return;
        try {
            byte[] pdf = reports.exportPdf(report); Files.write(file.toPath(), pdf);
            feedback.setText("PDF guardado: " + file.getAbsolutePath()); statusLabel.setText("PDF exportado correctamente.");
        } catch (IOException | RuntimeException exception) { showError("No se pudo exportar el PDF.", exception); }
    }

    private void chooseCsvDestination(GeneratedReport report) {
        FileChooser chooser = new FileChooser(); chooser.setTitle("Guardar reporte CSV");
        chooser.setInitialFileName(report.definition().id() + "-" + LocalDate.now() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivo CSV", "*.csv"));
        var file = chooser.showSaveDialog(generateButton.getScene().getWindow()); if (file == null) return;
        try {
            Files.write(file.toPath(), reports.exportCsv(report));
            statusLabel.setText("CSV exportado correctamente: " + file.getAbsolutePath());
        } catch (IOException | RuntimeException exception) { showError("No se pudo exportar el CSV.", exception); }
    }

    private void showError(String message, Throwable exception) {
        if (exception != null) LOGGER.log(Level.SEVERE, message + " report=" + (reportSelector.getValue() == null ? "none" : reportSelector.getValue().id()), exception);
        Alert alert = new Alert(Alert.AlertType.ERROR, exception == null ? message : message + "\n" + exception.getMessage(), ButtonType.OK);
        if (generateButton.getScene() != null) alert.initOwner(generateButton.getScene().getWindow()); alert.setHeaderText("Módulo de reportes"); alert.showAndWait();
    }
}

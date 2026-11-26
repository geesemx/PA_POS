package mx.com.bienestarpos.controller;

import javafx.concurrent.Task;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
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

public class ReportsController {
    @FXML private ComboBox<ReportDefinition> reportSelector;
    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private ComboBox<ReportFilterOption> categorySelector;
    @FXML private ComboBox<ReportFilterOption> subcategorySelector;
    @FXML private ComboBox<ReportFilterOption> userSelector;
    @FXML private Spinner<Integer> resultLimit;
    @FXML private Button generateButton;
    @FXML private ProgressIndicator progressIndicator;
    @FXML private Label statusLabel;
    @FXML private Button exportButton;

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
        resultLimit.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 1000, 20));
        categorySelector.valueProperty().addListener((observable, oldValue, value) -> updateSubcategories(value));
        progressIndicator.setVisible(false); progressIndicator.setManaged(false); exportButton.setDisable(true);
    }

    private void updateSubcategories(ReportFilterOption category) {
        subcategorySelector.getItems().setAll(new ReportFilterOption(null, "Todas las subcategorías"));
        subcategorySelector.getSelectionModel().selectFirst();
        if (category == null || category.id() == null) { subcategorySelector.setDisable(true); return; }
        subcategorySelector.getItems().addAll(new SqliteReportDao().subcategories(category.id()));
        subcategorySelector.setDisable(false);
    }

    @FXML private void generate() {
        ReportDefinition definition = reportSelector.getValue();
        if (definition == null) { statusLabel.setText("Selecciona un reporte."); return; }
        ReportFilter filter = selectedFilter();
        generateButton.setDisable(true); progressIndicator.setVisible(true); progressIndicator.setManaged(true); statusLabel.setText("Consultando la base de datos y generando el reporte…");
        Task<GeneratedReport> task = new Task<>() { @Override protected GeneratedReport call() { return reports.generate(definition, filter); } };
        task.setOnSucceeded(event -> {
            lastGenerated = task.getValue(); generateButton.setDisable(false); progressIndicator.setVisible(false); progressIndicator.setManaged(false); exportButton.setDisable(false);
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

    private ReportFilter selectedFilter() {
        ReportFilterOption category = categorySelector.getValue(), subcategory = subcategorySelector.getValue(), user = userSelector.getValue();
        return new ReportFilter(fromDate.getValue(), toDate.getValue(), category == null ? null : category.id(),
                subcategory == null ? null : subcategory.id(), user == null ? null : user.id(), resultLimit.getValue());
    }

    private void showPreview(GeneratedReport generated) {
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(generateButton.getScene().getWindow()); dialog.setTitle("Vista previa · " + generated.definition().title()); dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox pages = new VBox(16); pages.setStyle("-fx-padding: 18px; -fx-background-color: #E9EEF5;");
        try {
            List<byte[]> rendered = ReportPreviewRenderer.renderPngPages(generated.document(), 1.0f);
            for (byte[] bytes : rendered) {
                Image image = new Image(new ByteArrayInputStream(bytes)); ImageView page = new ImageView(image);
                page.setPreserveRatio(true); page.setFitWidth(1000); page.setSmooth(true);
                page.setStyle("-fx-effect: dropshadow(gaussian, rgba(15, 23, 42, 0.18), 12, 0.15, 0, 3);");
                pages.getChildren().add(page);
            }
        } catch (RuntimeException exception) { showError("No se pudo mostrar la vista previa.", exception); return; }
        ScrollPane scroll = new ScrollPane(pages); scroll.setFitToWidth(true); scroll.setPrefViewportWidth(1030); scroll.setPrefViewportHeight(680);
        Button export = new Button("Exportar PDF"); export.getStyleClass().add("primary-button"); Label feedback = new Label(); feedback.getStyleClass().add("success-text");
        export.setOnAction(event -> choosePdfDestination(generated, feedback));
        dialog.getDialogPane().setContent(new VBox(9, scroll, new javafx.scene.layout.HBox(10, export, feedback)));
        dialog.getDialogPane().setPrefWidth(1080); dialog.showAndWait();
    }

    private void choosePdfDestination(GeneratedReport report, Label feedback) {
        FileChooser chooser = new FileChooser(); chooser.setTitle("Guardar reporte PDF");
        chooser.setInitialFileName(report.definition().id() + "-" + LocalDate.now() + ".pdf"); chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documento PDF", "*.pdf"));
        var file = chooser.showSaveDialog(generateButton.getScene().getWindow()); if (file == null) return;
        try {
            byte[] pdf = reports.exportPdf(report); Files.write(file.toPath(), pdf);
            feedback.setText("PDF guardado: " + file.getAbsolutePath()); statusLabel.setText("PDF exportado correctamente.");
        } catch (IOException | RuntimeException exception) { showError("No se pudo exportar el PDF.", exception); }
    }

    private void showError(String message, Throwable exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR, exception == null ? message : message + "\n" + exception.getMessage(), ButtonType.OK);
        if (generateButton.getScene() != null) alert.initOwner(generateButton.getScene().getWindow()); alert.setHeaderText("Módulo de reportes"); alert.showAndWait();
    }
}

package mx.com.bienestarpos.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import mx.com.bienestarpos.dao.impl.SqliteAnalyticsDao;
import mx.com.bienestarpos.model.AnalyticsFilter;
import mx.com.bienestarpos.model.AnalyticsSnapshot;
import mx.com.bienestarpos.model.ProductAnalysis;
import mx.com.bienestarpos.service.AnalyticsService;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;

public class AnalyticsController {
    @FXML private DatePicker fromDate, toDate;
    @FXML private Label statusLabel, grossSalesValue, returnsValue, netSalesValue, transactionCountValue, stockAlertCountValue;
    @FXML private Label summaryLabel, recommendationCountLabel, chartEmptyLabel;
    @FXML private LineChart<String, Number> salesChart;
    @FXML private TableView<ProductAnalysis> productsTable;
    @FXML private TableColumn<ProductAnalysis, String> codeColumn, nameColumn, recommendationColumn;
    @FXML private TableColumn<ProductAnalysis, BigDecimal> stockColumn, minimumColumn, soldColumn, coverageColumn, suggestedColumn;
    private final AnalyticsService service = new AnalyticsService(new SqliteAnalyticsDao());
    private final NumberFormat money = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"));

    @FXML private void initialize() {
        mx.com.bienestarpos.service.AccessControlService.require(mx.com.bienestarpos.model.Permission.ANALYTICS);
        codeColumn.setCellValueFactory(new PropertyValueFactory<>("code")); nameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        stockColumn.setCellValueFactory(new PropertyValueFactory<>("stock")); minimumColumn.setCellValueFactory(new PropertyValueFactory<>("minimumStock"));
        soldColumn.setCellValueFactory(new PropertyValueFactory<>("quantitySold")); coverageColumn.setCellValueFactory(new PropertyValueFactory<>("coverageDays"));
        suggestedColumn.setCellValueFactory(new PropertyValueFactory<>("suggestedPurchase")); recommendationColumn.setCellValueFactory(new PropertyValueFactory<>("recommendation"));
        setFormatters();
        productsTable.setRowFactory(table -> new javafx.scene.control.TableRow<>() {
            @Override protected void updateItem(ProductAnalysis item, boolean empty) {
                super.updateItem(item, empty); getStyleClass().removeAll("analytics-alert-row", "analytics-critical-row");
                if (!empty && item != null) {
                    if (item.stock().signum() == 0) getStyleClass().add("analytics-critical-row");
                    else if (item.stock().compareTo(item.minimumStock()) <= 0) getStyleClass().add("analytics-alert-row");
                }
            }
        });
        salesChart.setLegendVisible(false); chartEmptyLabel.setVisible(false); chartEmptyLabel.setManaged(false);
    }

    private void setFormatters() {
        stockColumn.setCellFactory(column -> decimalCell(false)); minimumColumn.setCellFactory(column -> decimalCell(false)); soldColumn.setCellFactory(column -> decimalCell(false));
        suggestedColumn.setCellFactory(column -> decimalCell(true));
        coverageColumn.setCellFactory(column -> new javafx.scene.control.TableCell<>() { @Override protected void updateItem(BigDecimal value, boolean empty) { super.updateItem(value, empty); setText(empty ? null : value == null ? "Sin datos" : value.stripTrailingZeros().toPlainString() + " días"); } });
        recommendationColumn.setCellFactory(column -> new javafx.scene.control.TableCell<>() { @Override protected void updateItem(String value, boolean empty) { super.updateItem(value, empty); if (empty || getIndex() >= productsTable.getItems().size()) { setText(null); setTooltip(null); } else { ProductAnalysis item = productsTable.getItems().get(getIndex()); setText(value + " · " + item.dataQuality()); setTooltip(new javafx.scene.control.Tooltip(item.dataQuality() + "\n" + item.rotation())); } } });
    }
    private javafx.scene.control.TableCell<ProductAnalysis, BigDecimal> decimalCell(boolean includeUnit) {
        return new javafx.scene.control.TableCell<>() { @Override protected void updateItem(BigDecimal value, boolean empty) { super.updateItem(value, empty); if (empty || value == null) setText(null); else { ProductAnalysis item = getTableRow() == null ? null : getTableRow().getItem(); setText(value.stripTrailingZeros().toPlainString() + (includeUnit && item != null ? " " + item.unit() : "")); } } };
    }

    @FXML private void lastThirtyDays() { toDate.setValue(LocalDate.now()); fromDate.setValue(LocalDate.now().minusDays(29)); analyze(); }

    @FXML private void analyze() {
        statusLabel.setText("Consultando ventas, devoluciones y existencias…");
        try { render(service.analyze(new AnalyticsFilter(fromDate.getValue(), toDate.getValue()))); }
        catch (RuntimeException exception) { statusLabel.setText(exception.getMessage()); new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR, exception.getMessage()).showAndWait(); }
    }

    private void render(AnalyticsSnapshot snapshot) {
        grossSalesValue.setText(money.format(snapshot.grossSales())); returnsValue.setText(money.format(snapshot.returnedAmount()));
        netSalesValue.setText(money.format(snapshot.netSales())); transactionCountValue.setText(Long.toString(snapshot.transactionCount()));
        long alerts = snapshot.products().stream().filter(p -> p.stock().compareTo(p.minimumStock()) <= 0).count();
        stockAlertCountValue.setText(Long.toString(alerts)); productsTable.setItems(FXCollections.observableArrayList(snapshot.products()));
        recommendationCountLabel.setText(snapshot.products().size() + (snapshot.products().size() == 1 ? " producto" : " productos"));
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        snapshot.trend().forEach(point -> series.getData().add(new XYChart.Data<>(point.day().toString(), point.sales().doubleValue())));
        salesChart.getData().setAll(series); boolean empty = series.getData().isEmpty(); chartEmptyLabel.setVisible(empty); chartEmptyLabel.setManaged(empty);
        String best = snapshot.products().stream().filter(p -> p.quantitySold().signum() > 0).max(java.util.Comparator.comparing(ProductAnalysis::quantitySold)).map(ProductAnalysis::name).orElse("Sin ventas observadas");
        String lowRotation = snapshot.products().stream().filter(p -> p.rotation().equals("Sin ventas en el periodo")).count() + " producto(s) sin ventas registradas";
        String stockActions = alerts == 0 ? "Sin alertas de mínimo configurado" : alerts + " producto(s) en el mínimo o agotados";
        String period = snapshot.fromDate() == null || snapshot.toDate() == null ? "El intervalo completo no está delimitado; cobertura y demanda no se estiman." : "Periodo " + snapshot.fromDate() + " a " + snapshot.toDate() + ". Venta neta calculada como cobros completados menos devoluciones registradas.";
        summaryLabel.setText("Más vendido por unidades: " + best + ". " + lowRotation + ". " + stockActions + ". " + period);
        statusLabel.setText("Análisis con " + snapshot.transactionCount() + " ventas y " + snapshot.products().size() + " productos activos; datos consultados de SQLite.");
    }
}

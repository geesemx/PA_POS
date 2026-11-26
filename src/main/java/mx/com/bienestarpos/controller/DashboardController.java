package mx.com.bienestarpos.controller;

import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import mx.com.bienestarpos.model.DashboardSnapshot;

import java.text.NumberFormat;
import java.util.Locale;

public class DashboardController {
    @FXML private Label todaySalesValue;
    @FXML private Label saleCountValue;
    @FXML private Label productCountValue;
    @FXML private Label lowStockValue;
    @FXML private Label outOfStockValue;
    @FXML private LineChart<String, Number> salesChart;
    @FXML private Label chartEmptyState;
    @FXML private TableView<DashboardSnapshot.TopProduct> topProductsTable;
    @FXML private TableView<DashboardSnapshot.RecentSale> recentSalesTable;
    @FXML private TableView<DashboardSnapshot.InventoryAlert> inventoryAlertsTable;
    @FXML private Label topProductsEmpty;
    @FXML private Label recentSalesEmpty;
    @FXML private Label inventoryAlertsEmpty;

    @FXML
    private void initialize() {
        topProductsTable.setPlaceholder(topProductsEmpty);
        recentSalesTable.setPlaceholder(recentSalesEmpty);
        inventoryAlertsTable.setPlaceholder(inventoryAlertsEmpty);
        setProperty(topProductsTable.getColumns().get(0), "name");
        setProperty(topProductsTable.getColumns().get(1), "quantity");
        setProperty(recentSalesTable.getColumns().get(0), "ticket");
        setProperty(recentSalesTable.getColumns().get(1), "time");
        setProperty(recentSalesTable.getColumns().get(2), "total");
        setProperty(inventoryAlertsTable.getColumns().get(0), "product");
        setProperty(inventoryAlertsTable.getColumns().get(1), "detail");
    }

    public void setSnapshot(DashboardSnapshot snapshot) {
        todaySalesValue.setText(snapshot.todaySales() == null ? "—" : currency(snapshot.todaySales()));
        saleCountValue.setText(count(snapshot.saleCount()));
        productCountValue.setText(count(snapshot.productCount()));
        lowStockValue.setText(count(snapshot.lowStockCount()));
        outOfStockValue.setText(count(snapshot.outOfStockCount()));
        chartEmptyState.setVisible(snapshot.sales().isEmpty());
        chartEmptyState.setManaged(snapshot.sales().isEmpty());
        chartEmptyState.setText("Aún no hay ventas para graficar");
        topProductsTable.getItems().setAll(snapshot.topProducts());
        recentSalesTable.getItems().setAll(snapshot.recentSales());
        inventoryAlertsTable.getItems().setAll(snapshot.inventoryAlerts());
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        snapshot.sales().forEach(point -> series.getData().add(new XYChart.Data<>(point.label(), point.amount().doubleValue())));
        salesChart.getData().setAll(series);
    }

    private void setProperty(TableColumn<?, ?> column, String propertyName) {
        column.setCellValueFactory(new PropertyValueFactory<>(propertyName));
    }

    private String count(Long value) { return value == null ? "—" : NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX")).format(value); }
    private String currency(java.math.BigDecimal value) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(value);
    }
}

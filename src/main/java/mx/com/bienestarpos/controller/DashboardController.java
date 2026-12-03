package mx.com.bienestarpos.controller;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.util.Duration;
import javafx.util.StringConverter;
import mx.com.bienestarpos.model.DashboardSnapshot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

public class DashboardController {
    @FXML private Label todayDateLabel;
    @FXML private Label lastUpdatedLabel;
    @FXML private Label heroSubtitleLabel;
    @FXML private Label todaySalesValue;
    @FXML private Label todaySalesFoot;
    @FXML private Label saleCountValue;
    @FXML private Label saleCountFoot;
    @FXML private Label productCountValue;
    @FXML private Label lowStockValue;
    @FXML private Label outOfStockValue;
    @FXML private Label avgTicketChip;
    @FXML private Label topProductsCountChip;
    @FXML private Label recentSalesCountChip;
    @FXML private Label alertsCountChip;
    @FXML private AreaChart<String, Number> salesChart;
    @FXML private NumberAxis salesYAxis;
    @FXML private Label chartEmptyState;
    @FXML private TableView<DashboardSnapshot.TopProduct> topProductsTable;
    @FXML private TableView<DashboardSnapshot.RecentSale> recentSalesTable;
    @FXML private TableView<DashboardSnapshot.InventoryAlert> inventoryAlertsTable;
    @FXML private Label topProductsEmpty;
    @FXML private Label recentSalesEmpty;
    @FXML private Label inventoryAlertsEmpty;

    private Consumer<String> navigator = target -> { };
    private Runnable onRefresh = () -> { };

    public void setNavigator(Consumer<String> navigator) {
        this.navigator = navigator == null ? target -> { } : navigator;
    }

    public void setOnRefresh(Runnable onRefresh) {
        this.onRefresh = onRefresh == null ? () -> { } : onRefresh;
    }

    @FXML
    private void initialize() {
        Locale esMx = Locale.forLanguageTag("es-MX");
        String formattedDate = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, dd 'de' MMMM yyyy", esMx));
        if (!formattedDate.isEmpty()) {
            formattedDate = Character.toUpperCase(formattedDate.charAt(0)) + formattedDate.substring(1);
        }
        todayDateLabel.setText(formattedDate);
        if (salesYAxis != null) {
            NumberFormat axisMoney = NumberFormat.getCurrencyInstance(esMx);
            axisMoney.setMaximumFractionDigits(0);
            salesYAxis.setTickLabelFormatter(new StringConverter<>() {
                @Override public String toString(Number value) {
                    return value == null ? "" : axisMoney.format(value.doubleValue());
                }
                @Override public Number fromString(String text) { return 0; }
            });
        }

        topProductsTable.setPlaceholder(topProductsEmpty);
        recentSalesTable.setPlaceholder(recentSalesEmpty);
        inventoryAlertsTable.setPlaceholder(inventoryAlertsEmpty);

        topProductsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        recentSalesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        inventoryAlertsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        setProperty(topProductsTable.getColumns().get(0), "name");
        @SuppressWarnings("unchecked")
        TableColumn<DashboardSnapshot.TopProduct, Object> topQtyCol =
                (TableColumn<DashboardSnapshot.TopProduct, Object>) topProductsTable.getColumns().get(1);
        setProperty(topQtyCol, "quantity");
        topQtyCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Object item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); setText(null); return; }
                String text = item instanceof Number n ? count(n.longValue()) : item.toString();
                Label pill = new Label(text);
                pill.getStyleClass().add("dash-qty-pill");
                setGraphic(pill);
                setText(null);
                setAlignment(Pos.CENTER);
            }
        });

        setProperty(recentSalesTable.getColumns().get(0), "ticket");
        setProperty(recentSalesTable.getColumns().get(1), "time");
        @SuppressWarnings("unchecked")
        TableColumn<DashboardSnapshot.RecentSale, Object> totalCol =
                (TableColumn<DashboardSnapshot.RecentSale, Object>) recentSalesTable.getColumns().get(2);
        setProperty(totalCol, "total");
        totalCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Object item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setGraphic(null); return; }
                String text = item instanceof BigDecimal amount ? currency(amount) : item.toString();
                setText(text);
                setAlignment(Pos.CENTER_RIGHT);
                getStyleClass().removeAll("dash-sale-total-cell");
                getStyleClass().add("dash-sale-total-cell");
            }
        });

        setProperty(inventoryAlertsTable.getColumns().get(0), "product");
        @SuppressWarnings("unchecked")
        TableColumn<DashboardSnapshot.InventoryAlert, String> alertCol =
                (TableColumn<DashboardSnapshot.InventoryAlert, String>) inventoryAlertsTable.getColumns().get(1);
        setProperty(alertCol, "detail");
        alertCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); setText(null); return; }
                Label badge = new Label(item);
                badge.getStyleClass().add("pos-stock-pill");
                boolean isOut = item.toLowerCase(Locale.ROOT).contains("agotad") || item.startsWith("0 ");
                badge.getStyleClass().add(isOut ? "pos-stock-pill-out" : "pos-stock-pill-low");
                setGraphic(badge);
                setText(null);
                setAlignment(Pos.CENTER_RIGHT);
            }
        });
    }

    public void setSnapshot(DashboardSnapshot snapshot) {
        todaySalesValue.setText(snapshot.todaySales() == null ? "—" : currency(snapshot.todaySales()));
        saleCountValue.setText(count(snapshot.saleCount()));
        productCountValue.setText(count(snapshot.productCount()));
        lowStockValue.setText(count(snapshot.lowStockCount()));
        outOfStockValue.setText(count(snapshot.outOfStockCount()));

        boolean hasSales = snapshot.saleCount() != null && snapshot.saleCount() > 0 && snapshot.todaySales() != null;
        todaySalesFoot.setText(hasSales ? "Ingresos completados hoy" : "Sin ventas registradas hoy");
        saleCountFoot.setText(hasSales ? "Tickets emitidos hoy" : "Esperando primera venta");

        if (hasSales) {
            BigDecimal avg = snapshot.todaySales().divide(BigDecimal.valueOf(snapshot.saleCount()), 2, RoundingMode.HALF_UP);
            avgTicketChip.setText("Ticket prom. " + currency(avg));
            avgTicketChip.setVisible(true);
            avgTicketChip.setManaged(true);
        } else {
            avgTicketChip.setVisible(false);
            avgTicketChip.setManaged(false);
        }

        chartEmptyState.setVisible(snapshot.sales().isEmpty());
        chartEmptyState.setManaged(snapshot.sales().isEmpty());
        chartEmptyState.setText("Aún no hay ventas registradas hoy para graficar");

        topProductsTable.getItems().setAll(snapshot.topProducts());
        recentSalesTable.getItems().setAll(snapshot.recentSales());
        inventoryAlertsTable.getItems().setAll(snapshot.inventoryAlerts());

        topProductsCountChip.setText(String.valueOf(snapshot.topProducts().size()));
        recentSalesCountChip.setText(String.valueOf(snapshot.recentSales().size()));
        alertsCountChip.setText(String.valueOf(snapshot.inventoryAlerts().size()));

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        snapshot.sales().forEach(point -> series.getData().add(new XYChart.Data<>(point.label(), point.amount().doubleValue())));
        salesChart.getData().setAll(series);
        for (XYChart.Data<String, Number> data : series.getData()) {
            if (data.getNode() != null && data.getYValue() != null) {
                Tooltip tip = new Tooltip(data.getXValue() + " · " + currency(BigDecimal.valueOf(data.getYValue().doubleValue())));
                tip.setShowDelay(Duration.millis(120));
                Tooltip.install(data.getNode(), tip);
            }
        }
        if (lastUpdatedLabel != null) {
            lastUpdatedLabel.setText("Actualizado " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        }
    }

    @FXML private void refreshDashboard() { onRefresh.run(); }
    @FXML private void openPos() { navigator.accept("pos"); }
    @FXML private void openCash() { navigator.accept("cash"); }
    @FXML private void openReports() { navigator.accept("reports"); }
    @FXML private void openAnalytics() { navigator.accept("analytics"); }
    @FXML private void openSales() { navigator.accept("sales"); }
    @FXML private void openProducts() { navigator.accept("products"); }
    @FXML private void openInventory() { navigator.accept("inventory"); }

    private void setProperty(TableColumn<?, ?> column, String propertyName) {
        column.setCellValueFactory(new PropertyValueFactory<>(propertyName));
    }

    private String count(Long value) {
        return value == null ? "—" : NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX")).format(value);
    }

    private String currency(BigDecimal value) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).format(value);
    }
}

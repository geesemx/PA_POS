package mx.com.bienestarpos.model;

public enum ReportDefinition {
    INVENTORY_GENERAL("inventory-general", "Inventario general", "Inventario", "/reports/inventory/inventory-general.jrxml", "/reports/sql/inventory/inventory-general.sql"),
    INVENTORY_CATEGORY("inventory-category", "Inventario por categoría", "Inventario", "/reports/inventory/inventory-category.jrxml", "/reports/sql/inventory/inventory-category.sql"),
    INVENTORY_SUBCATEGORY("inventory-subcategory", "Inventario por subcategoría", "Inventario", "/reports/inventory/inventory-subcategory.jrxml", "/reports/sql/inventory/inventory-subcategory.sql"),
    LOW_STOCK("low-stock", "Productos con bajo stock", "Inventario", "/reports/inventory/low-stock.jrxml", "/reports/sql/inventory/low-stock.sql"),
    DAILY_SALES("daily-sales", "Ventas diarias", "Ventas", "/reports/sales/daily-sales.jrxml", "/reports/sql/sales/daily-sales.sql"),
    SALES_PERIOD("sales-period", "Ventas por periodo", "Ventas", "/reports/sales/sales-period.jrxml", "/reports/sql/sales/sales-period.sql"),
    SALES_CATEGORY("sales-category", "Ventas por categoría", "Ventas", "/reports/sales/sales-category.jrxml", "/reports/sql/sales/sales-category.sql"),
    TOP_PRODUCTS("top-products", "Productos más vendidos", "Ventas", "/reports/sales/top-products.jrxml", "/reports/sql/sales/top-products.sql"),
    SALES_BY_CASHIER("sales-by-cashier", "Ventas por cajero", "Ventas", "/reports/sales/daily-sales.jrxml", "/reports/sql/sales/sales-by-cashier.sql"),
    SALES_BY_PAYMENT("sales-by-payment", "Ventas por método de pago", "Ventas", "/reports/sales/daily-sales.jrxml", "/reports/sql/sales/sales-by-payment.sql"),
    RETURNS_PERIOD("returns-period", "Devoluciones por periodo", "Devoluciones", "/reports/returns/returns-period.jrxml", "/reports/sql/returns/returns-period.sql"),
    RETURNED_PRODUCTS("returned-products", "Productos devueltos", "Devoluciones", "/reports/returns/returned-products.jrxml", "/reports/sql/returns/returned-products.sql"),
    RETURN_DETAILS("return-details", "Detalle de devoluciones", "Devoluciones", "/reports/sales/daily-sales.jrxml", "/reports/sql/returns/return-details.sql"),
    INCOME_PERIOD("income-period", "Ingresos por periodo", "Resumen ejecutivo", "/reports/executive/income-period.jrxml", "/reports/sql/executive/income-period.sql"),
    MONTHLY_COMPARISON("monthly-comparison", "Comparativo mensual", "Resumen ejecutivo", "/reports/executive/monthly-comparison.jrxml", "/reports/sql/executive/monthly-comparison.sql"),
    GENERAL_STATISTICS("general-statistics", "Estadísticas generales", "Resumen ejecutivo", "/reports/executive/general-statistics.jrxml", "/reports/sql/executive/general-statistics.sql");

    private final String id, title, group, templatePath, queryPath;
    ReportDefinition(String id, String title, String group, String templatePath, String queryPath) {
        this.id = id; this.title = title; this.group = group; this.templatePath = templatePath; this.queryPath = queryPath;
    }
    public String id() { return id; }
    public String title() { return title; }
    public String group() { return group; }
    public String templatePath() { return templatePath; }
    public String queryPath() { return queryPath; }
    @Override public String toString() { return group + " · " + title; }
}

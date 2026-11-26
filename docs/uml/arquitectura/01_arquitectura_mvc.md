# Arquitectura por capas (MVC)

Diagrama de dependencias observadas en `Main`, controladores, servicios, interfaces DAO e implementaciones SQLite. Las FXML/CSS son recursos de presentación; los DAO usan `DatabaseConnection` y SQL/JDBC.

```mermaid
flowchart TB
    subgraph Arranque[Arranque]
        Main[Main]
        Initializer[DatabaseInitializer]
        Seed[CatalogSeed]
        Navigation[NavigationManager]
        Main --> Initializer
        Main --> Seed
        Main --> Navigation
        Main --> Connection
    end

    subgraph Vista[View - JavaFX]
        FXML[FXML: login, layout, products, inventory, pos, sales, reports, analytics]
        CSS[css/app.css]
        FXML --> CSS
    end

    subgraph Control[Controller]
        Login[LoginController / FirstAdminController]
        Layout[MainLayoutController]
        Products[ProductCatalogController]
        Inventory[InventoryController]
        POS[PosController]
        History[SalesHistoryController]
        Reports[ReportsController]
        Analytics[AnalyticsController]
    end

    subgraph Servicios[Service]
        Auth[AuthenticationService]
        Product[ProductService]
        Inv[InventoryService]
        Sale[SaleService]
        HistorySvc[SalesHistoryService]
        Return[ReturnService]
        Report[ReportService]
        Analyze[AnalyticsService]
    end

    subgraph Contratos[Interfaces DAO]
        UserDao[UserDao]
        ProductDao[ProductDao]
        InventoryDao[InventoryDao]
        SaleDao[SaleDao]
        ReturnDao[ReturnDao]
        ReportDao[ReportDao]
        AnalyticsDao[AnalyticsDao]
    end

    subgraph Persistencia[DAO implementaciones y datos]
        SqlUser[SqliteUserDao]
        SqlProduct[SqliteProductDao]
        SqlInventory[SqliteInventoryDao]
        SqlSale[SqliteSaleDao]
        SqlReturn[SqliteReturnDao]
        SqlReport[SqliteReportDao]
        SqlAnalytics[SqliteAnalyticsDao]
        Connection[DatabaseConnection]
        SQLite[(SQLite local)]
    end

    Login --> Auth
    Layout --> Products
    Layout --> Inventory
    Layout --> POS
    Layout --> History
    Layout --> Reports
    Layout --> Analytics
    Products --> Product
    Inventory --> Inv
    POS --> Product
    POS --> Sale
    History --> HistorySvc
    History --> Return
    Reports --> Report
    Analytics --> Analyze

    Auth --> UserDao
    Product --> ProductDao
    Inv --> InventoryDao
    Sale --> ProductDao
    Sale --> SaleDao
    HistorySvc --> SaleDao
    Return --> ReturnDao
    Report --> ReportDao
    Analyze --> AnalyticsDao

    UserDao -.implementa.-> SqlUser
    ProductDao -.implementa.-> SqlProduct
    InventoryDao -.implementa.-> SqlInventory
    SaleDao -.implementa.-> SqlSale
    ReturnDao -.implementa.-> SqlReturn
    ReportDao -.implementa.-> SqlReport
    AnalyticsDao -.implementa.-> SqlAnalytics

    SqlUser --> Connection
    SqlProduct --> Connection
    SqlInventory --> Connection
    SqlSale --> Connection
    SqlReturn --> Connection
    SqlReport --> Connection
    SqlAnalytics --> Connection
    Initializer --> Connection
    Connection --> SQLite
    Seed --> Connection
    Seed --> LocalImages[(PNG locales por categoría)]

    classDef pending stroke-dasharray:5 5,color:#64748B;
    Future[Pendientes: permisos por rol, gestión completa de usuarios, pagos tarjeta/transferencia, dashboard con métricas persistidas, backup/restore]
    class Future pending;
```

Las líneas punteadas DAO→implementación indican implementación de interfaz. El bloque final enumera pendientes y no está conectado como si fuera funcionalidad. No hay ORM ni conexión a un proveedor de IA.

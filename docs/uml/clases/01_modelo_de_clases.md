# Modelo de clases implementado

Diagrama de clases de los componentes representativos de autenticación, catálogo, inventario, POS, devoluciones, reportes y análisis. Omite getters/modelos auxiliares para mantener legibilidad; las asociaciones representan dependencias/uso real, no entidades nuevas.

```mermaid
classDiagram
direction LR

class LoginController {
  -AuthenticationService authenticationService
  -handleLogin()
}
class AuthenticationService {
  -UserDao userDao
  +authenticate(username, password) Optional~User~
  +createFirstAdmin(username, displayName, password) User
}
class UserDao {
  <<interface>>
  +findActiveByUsername(username) Optional~User~
  +passwordMatches(username, password) boolean
  +createFirstAdmin(username, displayName, password) User
}
class SqliteUserDao
class CurrentSession {
  +start(user)
  +user() Optional~User~
  +requireUser() User
  +clear()
}
LoginController --> AuthenticationService
LoginController --> CurrentSession
AuthenticationService --> UserDao
SqliteUserDao ..|> UserDao

class ProductCatalogController {
  -ProductService service
  -newProduct()
  -showProductForm(current)
}
class ProductService {
  -ProductDao dao
  +search(query, categoryId, sortBy, ascending) List~Product~
  +save(product) Product
  +saveCategory(category) Category
  +saveSubcategory(item) Subcategory
}
class ProductDao {
  <<interface>>
  +findProducts(search, categoryId, activeOnly, sortBy, ascending) List~Product~
  +findProduct(id) Optional~Product~
  +saveProduct(product) Product
  +saveCategory(category) Category
  +saveSubcategory(subcategory) Subcategory
}
class SqliteProductDao
class Product
class Category
class Subcategory
ProductCatalogController --> ProductService
ProductService --> ProductDao
SqliteProductDao ..|> ProductDao
ProductService ..> Product
ProductService ..> Category
ProductService ..> Subcategory

class InventoryController {
  -InventoryService inventory
  -showMovementForm(type)
}
class InventoryService {
  -InventoryDao dao
  +stock(search, status) List~InventoryItem~
  +movements(search, type) List~InventoryMovement~
  +applyFromSession(productId, type, quantity, reason, reference) InventoryMovement
}
class InventoryDao {
  <<interface>>
  +findStock(search, status) List~InventoryItem~
  +applyMovement(productId, type, quantity, userId, reason, reference) InventoryMovement
}
class SqliteInventoryDao
class InventoryItem
class InventoryMovement
class MovementType
InventoryController --> InventoryService
InventoryService --> InventoryDao
InventoryService --> CurrentSession
SqliteInventoryDao ..|> InventoryDao
InventoryService ..> InventoryItem
InventoryService ..> InventoryMovement

class PosController {
  -ProductService productService
  -SaleService saleService
  -ShoppingCart cart
  -finalizeSale()
  -collectCashPayment() Optional~SaleReceipt~
  -showReceipt(receipt)
}
class ShoppingCart {
  +add(product)
  +setQuantity(productId, quantity)
  +setDiscountPercent(productId, discountPercent)
  +subtotal() BigDecimal
  +discountTotal() BigDecimal
  +total() BigDecimal
}
class SaleService {
  -ProductDao products
  -SaleDao sales
  +checkoutCash(requests, amountReceived, cashierUserId, idempotencyKey) SaleReceipt
  +checkoutCashFromSession(requests, amountReceived, idempotencyKey) SaleReceipt
}
class SaleCalculator {
  +price(product, request) PricedSaleLine
}
class CashPaymentProcessor {
  +method() PaymentMethod
  +process(total, amountReceived) PaymentResult
}
class PaymentProcessor {
  <<interface>>
  +method() PaymentMethod
  +process(total, amountReceived) PaymentResult
}
class SaleDao {
  <<interface>>
  +completeSale(command) SaleReceipt
  +findByIdempotencyKey(key) Optional~SaleReceipt~
}
class SqliteSaleDao
class SaleCartLine
class SaleLineRequest
class PricedSaleLine
class SaleCommand
class SaleReceipt
class PaymentResult
class TicketExportService {
  +exportHtml(receipt, destination) Path
}
class ReceiptRenderer {
  +asText(receipt) String
  +asHtml(receipt) String
}
PosController --> ProductService
PosController --> SaleService
PosController --> ShoppingCart
PosController --> TicketExportService
ShoppingCart "1" o-- "0..*" SaleCartLine
SaleCartLine --> Product
SaleService --> SaleCalculator
SaleService --> CashPaymentProcessor
SaleService --> SaleDao
SaleService --> ProductDao
CashPaymentProcessor ..|> PaymentProcessor
SqliteSaleDao ..|> SaleDao
SaleCommand "1" o-- "1..*" PricedSaleLine
SaleReceipt "1" o-- "1..*" PricedSaleLine
TicketExportService --> ReceiptRenderer

class SalesHistoryController {
  -SalesHistoryService history
  -ReturnService returns
  -openReturnDialog(sale)
  -showReceipt(receipt, title)
}
class SalesHistoryService {
  -SaleDao sales
  +search(filter) List~SaleListItem~
  +details(saleId) SaleReceipt
}
class ReturnService {
  -ReturnDao returns
  +returnableLines(saleId) List~ReturnedSaleLine~
  +process(saleId, reason, lines) ReturnReceipt
}
class ReturnDao {
  <<interface>>
  +findReturnableLines(saleId) List~ReturnedSaleLine~
  +completeReturn(command) ReturnReceipt
  +findBySaleId(saleId) List~ReturnReceipt~
}
class SqliteReturnDao
class ReturnCommand
class ReturnReceipt
class ReturnReceiptLine
class ReturnedSaleLine
class ReturnDisposition
class ReturnReceiptExportService {
  +exportHtml(receipt, destination) Path
}
SalesHistoryController --> SalesHistoryService
SalesHistoryController --> ReturnService
SalesHistoryController --> ReturnReceiptExportService
SalesHistoryService --> SaleDao
ReturnService --> ReturnDao
ReturnService --> CurrentSession
SqliteReturnDao ..|> ReturnDao
ReturnService ..> ReturnCommand
ReturnReceipt "1" o-- "1..*" ReturnReceiptLine
ReturnReceiptLine --> ReturnDisposition

class ReportsController {
  -ReportService reports
  -generate()
  -exportPdf()
}
class ReportService {
  -ReportDao dao
  +generate(definition, filter) GeneratedReport
  +exportPdf(report) byte[]
}
class ReportDao {
  <<interface>>
  +query(definition, filter) List~ReportRow~
}
class SqliteReportDao
class ReportDefinition
class ReportFilter
class ReportRow
class GeneratedReport
class ReportPreviewRenderer {
  +renderPngPages(document, scale) List~byte[]~
}
ReportsController --> ReportService
ReportsController --> ReportPreviewRenderer
ReportService --> ReportDao
SqliteReportDao ..|> ReportDao
ReportService ..> ReportDefinition
ReportService ..> ReportFilter
ReportService ..> GeneratedReport

class AnalyticsController {
  -AnalyticsService service
  -analyze()
}
class AnalyticsService {
  -AnalyticsDao dao
  +analyze(filter) AnalyticsSnapshot
}
class AnalyticsDao {
  <<interface>>
  +load(filter) AnalyticsRawData
}
class SqliteAnalyticsDao
class AnalyticsFilter
class AnalyticsRawData
class AnalyticsSnapshot
class ProductAnalysis
AnalyticsController --> AnalyticsService
AnalyticsService --> AnalyticsDao
SqliteAnalyticsDao ..|> AnalyticsDao
AnalyticsService ..> AnalyticsFilter
AnalyticsService ..> AnalyticsSnapshot
AnalyticsSnapshot "1" o-- "0..*" ProductAnalysis
```

**Pendiente/limitación reflejada:** no se muestra un servicio/DAO de administración de usuarios ni un servicio de permisos porque no existen. El POS usa `CashPaymentProcessor`; aunque el contrato `PaymentProcessor` y valores de pago del esquema permiten extensión, no hay procesadores de tarjeta/transferencia implementados.

# BienestarPOS — Motor de Ventas, Carrito y Pagos en Rust (`bienestar_pos_engine`)

Conversión directa y sin dependencias externas del núcleo de cálculo comercial de **BienestarPOS** (Java 21) a **Rust (edition 2021)**.

## Equivalencia Java ↔ Rust

| Módulo / Clase Java | Módulo / Tipo Rust | Responsabilidad |
|---|---|---|
| `java.math.BigDecimal` (`HALF_UP`) | `decimal::{Money, Quantity, DiscountPercent}` (`i128` de punto fijo) | Aritmética decimal exacta sin errores de punto flotante: moneda a 2 decimales, cantidad a 4 decimales y descuento `0.00%..=100.00%` con redondeo `HALF_UP`. |
| `service/SaleCalculator.java` | `calculator::SaleCalculator` | Cotización de renglones (`subtotal`, `discount_amount`, `total`) y validaciones de cantidad/descuento. |
| `model/ShoppingCart.java` | `cart::ShoppingCart` | Fusión de líneas por `product_id`, validación de producto activo y existencias, descuentos y totales acumulados preservando el orden de inserción. |
| `service/CashPaymentProcessor.java` + validaciones de pago mixto en `SaleService.java` | `payment::CashPaymentProcessor` | Validación de pagos en efectivo, tarjeta, transferencia y mixtos (`MIXED`), detección de métodos duplicados, suma exacta y cálculo del efectivo neto que ingresa a caja. |
| Excepciones `IllegalArgumentException` | `error::PosError` (`Result<T, PosError>`) | Manejo de errores explícito y tipado en tiempo de compilación sin excepciones no verificadas. |

## Estructura

```text
rust/pos_engine/
├── Cargo.toml
├── README.md
├── src/
│   ├── lib.rs          # API pública del crate
│   ├── decimal.rs      # Money, Quantity, DiscountPercent y div_half_up
│   ├── error.rs        # Enum PosError
│   ├── calculator.rs   # SaleCalculator, Product, SaleLineRequest, PricedSaleLine
│   ├── cart.rs         # ShoppingCart, SaleCartLine
│   ├── payment.rs      # CashPaymentProcessor, PaymentAllocation, ConsolidatedPayment
│   └── main.rs         # Demostración CLI (efectivo y pago mixto)
└── tests/
    └── pos_engine_tests.rs  # Suite de pruebas equivalente a JUnit
```

## Comandos

```bash
# Ejecutar pruebas automatizadas
cargo test --manifest-path rust/pos_engine/Cargo.toml

# Ejecutar demostración CLI
cargo run --manifest-path rust/pos_engine/Cargo.toml
```

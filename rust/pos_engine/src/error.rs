use std::fmt;

/// Errores de validación y reglas de negocio del motor POS.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum PosError {
    InvalidDecimal(String),
    InactiveProduct,
    InsufficientStock { product_name: String },
    ProductNotInCart(i64),
    InvalidQuantity,
    InvalidDiscount,
    InvalidTotal,
    InvalidPaymentAmount,
    InsufficientCash,
    EmptyPayments,
    DuplicatePaymentMethod,
    PaymentMismatch,
    MixedPaymentRequiresMultipleMethods,
}

impl fmt::Display for PosError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            PosError::InvalidDecimal(raw) => write!(f, "Valor decimal no válido: '{raw}'."),
            PosError::InactiveProduct => write!(f, "Selecciona un producto activo."),
            PosError::InsufficientStock { product_name } => {
                write!(f, "No hay existencias suficientes de {product_name}.")
            }
            PosError::ProductNotInCart(id) => {
                write!(f, "El producto #{id} no está en el carrito.")
            }
            PosError::InvalidQuantity => {
                write!(f, "La cantidad debe ser mayor que cero y tener hasta cuatro decimales.")
            }
            PosError::InvalidDiscount => {
                write!(f, "El descuento debe estar entre 0 y 100% y usar hasta dos decimales.")
            }
            PosError::InvalidTotal => write!(f, "El total de la venta debe ser mayor que cero."),
            PosError::InvalidPaymentAmount => {
                write!(f, "El importe recibido debe ser válido y usar hasta dos decimales.")
            }
            PosError::InsufficientCash => {
                write!(f, "El efectivo recibido debe ser mayor o igual al total.")
            }
            PosError::EmptyPayments => write!(f, "Registra al menos un método de pago."),
            PosError::DuplicatePaymentMethod => {
                write!(f, "No se permite repetir el mismo método de pago en una venta.")
            }
            PosError::PaymentMismatch => {
                write!(f, "La suma de los pagos aplicados debe coincidir exactamente con el total.")
            }
            PosError::MixedPaymentRequiresMultipleMethods => {
                write!(f, "El pago mixto requiere importes positivos en más de un método.")
            }
        }
    }
}

impl std::error::Error for PosError {}

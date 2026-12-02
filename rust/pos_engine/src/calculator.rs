use crate::decimal::{div_half_up, DiscountPercent, Money, Quantity};
use crate::error::PosError;

/// Representación inmutable de producto para cálculos de venta (equivalente a `Product`).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Product {
    pub id: i64,
    pub internal_code: String,
    pub name: String,
    pub sale_price: Money,
    pub stock: Quantity,
    pub active: bool,
}

/// Solicitud de renglón a cotizar (equivalente a `SaleLineRequest`).
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct SaleLineRequest {
    pub product_id: i64,
    pub quantity: Quantity,
    pub discount_percent: DiscountPercent,
}

/// Renglón cotizado con subtotal, descuento y total (equivalente a `PricedSaleLine`).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PricedSaleLine {
    pub product_id: i64,
    pub internal_code: String,
    pub name: String,
    pub quantity: Quantity,
    pub unit_price: Money,
    pub discount_percent: DiscountPercent,
    pub subtotal: Money,
    pub discount_amount: Money,
    pub total: Money,
}

/// Equivalente directo de `mx.com.bienestarpos.service.SaleCalculator`.
pub struct SaleCalculator;

impl SaleCalculator {
    pub fn price(product: &Product, request: SaleLineRequest) -> Result<PricedSaleLine, PosError> {
        if !request.quantity.is_positive() {
            return Err(PosError::InvalidQuantity);
        }
        let unit_price = product.sale_price;
        let subtotal_cents = div_half_up(unit_price.cents() * request.quantity.units(), 10_000);
        let subtotal = Money::from_cents(subtotal_cents);
        let discount_cents = div_half_up(subtotal.cents() * request.discount_percent.bps(), 10_000);
        let discount_amount = Money::from_cents(discount_cents);
        let total = subtotal - discount_amount;

        Ok(PricedSaleLine {
            product_id: product.id,
            internal_code: product.internal_code.clone(),
            name: product.name.clone(),
            quantity: request.quantity,
            unit_price,
            discount_percent: request.discount_percent,
            subtotal,
            discount_amount,
            total,
        })
    }
}

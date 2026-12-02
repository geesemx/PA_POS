use crate::calculator::{Product, SaleCalculator, SaleLineRequest};
use crate::decimal::{DiscountPercent, Money, Quantity};
use crate::error::PosError;

/// Línea dentro del carrito de compras (equivalente a `SaleCartLine`).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SaleCartLine {
    pub product: Product,
    pub quantity: Quantity,
    pub discount_percent: DiscountPercent,
}

impl SaleCartLine {
    pub fn subtotal(&self) -> Money {
        let req = SaleLineRequest {
            product_id: self.product.id,
            quantity: self.quantity,
            discount_percent: self.discount_percent,
        };
        SaleCalculator::price(&self.product, req)
            .map(|p| p.subtotal)
            .unwrap_or(Money::ZERO)
    }

    pub fn discount_amount(&self) -> Money {
        let req = SaleLineRequest {
            product_id: self.product.id,
            quantity: self.quantity,
            discount_percent: self.discount_percent,
        };
        SaleCalculator::price(&self.product, req)
            .map(|p| p.discount_amount)
            .unwrap_or(Money::ZERO)
    }

    pub fn total(&self) -> Money {
        self.subtotal() - self.discount_amount()
    }
}

/// Equivalente directo de `mx.com.bienestarpos.model.ShoppingCart` (preserva orden de inserción).
#[derive(Debug, Default, Clone)]
pub struct ShoppingCart {
    lines: Vec<SaleCartLine>,
}

impl ShoppingCart {
    pub fn new() -> Self {
        Self { lines: Vec::new() }
    }

    pub fn add(&mut self, product: Product) -> Result<(), PosError> {
        if !product.active {
            return Err(PosError::InactiveProduct);
        }
        if let Some(existing) = self.lines.iter_mut().find(|l| l.product.id == product.id) {
            let next_qty = existing.quantity + Quantity::ONE;
            if next_qty > product.stock {
                return Err(PosError::InsufficientStock {
                    product_name: product.name,
                });
            }
            existing.quantity = next_qty;
            existing.product = product;
            return Ok(());
        }
        if Quantity::ONE > product.stock {
            return Err(PosError::InsufficientStock {
                product_name: product.name,
            });
        }
        self.lines.push(SaleCartLine {
            product,
            quantity: Quantity::ONE,
            discount_percent: DiscountPercent::ZERO,
        });
        Ok(())
    }

    pub fn set_quantity(&mut self, product_id: i64, quantity: Quantity) -> Result<(), PosError> {
        let line = self
            .lines
            .iter_mut()
            .find(|l| l.product.id == product_id)
            .ok_or(PosError::ProductNotInCart(product_id))?;
        if !quantity.is_positive() {
            return Err(PosError::InvalidQuantity);
        }
        if quantity > line.product.stock {
            return Err(PosError::InsufficientStock {
                product_name: line.product.name.clone(),
            });
        }
        line.quantity = quantity;
        Ok(())
    }

    pub fn set_discount_percent(
        &mut self,
        product_id: i64,
        discount_percent: DiscountPercent,
    ) -> Result<(), PosError> {
        let line = self
            .lines
            .iter_mut()
            .find(|l| l.product.id == product_id)
            .ok_or(PosError::ProductNotInCart(product_id))?;
        line.discount_percent = discount_percent;
        Ok(())
    }

    pub fn remove(&mut self, product_id: i64) {
        self.lines.retain(|l| l.product.id != product_id);
    }

    pub fn clear(&mut self) {
        self.lines.clear();
    }

    pub fn is_empty(&self) -> bool {
        self.lines.is_empty()
    }

    pub fn lines(&self) -> &[SaleCartLine] {
        &self.lines
    }

    pub fn subtotal(&self) -> Money {
        self.lines
            .iter()
            .fold(Money::ZERO, |acc, line| acc + line.subtotal())
    }

    pub fn discount_total(&self) -> Money {
        self.lines
            .iter()
            .fold(Money::ZERO, |acc, line| acc + line.discount_amount())
    }

    pub fn total(&self) -> Money {
        self.subtotal() - self.discount_total()
    }
}

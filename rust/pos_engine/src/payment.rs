use crate::decimal::Money;
use crate::error::PosError;
use std::collections::HashSet;

/// Métodos de pago soportados (equivalente a `PaymentMethod`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum PaymentMethod {
    Cash,
    Card,
    Transfer,
    Mixed,
}

/// Resultado de pago en efectivo (equivalente a `PaymentResult`).
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct PaymentResult {
    pub method: PaymentMethod,
    pub amount_received: Money,
    pub change_amount: Money,
}

/// Asignación de pago individual (equivalente a `PaymentAllocation`).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PaymentAllocation {
    pub method: PaymentMethod,
    pub applied_amount: Money,
    pub received_amount: Money,
    pub reference: String,
}

/// Resumen consolidado para persistencia y movimiento neto de caja.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ConsolidatedPayment {
    pub classification: PaymentMethod,
    pub net_cash_for_drawer: Money,
    pub cash_received: Money,
    pub cash_change: Money,
    pub card_amount: Money,
    pub transfer_amount: Money,
}

/// Equivalente directo de `mx.com.bienestarpos.service.CashPaymentProcessor`.
pub struct CashPaymentProcessor;

impl CashPaymentProcessor {
    pub fn process(total: Money, amount_received: Money) -> Result<PaymentResult, PosError> {
        if !total.is_positive() {
            return Err(PosError::InvalidTotal);
        }
        if amount_received.is_negative() {
            return Err(PosError::InvalidPaymentAmount);
        }
        if amount_received < total {
            return Err(PosError::InsufficientCash);
        }
        Ok(PaymentResult {
            method: PaymentMethod::Cash,
            amount_received,
            change_amount: amount_received - total,
        })
    }

    /// Valida pagos simples o mixtos (efectivo, tarjeta, transferencia) garantizando suma exacta
    /// y calculando el efectivo neto que realmente ingresa al cajón de caja.
    pub fn consolidate(
        total: Money,
        allocations: &[PaymentAllocation],
    ) -> Result<ConsolidatedPayment, PosError> {
        if !total.is_positive() {
            return Err(PosError::InvalidTotal);
        }
        if allocations.is_empty() {
            return Err(PosError::EmptyPayments);
        }

        let mut seen = HashSet::new();
        let mut applied_sum = Money::ZERO;
        let mut net_cash = Money::ZERO;
        let mut cash_received = Money::ZERO;
        let mut cash_change = Money::ZERO;
        let mut card_amount = Money::ZERO;
        let mut transfer_amount = Money::ZERO;

        for alloc in allocations {
            if alloc.method == PaymentMethod::Mixed {
                return Err(PosError::MixedPaymentRequiresMultipleMethods);
            }
            if !seen.insert(alloc.method) {
                return Err(PosError::DuplicatePaymentMethod);
            }
            if !alloc.applied_amount.is_positive() || alloc.received_amount < alloc.applied_amount {
                return Err(PosError::InvalidPaymentAmount);
            }
            if alloc.method != PaymentMethod::Cash && alloc.received_amount != alloc.applied_amount {
                return Err(PosError::InvalidPaymentAmount);
            }

            applied_sum = applied_sum + alloc.applied_amount;
            match alloc.method {
                PaymentMethod::Cash => {
                    net_cash = net_cash + alloc.applied_amount;
                    cash_received = cash_received + alloc.received_amount;
                    cash_change = cash_change + (alloc.received_amount - alloc.applied_amount);
                }
                PaymentMethod::Card => card_amount = card_amount + alloc.applied_amount,
                PaymentMethod::Transfer => transfer_amount = transfer_amount + alloc.applied_amount,
                PaymentMethod::Mixed => unreachable!(),
            }
        }

        if applied_sum != total {
            return Err(PosError::PaymentMismatch);
        }

        let classification = if allocations.len() > 1 {
            PaymentMethod::Mixed
        } else {
            allocations[0].method
        };

        Ok(ConsolidatedPayment {
            classification,
            net_cash_for_drawer: net_cash,
            cash_received,
            cash_change,
            card_amount,
            transfer_amount,
        })
    }
}

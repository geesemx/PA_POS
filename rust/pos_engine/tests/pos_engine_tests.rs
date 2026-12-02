use bienestar_pos_engine::{
    CashPaymentProcessor, DiscountPercent, Money, PaymentAllocation, PaymentMethod, PosError,
    Product, Quantity, SaleCalculator, SaleLineRequest, ShoppingCart,
};

fn sample_product(id: i64, name: &str, price: &str, stock: &str, active: bool) -> Product {
    Product {
        id,
        internal_code: format!("SKU-{id:03}"),
        name: name.to_string(),
        sale_price: Money::parse(price).unwrap(),
        stock: Quantity::parse(stock).unwrap(),
        active,
    }
}

#[test]
fn sale_calculator_rounds_half_up_like_java_bigdecimal() {
    let product = sample_product(1, "Azúcar 1kg", "19.99", "10", true);
    let priced = SaleCalculator::price(
        &product,
        SaleLineRequest {
            product_id: 1,
            quantity: Quantity::parse("1.255").unwrap(),
            discount_percent: DiscountPercent::parse("12.50").unwrap(),
        },
    )
    .unwrap();

    // 19.99 * 1.255 = 25.08745 -> HALF_UP => 25.09
    assert_eq!(priced.subtotal, Money::parse("25.09").unwrap());
    // 25.09 * 12.50 / 100 = 3.13625 -> HALF_UP => 3.14
    assert_eq!(priced.discount_amount, Money::parse("3.14").unwrap());
    // 25.09 - 3.14 = 21.95
    assert_eq!(priced.total, Money::parse("21.95").unwrap());
}

#[test]
fn sale_calculator_rejects_non_positive_quantity_and_invalid_discount() {
    let product = sample_product(1, "Leche", "24.00", "10", true);
    let err = SaleCalculator::price(
        &product,
        SaleLineRequest {
            product_id: 1,
            quantity: Quantity::ZERO,
            discount_percent: DiscountPercent::ZERO,
        },
    )
    .unwrap_err();
    assert_eq!(err, PosError::InvalidQuantity);
    assert_eq!(
        DiscountPercent::parse("100.01").unwrap_err(),
        PosError::InvalidDiscount
    );
    assert_eq!(
        DiscountPercent::parse("-1").unwrap_err(),
        PosError::InvalidDiscount
    );
}

#[test]
fn shopping_cart_merges_lines_validates_stock_and_calculates_totals() {
    let soda = sample_product(10, "Refresco 600ml", "25.00", "2", true);
    let chips = sample_product(11, "Papas 45g", "18.00", "5", true);
    let inactive = sample_product(12, "Descontinuado", "10.00", "5", false);

    let mut cart = ShoppingCart::new();
    assert_eq!(cart.add(inactive).unwrap_err(), PosError::InactiveProduct);

    cart.add(soda.clone()).unwrap();
    cart.add(soda.clone()).unwrap();
    assert_eq!(
        cart.add(soda).unwrap_err(),
        PosError::InsufficientStock {
            product_name: "Refresco 600ml".to_string()
        }
    );

    cart.add(chips).unwrap();
    cart.set_discount_percent(10, DiscountPercent::parse("10").unwrap())
        .unwrap();

    // Refresco: 2 * 25.00 = 50.00, 10% desc = 5.00 => 45.00; Papas: 18.00 => Total 63.00
    assert_eq!(cart.subtotal(), Money::parse("68.00").unwrap());
    assert_eq!(cart.discount_total(), Money::parse("5.00").unwrap());
    assert_eq!(cart.total(), Money::parse("63.00").unwrap());

    cart.remove(11);
    assert_eq!(cart.total(), Money::parse("45.00").unwrap());
}

#[test]
fn cash_payment_processor_computes_change_and_rejects_short_payment() {
    let ok = CashPaymentProcessor::process(
        Money::parse("72.00").unwrap(),
        Money::parse("100.00").unwrap(),
    )
    .unwrap();
    assert_eq!(ok.method, PaymentMethod::Cash);
    assert_eq!(ok.change_amount, Money::parse("28.00").unwrap());

    assert_eq!(
        CashPaymentProcessor::process(
            Money::parse("72.00").unwrap(),
            Money::parse("50.00").unwrap()
        )
        .unwrap_err(),
        PosError::InsufficientCash
    );
    assert_eq!(
        CashPaymentProcessor::process(Money::ZERO, Money::parse("10.00").unwrap()).unwrap_err(),
        PosError::InvalidTotal
    );
}

#[test]
fn mixed_payment_consolidation_tracks_net_cash_and_rejects_invalid_splits() {
    let total = Money::parse("120.00").unwrap();
    let consolidated = CashPaymentProcessor::consolidate(
        total,
        &[
            PaymentAllocation {
                method: PaymentMethod::Card,
                applied_amount: Money::parse("70.00").unwrap(),
                received_amount: Money::parse("70.00").unwrap(),
                reference: "AUTH-123".to_string(),
            },
            PaymentAllocation {
                method: PaymentMethod::Cash,
                applied_amount: Money::parse("50.00").unwrap(),
                received_amount: Money::parse("100.00").unwrap(),
                reference: String::new(),
            },
        ],
    )
    .unwrap();

    assert_eq!(consolidated.classification, PaymentMethod::Mixed);
    assert_eq!(consolidated.card_amount, Money::parse("70.00").unwrap());
    assert_eq!(
        consolidated.net_cash_for_drawer,
        Money::parse("50.00").unwrap()
    );
    assert_eq!(consolidated.cash_change, Money::parse("50.00").unwrap());

    // Suma incorrecta
    let mismatch = CashPaymentProcessor::consolidate(
        total,
        &[PaymentAllocation {
            method: PaymentMethod::Card,
            applied_amount: Money::parse("100.00").unwrap(),
            received_amount: Money::parse("100.00").unwrap(),
            reference: String::new(),
        }],
    )
    .unwrap_err();
    assert_eq!(mismatch, PosError::PaymentMismatch);

    // Método duplicado
    let duplicate = CashPaymentProcessor::consolidate(
        total,
        &[
            PaymentAllocation {
                method: PaymentMethod::Cash,
                applied_amount: Money::parse("60.00").unwrap(),
                received_amount: Money::parse("60.00").unwrap(),
                reference: String::new(),
            },
            PaymentAllocation {
                method: PaymentMethod::Cash,
                applied_amount: Money::parse("60.00").unwrap(),
                received_amount: Money::parse("60.00").unwrap(),
                reference: String::new(),
            },
        ],
    )
    .unwrap_err();
    assert_eq!(duplicate, PosError::DuplicatePaymentMethod);
}

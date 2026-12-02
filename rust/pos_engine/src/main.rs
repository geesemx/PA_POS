use bienestar_pos_engine::{
    CashPaymentProcessor, DiscountPercent, Money, PaymentAllocation, PaymentMethod, Product,
    Quantity, ShoppingCart,
};

fn main() -> Result<(), Box<dyn std::error::Error>> {
    println!("=== BienestarPOS · Motor de Ventas en Rust ===");

    let coca = Product {
        id: 1,
        internal_code: "BEB-001".to_string(),
        name: "Coca-Cola 600ml".to_string(),
        sale_price: Money::parse("25.00")?,
        stock: Quantity::parse("24")?,
        active: true,
    };
    let sabritas = Product {
        id: 2,
        internal_code: "BOT-001".to_string(),
        name: "Sabritas Original 45g".to_string(),
        sale_price: Money::parse("18.00")?,
        stock: Quantity::parse("15")?,
        active: true,
    };
    let agua = Product {
        id: 3,
        internal_code: "BEB-002".to_string(),
        name: "Agua Natural 1L".to_string(),
        sale_price: Money::parse("15.00")?,
        stock: Quantity::parse("30")?,
        active: true,
    };

    let mut cart = ShoppingCart::new();
    cart.add(coca)?;
    cart.add(sabritas.clone())?;
    cart.add(sabritas)?;
    cart.add(agua)?;
    cart.set_discount_percent(2, DiscountPercent::parse("11.11")?)?;

    for line in cart.lines() {
        println!(
            "  {} x {:<24} ({} c/u, desc {}) => {}",
            line.quantity,
            line.product.name,
            line.product.sale_price,
            line.discount_percent,
            line.total()
        );
    }
    println!("Subtotal:  {}", cart.subtotal());
    println!("Descuento: -{}", cart.discount_total());
    println!("TOTAL:     {}", cart.total());

    let cash_result = CashPaymentProcessor::process(cart.total(), Money::parse("100.00")?)?;
    println!(
        "\nPago en efectivo: recibido {} | cambio {}",
        cash_result.amount_received, cash_result.change_amount
    );

    let mixed = CashPaymentProcessor::consolidate(
        cart.total(),
        &[
            PaymentAllocation {
                method: PaymentMethod::Card,
                applied_amount: Money::parse("40.00")?,
                received_amount: Money::parse("40.00")?,
                reference: "AUTH-8841".to_string(),
            },
            PaymentAllocation {
                method: PaymentMethod::Cash,
                applied_amount: cart.total() - Money::parse("40.00")?,
                received_amount: Money::parse("50.00")?,
                reference: String::new(),
            },
        ],
    )?;
    println!(
        "Pago mixto ({:?}): tarjeta {} | efectivo neto en caja {} | cambio {}",
        mixed.classification,
        mixed.card_amount,
        mixed.net_cash_for_drawer,
        mixed.cash_change
    );

    Ok(())
}

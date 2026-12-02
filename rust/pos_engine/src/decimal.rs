use crate::error::PosError;
use std::fmt;
use std::ops::{Add, Sub};

/// Importe monetario en centavos (escala fija de 2 decimales, equivalente a BigDecimal scale=2).
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Default)]
pub struct Money(i128);

/// Cantidad de producto con escala fija de 4 decimales (equivalente a BigDecimal scale<=4).
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Default)]
pub struct Quantity(i128);

/// Porcentaje de descuento en centésimas de punto porcentual (0..=10_000 => 0.00%..=100.00%).
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Default)]
pub struct DiscountPercent(i128);

impl Money {
    pub const ZERO: Money = Money(0);

    pub const fn from_cents(cents: i128) -> Self {
        Money(cents)
    }

    pub const fn cents(self) -> i128 {
        self.0
    }

    pub fn parse(raw: &str) -> Result<Self, PosError> {
        parse_scaled(raw, 2, 14).map(Money)
    }

    pub const fn is_positive(self) -> bool {
        self.0 > 0
    }

    pub const fn is_negative(self) -> bool {
        self.0 < 0
    }
}

impl Add for Money {
    type Output = Money;
    fn add(self, rhs: Money) -> Money {
        Money(self.0 + rhs.0)
    }
}

impl Sub for Money {
    type Output = Money;
    fn sub(self, rhs: Money) -> Money {
        Money(self.0 - rhs.0)
    }
}

impl fmt::Display for Money {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        let sign = if self.0 < 0 { "-" } else { "" };
        let abs = self.0.abs();
        write!(f, "{sign}${}.{:02}", abs / 100, abs % 100)
    }
}

impl Quantity {
    pub const ONE: Quantity = Quantity(10_000);
    pub const ZERO: Quantity = Quantity(0);

    pub const fn from_ten_thousandths(units: i128) -> Self {
        Quantity(units)
    }

    pub const fn units(self) -> i128 {
        self.0
    }

    pub fn parse(raw: &str) -> Result<Self, PosError> {
        parse_scaled(raw, 4, 14).map(Quantity)
    }

    pub const fn is_positive(self) -> bool {
        self.0 > 0
    }
}

impl Add for Quantity {
    type Output = Quantity;
    fn add(self, rhs: Quantity) -> Quantity {
        Quantity(self.0 + rhs.0)
    }
}

impl fmt::Display for Quantity {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        let sign = if self.0 < 0 { "-" } else { "" };
        let abs = self.0.abs();
        let whole = abs / 10_000;
        let frac = abs % 10_000;
        if frac == 0 {
            write!(f, "{sign}{whole}")
        } else {
            let mut s = format!("{frac:04}");
            while s.ends_with('0') {
                s.pop();
            }
            write!(f, "{sign}{whole}.{s}")
        }
    }
}

impl DiscountPercent {
    pub const ZERO: DiscountPercent = DiscountPercent(0);
    pub const MAX: DiscountPercent = DiscountPercent(10_000);

    pub const fn from_bps(bps: i128) -> Result<Self, PosError> {
        if bps < 0 || bps > 10_000 {
            Err(PosError::InvalidDiscount)
        } else {
            Ok(DiscountPercent(bps))
        }
    }

    pub const fn bps(self) -> i128 {
        self.0
    }

    pub fn parse(raw: &str) -> Result<Self, PosError> {
        let bps = parse_scaled(raw, 2, 5).map_err(|_| PosError::InvalidDiscount)?;
        Self::from_bps(bps)
    }
}

impl fmt::Display for DiscountPercent {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        let whole = self.0 / 100;
        let frac = self.0 % 100;
        if frac == 0 {
            write!(f, "{whole}%")
        } else {
            write!(f, "{whole}.{frac:02}%")
        }
    }
}

/// División entera con redondeo HALF_UP (exactamente igual a `BigDecimal` `RoundingMode.HALF_UP`).
pub const fn div_half_up(numerator: i128, denominator: i128) -> i128 {
    let q = numerator / denominator;
    let r = numerator % denominator;
    let abs_r = r.abs();
    let abs_d = denominator.abs();
    if abs_r * 2 >= abs_d {
        if (numerator >= 0) == (denominator >= 0) {
            q + 1
        } else {
            q - 1
        }
    } else {
        q
    }
}

fn parse_scaled(raw: &str, target_scale: usize, max_precision: usize) -> Result<i128, PosError> {
    let trimmed = raw.trim().replace(',', ".");
    if trimmed.is_empty() {
        return Err(PosError::InvalidDecimal(raw.to_string()));
    }
    let (negative, unsigned) = if let Some(rest) = trimmed.strip_prefix('-') {
        (true, rest)
    } else if let Some(rest) = trimmed.strip_prefix('+') {
        (false, rest)
    } else {
        (false, trimmed.as_str())
    };
    let mut parts = unsigned.split('.');
    let whole_str = parts.next().unwrap_or("");
    let frac_str = parts.next().unwrap_or("");
    if parts.next().is_some()
        || (whole_str.is_empty() && frac_str.is_empty())
        || !whole_str.chars().all(|c| c.is_ascii_digit())
        || !frac_str.chars().all(|c| c.is_ascii_digit())
        || frac_str.len() > target_scale
    {
        return Err(PosError::InvalidDecimal(raw.to_string()));
    }
    let significant_digits = whole_str.trim_start_matches('0').len() + frac_str.len();
    if significant_digits > max_precision {
        return Err(PosError::InvalidDecimal(raw.to_string()));
    }
    let whole: i128 = if whole_str.is_empty() {
        0
    } else {
        whole_str
            .parse()
            .map_err(|_| PosError::InvalidDecimal(raw.to_string()))?
    };
    let mut frac_padded = String::from(frac_str);
    while frac_padded.len() < target_scale {
        frac_padded.push('0');
    }
    let frac: i128 = if frac_padded.is_empty() {
        0
    } else {
        frac_padded
            .parse()
            .map_err(|_| PosError::InvalidDecimal(raw.to_string()))?
    };
    let factor = 10_i128.pow(target_scale as u32);
    let value = whole
        .checked_mul(factor)
        .and_then(|v| v.checked_add(frac))
        .ok_or_else(|| PosError::InvalidDecimal(raw.to_string()))?;
    Ok(if negative { -value } else { value })
}

use eframe::egui::{self, Color32, Margin, RichText, Rounding, Stroke, Vec2};

// Bienestar POS exact light palette (matching JavaFX redesign)
pub const BG_CANVAS: Color32 = Color32::from_rgb(0xF3, 0xF5, 0xF8);
pub const SURFACE: Color32 = Color32::WHITE;
pub const SURFACE_ALT: Color32 = Color32::from_rgb(0xF8, 0xFA, 0xFC);
pub const BORDER: Color32 = Color32::from_rgb(0xE2, 0xE8, 0xF0);
pub const BORDER_STRONG: Color32 = Color32::from_rgb(0xCB, 0xD5, 0xE1);

pub const PRIMARY: Color32 = Color32::from_rgb(0x0B, 0x7A, 0x5C);
pub const PRIMARY_DARK: Color32 = Color32::from_rgb(0x08, 0x63, 0x4B);
pub const MINT_SOFT: Color32 = Color32::from_rgb(0xDC, 0xF5, 0xEB);
pub const MINT_BG: Color32 = Color32::from_rgb(0xE6, 0xF7, 0xEF);

pub const TEXT_DARK: Color32 = Color32::from_rgb(0x0F, 0x1E, 0x36);
pub const TEXT_BODY: Color32 = Color32::from_rgb(0x33, 0x41, 0x55);
pub const TEXT_MUTED: Color32 = Color32::from_rgb(0x64, 0x74, 0x8B);

pub const GREEN_OK: Color32 = Color32::from_rgb(0x15, 0x80, 0x3D);
pub const AMBER: Color32 = Color32::from_rgb(0xD9, 0x77, 0x06);
pub const AMBER_BG: Color32 = Color32::from_rgb(0xFE, 0xF3, 0xC7);
pub const DANGER: Color32 = Color32::from_rgb(0xDC, 0x26, 0x26);
pub const DANGER_BG: Color32 = Color32::from_rgb(0xFE, 0xE2, 0xE2);
pub const BLUE_INFO: Color32 = Color32::from_rgb(0x25, 0x63, 0xEB);
pub const BLUE_BG: Color32 = Color32::from_rgb(0xDB, 0xEA, 0xFE);
pub const PURPLE: Color32 = Color32::from_rgb(0x7C, 0x3A, 0xED);

pub fn apply_theme(ctx: &egui::Context) {
    let mut visuals = egui::Visuals::light();
    visuals.window_fill = SURFACE;
    visuals.panel_fill = BG_CANVAS;
    visuals.faint_bg_color = SURFACE_ALT;
    visuals.extreme_bg_color = SURFACE;
    visuals.override_text_color = Some(TEXT_DARK);
    visuals.window_rounding = Rounding::same(14.0);
    visuals.window_stroke = Stroke::new(1.0_f32, BORDER);
    visuals.selection.bg_fill = MINT_SOFT;
    visuals.selection.stroke = Stroke::new(1.2_f32, PRIMARY);
    visuals.hyperlink_color = PRIMARY;

    visuals.widgets.noninteractive.bg_fill = SURFACE;
    visuals.widgets.noninteractive.bg_stroke = Stroke::new(1.0_f32, BORDER);
    visuals.widgets.noninteractive.fg_stroke = Stroke::new(1.0_f32, TEXT_DARK);
    visuals.widgets.noninteractive.rounding = Rounding::same(8.0);

    visuals.widgets.inactive.bg_fill = SURFACE;
    visuals.widgets.inactive.weak_bg_fill = SURFACE;
    visuals.widgets.inactive.bg_stroke = Stroke::new(1.0_f32, BORDER_STRONG);
    visuals.widgets.inactive.fg_stroke = Stroke::new(1.0_f32, TEXT_DARK);
    visuals.widgets.inactive.rounding = Rounding::same(9.0);

    visuals.widgets.hovered.bg_fill = MINT_BG;
    visuals.widgets.hovered.weak_bg_fill = MINT_BG;
    visuals.widgets.hovered.bg_stroke = Stroke::new(1.2_f32, PRIMARY);
    visuals.widgets.hovered.fg_stroke = Stroke::new(1.0_f32, TEXT_DARK);
    visuals.widgets.hovered.rounding = Rounding::same(9.0);

    visuals.widgets.active.bg_fill = MINT_SOFT;
    visuals.widgets.active.weak_bg_fill = MINT_SOFT;
    visuals.widgets.active.bg_stroke = Stroke::new(1.5_f32, PRIMARY);
    visuals.widgets.active.fg_stroke = Stroke::new(1.0_f32, TEXT_DARK);
    visuals.widgets.active.rounding = Rounding::same(9.0);

    ctx.set_visuals(visuals);

    let mut style = (*ctx.style()).clone();
    style.spacing.item_spacing = Vec2::new(8.0, 8.0);
    style.spacing.button_padding = Vec2::new(12.0, 7.0);
    style.spacing.interact_size.y = 32.0;
    ctx.set_style(style);
}

pub fn card_frame() -> egui::Frame {
    egui::Frame::none()
        .fill(SURFACE)
        .stroke(Stroke::new(1.0_f32, BORDER))
        .rounding(Rounding::same(14.0))
        .inner_margin(Margin::same(16.0))
}

pub fn compact_card_frame() -> egui::Frame {
    egui::Frame::none()
        .fill(SURFACE)
        .stroke(Stroke::new(1.0_f32, BORDER))
        .rounding(Rounding::same(12.0))
        .inner_margin(Margin::same(12.0))
}

pub fn soft_strip_frame() -> egui::Frame {
    egui::Frame::none()
        .fill(SURFACE_ALT)
        .stroke(Stroke::new(1.0_f32, BORDER))
        .rounding(Rounding::same(10.0))
        .inner_margin(Margin::symmetric(12.0, 8.0))
}

pub fn primary_button(label: impl Into<String>) -> egui::Button<'static> {
    egui::Button::new(RichText::new(label.into()).color(Color32::WHITE).strong())
        .fill(PRIMARY)
        .stroke(Stroke::new(1.0_f32, PRIMARY_DARK))
        .rounding(Rounding::same(10.0))
}

pub fn secondary_button(label: impl Into<String>) -> egui::Button<'static> {
    egui::Button::new(RichText::new(label.into()).color(TEXT_DARK).strong())
        .fill(SURFACE)
        .stroke(Stroke::new(1.0_f32, BORDER_STRONG))
        .rounding(Rounding::same(10.0))
}

pub fn danger_button(label: impl Into<String>) -> egui::Button<'static> {
    egui::Button::new(RichText::new(label.into()).color(DANGER).strong())
        .fill(DANGER_BG)
        .stroke(Stroke::new(1.0_f32, Color32::from_rgb(0xFC, 0xA5, 0xA5)))
        .rounding(Rounding::same(10.0))
}

pub fn nav_pill(ui: &mut egui::Ui, label: &str, active: bool) -> egui::Response {
    let (fill, text_color, stroke) = if active {
        (PRIMARY, Color32::WHITE, Stroke::new(1.0_f32, PRIMARY_DARK))
    } else {
        (SURFACE, TEXT_BODY, Stroke::new(1.0_f32, BORDER))
    };
    ui.add(
        egui::Button::new(RichText::new(label).color(text_color).size(13.0).strong())
            .fill(fill)
            .stroke(stroke)
            .rounding(Rounding::same(16.0))
            .min_size(Vec2::new(0.0, 30.0)),
    )
}

pub fn pill_badge(ui: &mut egui::Ui, text: &str, bg: Color32, fg: Color32) {
    egui::Frame::none()
        .fill(bg)
        .rounding(Rounding::same(12.0))
        .inner_margin(Margin::symmetric(8.0, 3.0))
        .show(ui, |ui| {
            ui.label(RichText::new(text).color(fg).size(11.5).strong());
        });
}

pub fn brand_logo(ui: &mut egui::Ui, size: f32) {
    let (rect, _) = ui.allocate_exact_size(Vec2::splat(size), egui::Sense::hover());
    let painter = ui.painter();
    painter.circle_filled(rect.center(), size * 0.5, PRIMARY);
    painter.text(
        rect.center(),
        egui::Align2::CENTER_CENTER,
        "WB",
        egui::FontId::proportional(size * 0.42),
        Color32::WHITE,
    );
}

pub fn user_avatar(ui: &mut egui::Ui, name: &str, role: &str, size: f32) {
    let (rect, _) = ui.allocate_exact_size(Vec2::splat(size), egui::Sense::hover());
    let bg = match role {
        "ADMIN" => PRIMARY,
        "ENCARGADO" => BLUE_INFO,
        _ => Color32::from_rgb(0x0F, 0x76, 0x6E),
    };
    let initials = name
        .split_whitespace()
        .filter_map(|part| part.chars().next())
        .take(2)
        .collect::<String>()
        .to_uppercase();
    let initials = if initials.is_empty() { "US".to_owned() } else { initials };
    let painter = ui.painter();
    painter.circle_filled(rect.center(), size * 0.5, bg);
    painter.text(
        rect.center(),
        egui::Align2::CENTER_CENTER,
        initials,
        egui::FontId::proportional(size * 0.38),
        Color32::WHITE,
    );
}

pub fn kpi_card(
    ui: &mut egui::Ui,
    title: &str,
    value: &str,
    subtitle: &str,
    accent: Color32,
) {
    let resp = egui::Frame::none()
        .fill(SURFACE)
        .stroke(Stroke::new(1.0_f32, BORDER))
        .rounding(Rounding::same(12.0))
        .inner_margin(Margin {
            left: 14.0,
            right: 14.0,
            top: 16.0,
            bottom: 14.0,
        })
        .show(ui, |ui| {
            ui.set_min_width((ui.available_width() - 28.0).max(80.0));
            ui.set_min_height(74.0);
            ui.vertical(|ui| {
                ui.label(RichText::new(title).size(10.5).color(TEXT_MUTED).strong());
                ui.add_space(4.0);
                ui.label(RichText::new(value).size(21.0).color(TEXT_DARK).strong());
                ui.add_space(2.0);
                ui.label(RichText::new(subtitle).size(11.0).color(TEXT_MUTED));
            });
        });
    let r = resp.response.rect;
    let bar = egui::Rect::from_min_max(
        egui::pos2(r.left() + 1.0, r.top() + 1.0),
        egui::pos2(r.right() - 1.0, r.top() + 5.0),
    );
    ui.painter().rect_filled(
        bar,
        Rounding {
            nw: 11.0,
            ne: 11.0,
            sw: 0.0,
            se: 0.0,
        },
        accent,
    );
}

pub fn format_money(cents: i64) -> String {
    let sign = if cents < 0 { "-" } else { "" };
    let abs = cents.abs();
    let pesos = abs / 100;
    let dec = abs % 100;
    let pesos_str = pesos.to_string();
    let mut formatted = String::new();
    for (idx, ch) in pesos_str.chars().rev().enumerate() {
        if idx > 0 && idx % 3 == 0 {
            formatted.push(',');
        }
        formatted.push(ch);
    }
    let formatted_pesos: String = formatted.chars().rev().collect();
    format!("{sign}${formatted_pesos}.{dec:02}")
}

pub fn role_label(role: &str) -> &'static str {
    match role {
        "ADMIN" => "Administrador",
        "ENCARGADO" => "Encargado",
        "CAJERO" => "Cajero",
        _ => "Usuario",
    }
}

pub fn role_badge_colors(role: &str) -> (Color32, Color32) {
    match role {
        "ADMIN" => (MINT_SOFT, PRIMARY_DARK),
        "ENCARGADO" => (BLUE_BG, BLUE_INFO),
        _ => (SURFACE_ALT, TEXT_BODY),
    }
}

pub fn stock_badge_colors(stock: &str, min_stock: &str) -> (Color32, Color32) {
    let s = stock.parse::<f64>().unwrap_or(0.0);
    let m = min_stock.parse::<f64>().unwrap_or(0.0);
    if s <= 0.0 {
        (DANGER_BG, DANGER)
    } else if s <= m {
        (AMBER_BG, AMBER)
    } else {
        (MINT_SOFT, GREEN_OK)
    }
}

pub fn payment_method_label(method: &str) -> &'static str {
    match method {
        "CASH" => "Efectivo",
        "CARD" => "Tarjeta",
        "TRANSFER" => "Transferencia",
        "MIXED" => "Mixto",
        _ => "Otro",
    }
}

pub fn movement_type_label(kind: &str) -> (&'static str, Color32, Color32) {
    match kind {
        "OPENING" => ("Apertura", MINT_SOFT, PRIMARY_DARK),
        "SALE" => ("Venta", MINT_SOFT, GREEN_OK),
        "CASH_IN" => ("Entrada", BLUE_BG, BLUE_INFO),
        "CASH_OUT" => ("Retiro", AMBER_BG, AMBER),
        "EXPENSE" => ("Gasto", AMBER_BG, AMBER),
        "REFUND" => ("Devolución", DANGER_BG, DANGER),
        _ => ("Movimiento", SURFACE_ALT, TEXT_BODY),
    }
}

pub fn format_datetime(raw: &str) -> String {
    // Converts "2026-12-03T17:23:28.580..." or "2026-12-03 17:23:28" -> "03/12/2026 17:23"
    let s = raw.trim();
    if s.len() >= 16 && s.as_bytes().get(4) == Some(&b'-') && s.as_bytes().get(7) == Some(&b'-') {
        let yyyy = &s[0..4];
        let mm = &s[5..7];
        let dd = &s[8..10];
        let hhmm = &s[11..16];
        format!("{dd}/{mm}/{yyyy} {hhmm}")
    } else {
        s.to_owned()
    }
}

pub fn kpi_card_java(
    ui: &mut egui::Ui,
    title: &str,
    value: &str,
    value_color: Color32,
    subtitle: &str,
    icon_text: &str,
    icon_bg: Color32,
    icon_fg: Color32,
    top_accent: Option<Color32>,
) {
    let resp = egui::Frame::none()
        .fill(SURFACE)
        .stroke(Stroke::new(1.0_f32, BORDER))
        .rounding(Rounding::same(12.0))
        .inner_margin(Margin::same(14.0))
        .show(ui, |ui| {
            let w = (ui.available_width() - 28.0).max(100.0);
            ui.set_min_width(w);
            ui.set_min_height(84.0);
            ui.horizontal(|ui| {
                ui.allocate_ui(Vec2::new((w - 36.0).max(60.0), 22.0), |ui| {
                    ui.label(RichText::new(title).size(10.5).color(TEXT_MUTED).strong());
                });
                let (icon_rect, _) = ui.allocate_exact_size(Vec2::splat(26.0), egui::Sense::hover());
                ui.painter().rect_filled(icon_rect, Rounding::same(8.0), icon_bg);
                ui.painter().text(
                    icon_rect.center(),
                    egui::Align2::CENTER_CENTER,
                    icon_text,
                    egui::FontId::proportional(13.0),
                    icon_fg,
                );
            });
            ui.add_space(4.0);
            ui.label(RichText::new(value).size(22.0).color(value_color).strong());
            ui.add_space(2.0);
            ui.label(RichText::new(subtitle).size(11.0).color(TEXT_MUTED));
        });
    if let Some(accent) = top_accent {
        let r = resp.response.rect;
        let bar = egui::Rect::from_min_max(
            egui::pos2(r.left() + 1.0, r.top() + 1.0),
            egui::pos2(r.right() - 1.0, r.top() + 4.0),
        );
        ui.painter().rect_filled(
            bar,
            Rounding {
                nw: 11.0,
                ne: 11.0,
                sw: 0.0,
                se: 0.0,
            },
            accent,
        );
    }
}

pub fn format_short_qty(raw: &str) -> String {
    if let Ok(val) = raw.parse::<f64>() {
        if (val.fract()).abs() < 1e-6 {
            format!("{}", val as i64)
        } else {
            format!("{val:.2}")
        }
    } else {
        raw.to_owned()
    }
}

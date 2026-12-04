use crate::controller::{Page, PosApp};
use crate::view::theme::{
    card_frame, format_money, format_short_qty, kpi_card, payment_method_label, pill_badge,
    primary_button, secondary_button, stock_badge_colors, AMBER, BLUE_INFO, BORDER, DANGER,
    GREEN_OK, MINT_BG, MINT_SOFT, PRIMARY, PRIMARY_DARK, SURFACE_ALT, TEXT_DARK, TEXT_MUTED,
};
use eframe::egui::{self, Color32, Margin, RichText, Rounding, Stroke, Vec2};

pub fn show_dashboard(app: &mut PosApp, ui: &mut egui::Ui) {
    let user_name = app
        .session
        .as_ref()
        .map(|u| u.display_name.clone())
        .unwrap_or_default();

    egui::ScrollArea::vertical()
        .id_salt("dashboard-scroll")
        .auto_shrink([false, false])
        .show(ui, |ui| {
        // Hero card
        card_frame().show(ui, |ui| {
            ui.set_min_width((ui.available_width() - 32.0).max(200.0));
            ui.horizontal(|ui| {
                ui.vertical(|ui| {
                    ui.label(
                        RichText::new(format!("Bienvenido, {user_name}"))
                            .size(21.0)
                            .color(TEXT_DARK)
                            .strong(),
                    );
                    ui.label(
                        RichText::new("Resumen operativo en tiempo real desde SQLite")
                            .size(12.5)
                            .color(TEXT_MUTED),
                    );
                });
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.add(primary_button("▣ Abrir POS")).clicked() {
                        if app.cash_open {
                            app.navigate_to(Page::Pos);
                        } else {
                            app.admin_opening_cash = true;
                        }
                    }
                    if ui.add(secondary_button("💵 Control de caja")).clicked() {
                        app.navigate_to(Page::CashControl);
                    }
                    if ui.add(secondary_button("▧ Ventas")).clicked() {
                        app.navigate_to(Page::Sales);
                    }
                    if ui.add(secondary_button("↩ Devoluciones")).clicked() {
                        app.navigate_to(Page::Returns);
                    }
                    if ui.add(secondary_button("↻ Actualizar")).clicked() {
                        app.refresh_all_data();
                        app.set_info("Panel actualizado");
                    }
                });
            });
        });

        ui.add_space(12.0);

        // 5 equal KPI cards
        ui.columns(5, |cols| {
            kpi_card(
                &mut cols[0],
                "VENTAS DEL DÍA",
                &format_money(app.dashboard.daily_sales_cents),
                "Total cobrado hoy",
                PRIMARY,
            );
            kpi_card(
                &mut cols[1],
                "NÚMERO DE VENTAS",
                &app.dashboard.daily_sales_count.to_string(),
                "Tickets emitidos hoy",
                BLUE_INFO,
            );
            kpi_card(
                &mut cols[2],
                "PRODUCTOS ACTIVOS",
                &app.dashboard.active_products.to_string(),
                "Catálogo disponible",
                GREEN_OK,
            );
            kpi_card(
                &mut cols[3],
                "BAJO STOCK",
                &app.dashboard.low_stock.to_string(),
                "Requieren reposición",
                AMBER,
            );
            kpi_card(
                &mut cols[4],
                "AGOTADOS",
                &app.dashboard.out_of_stock.to_string(),
                "Sin existencias",
                DANGER,
            );
        });

        ui.add_space(12.0);

        // Middle row: Sales bar chart + Top products
        ui.columns(2, |cols| {
            card_frame().show(&mut cols[0], |ui| {
                ui.set_min_width((ui.available_width() - 32.0).max(200.0));
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("Actividad de ventas por día")
                            .size(15.0)
                            .color(TEXT_DARK)
                            .strong(),
                    );
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        pill_badge(
                            ui,
                            &format!("{} días", app.daily_sales_summary.len()),
                            MINT_BG,
                            PRIMARY_DARK,
                        );
                    });
                });
                ui.add_space(8.0);
                draw_daily_sales_chart(ui, &app.daily_sales_summary);
            });

            card_frame().show(&mut cols[1], |ui| {
                ui.set_min_width((ui.available_width() - 32.0).max(200.0));
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("Productos más vendidos")
                            .size(15.0)
                            .color(TEXT_DARK)
                            .strong(),
                    );
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        pill_badge(ui, "Top 5", MINT_BG, PRIMARY_DARK);
                    });
                });
                ui.add_space(8.0);
                if app.top_products.is_empty() {
                    ui.label(
                        RichText::new("Aún no hay ventas registradas para calcular el ranking.")
                            .color(TEXT_MUTED),
                    );
                } else {
                    for (idx, item) in app.top_products.iter().enumerate() {
                        egui::Frame::none()
                            .fill(if idx % 2 == 0 {
                                SURFACE_ALT
                            } else {
                                Color32::WHITE
                            })
                            .rounding(Rounding::same(8.0))
                            .inner_margin(Margin::symmetric(10.0, 7.0))
                            .show(ui, |ui| {
                                ui.horizontal(|ui| {
                                    pill_badge(
                                        ui,
                                        &format!("#{}", idx + 1),
                                        MINT_SOFT,
                                        PRIMARY_DARK,
                                    );
                                    ui.vertical(|ui| {
                                        ui.label(
                                            RichText::new(&item.name)
                                                .size(13.0)
                                                .color(TEXT_DARK)
                                                .strong(),
                                        );
                                        ui.label(
                                            RichText::new(format!(
                                                "{} · {} uds.",
                                                item.code,
                                                format_short_qty(&item.units)
                                            ))
                                            .size(11.0)
                                            .color(TEXT_MUTED),
                                        );
                                    });
                                    ui.with_layout(
                                        egui::Layout::right_to_left(egui::Align::Center),
                                        |ui| {
                                            ui.label(
                                                RichText::new(format_money(item.total_cents))
                                                    .size(13.5)
                                                    .color(PRIMARY)
                                                    .strong(),
                                            );
                                        },
                                    );
                                });
                            });
                        ui.add_space(4.0);
                    }
                }
            });
        });

        ui.add_space(12.0);

        // Bottom row: Recent sales + Inventory alerts
        ui.columns(2, |cols| {
            card_frame().show(&mut cols[0], |ui| {
                ui.set_min_width((ui.available_width() - 32.0).max(200.0));
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("Ventas recientes")
                            .size(15.0)
                            .color(TEXT_DARK)
                            .strong(),
                    );
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        if ui.add(secondary_button("Ver historial")).clicked() {
                            app.navigate_to(Page::Sales);
                        }
                    });
                });
                ui.add_space(8.0);
                if app.sales_history.is_empty() {
                    ui.label(RichText::new("No hay ventas registradas.").color(TEXT_MUTED));
                } else {
                    for (idx, sale) in app.sales_history.iter().take(6).enumerate() {
                        egui::Frame::none()
                            .fill(if idx % 2 == 0 {
                                SURFACE_ALT
                            } else {
                                Color32::WHITE
                            })
                            .rounding(Rounding::same(8.0))
                            .inner_margin(Margin::symmetric(10.0, 6.0))
                            .show(ui, |ui| {
                                ui.horizontal(|ui| {
                                    ui.vertical(|ui| {
                                        ui.label(
                                            RichText::new(&sale.folio)
                                                .size(12.5)
                                                .color(TEXT_DARK)
                                                .strong(),
                                        );
                                        ui.label(
                                            RichText::new(format!(
                                                "{} · {}",
                                                sale.sold_at, sale.cashier
                                            ))
                                            .size(11.0)
                                            .color(TEXT_MUTED),
                                        );
                                    });
                                    ui.with_layout(
                                        egui::Layout::right_to_left(egui::Align::Center),
                                        |ui| {
                                            ui.label(
                                                RichText::new(format_money(sale.total_cents))
                                                    .size(13.5)
                                                    .color(PRIMARY)
                                                    .strong(),
                                            );
                                            pill_badge(
                                                ui,
                                                payment_method_label(&sale.payment_method),
                                                SURFACE_ALT,
                                                TEXT_MUTED,
                                            );
                                        },
                                    );
                                });
                            });
                        ui.add_space(4.0);
                    }
                }
            });

            card_frame().show(&mut cols[1], |ui| {
                ui.set_min_width((ui.available_width() - 32.0).max(200.0));
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("Alertas de inventario")
                            .size(15.0)
                            .color(TEXT_DARK)
                            .strong(),
                    );
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        if ui.add(secondary_button("Ir a Inventario")).clicked() {
                            app.navigate_to(Page::Inventory);
                        }
                    });
                });
                ui.add_space(8.0);
                if app.inventory_alerts.is_empty() {
                    pill_badge(ui, "Todo el inventario está en niveles óptimos", MINT_SOFT, GREEN_OK);
                } else {
                    for (idx, prod) in app.inventory_alerts.iter().take(6).enumerate() {
                        let (bg, fg) = stock_badge_colors(&prod.stock, &prod.minimum_stock);
                        egui::Frame::none()
                            .fill(if idx % 2 == 0 {
                                SURFACE_ALT
                            } else {
                                Color32::WHITE
                            })
                            .rounding(Rounding::same(8.0))
                            .inner_margin(Margin::symmetric(10.0, 6.0))
                            .show(ui, |ui| {
                                ui.horizontal(|ui| {
                                    ui.vertical(|ui| {
                                        ui.label(
                                            RichText::new(&prod.name)
                                                .size(12.5)
                                                .color(TEXT_DARK)
                                                .strong(),
                                        );
                                        ui.label(
                                            RichText::new(format!(
                                                "{} · Mínimo {}",
                                                prod.code,
                                                format_short_qty(&prod.minimum_stock)
                                            ))
                                            .size(11.0)
                                            .color(TEXT_MUTED),
                                        );
                                    });
                                    ui.with_layout(
                                        egui::Layout::right_to_left(egui::Align::Center),
                                        |ui| {
                                            pill_badge(
                                                ui,
                                                &format!(
                                                    "{} {}",
                                                    format_short_qty(&prod.stock),
                                                    prod.unit
                                                ),
                                                bg,
                                                fg,
                                            );
                                        },
                                    );
                                });
                            });
                        ui.add_space(4.0);
                    }
                }
            });
        });
    });
}

fn draw_daily_sales_chart(
    ui: &mut egui::Ui,
    rows: &[crate::dao::sqlite_store::DailySalesSummaryItem],
) {
    let slice: Vec<_> = rows.iter().rev().take(7).rev().collect();
    let height = 185.0;
    let width = ui.available_width().max(240.0);
    let (rect, _) = ui.allocate_exact_size(Vec2::new(width, height), egui::Sense::hover());
    let painter = ui.painter();

    painter.rect_filled(rect, Rounding::same(10.0), SURFACE_ALT);
    painter.rect_stroke(rect, Rounding::same(10.0), Stroke::new(1.0_f32, BORDER));

    if slice.is_empty() {
        painter.text(
            rect.center(),
            egui::Align2::CENTER_CENTER,
            "Sin ventas registradas en el período",
            egui::FontId::proportional(13.0),
            TEXT_MUTED,
        );
        return;
    }

    let max_cents = slice
        .iter()
        .map(|r| r.total_cents)
        .max()
        .unwrap_or(1)
        .max(1);
    let pad_x = 18.0;
    let pad_top = 26.0;
    let pad_bottom = 28.0;
    let chart_h = (rect.height() - pad_top - pad_bottom).max(40.0);
    let step_w = (rect.width() - pad_x * 2.0) / slice.len() as f32;
    let bar_w = (step_w * 0.54).clamp(18.0, 48.0);

    for (i, row) in slice.iter().enumerate() {
        let ratio = (row.total_cents as f32 / max_cents as f32).clamp(0.05, 1.0);
        let h = chart_h * ratio;
        let cx = rect.left() + pad_x + step_w * (i as f32 + 0.5);
        let bottom = rect.bottom() - pad_bottom;
        let bar_rect = egui::Rect::from_min_max(
            egui::pos2(cx - bar_w * 0.5, bottom - h),
            egui::pos2(cx + bar_w * 0.5, bottom),
        );
        painter.rect_filled(bar_rect, Rounding::same(6.0), PRIMARY);

        let short_day = row.date.get(5..10).unwrap_or(&row.date);
        painter.text(
            egui::pos2(cx, bottom + 13.0),
            egui::Align2::CENTER_CENTER,
            short_day,
            egui::FontId::proportional(11.0),
            TEXT_MUTED,
        );
        painter.text(
            egui::pos2(cx, bar_rect.top() - 10.0),
            egui::Align2::CENTER_CENTER,
            format_money(row.total_cents),
            egui::FontId::proportional(10.5),
            TEXT_DARK,
        );
    }
}

use crate::controller::{CashMovementKind, Page, PosApp};
use crate::dao::sqlite_store::cash_denominations;
use crate::view::theme::{
    danger_button, format_money, format_short_qty, movement_type_label, pill_badge, primary_button,
    role_badge_colors, role_label, secondary_button, soft_strip_frame, user_avatar, AMBER,
    BLUE_BG, BLUE_INFO, BORDER, BORDER_STRONG, DANGER, DANGER_BG, GREEN_OK, MINT_BG,
    MINT_SOFT, PRIMARY, PRIMARY_DARK, SURFACE, TEXT_BODY, TEXT_DARK, TEXT_MUTED,
};
use bienestar_pos_engine::Money;
use eframe::egui::{self, Margin, RichText, Rounding, Stroke, Vec2};

pub fn show_all_modals(app: &mut PosApp, ctx: &egui::Context) {
    if app.show_checkout_modal {
        show_checkout_modal(app, ctx);
    }
    if app.show_managerial_modal {
        show_managerial_modal(app, ctx);
    }
    if app.show_corte_x_modal {
        show_corte_x_modal(app, ctx);
    }
    if app.show_corte_z_modal {
        show_corte_z_modal(app, ctx);
    }
    if app.cash_movement_modal.is_some() {
        show_cash_movement_modal(app, ctx);
    }
    if app.show_return_modal {
        show_return_modal(app, ctx);
    }
    // Supervisor auth modal renders last so it always stays on top
    if app.auth_modal.is_some() {
        show_auth_modal(app, ctx);
    }
}

fn show_checkout_modal(app: &mut PosApp, ctx: &egui::Context) {
    let mut open = app.show_checkout_modal;
    let total_cents = app.cart.total().cents() as i64;
    egui::Window::new("Cobrar Venta (F12)")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(egui::Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(660.0, 390.0))
        .show(ctx, |ui| {
            ui.columns(2, |cols| {
                // LEFT: Summary & Payment Method
                cols[0].vertical(|ui| {
                    soft_strip_frame().show(ui, |ui| {
                        ui.label(
                            RichText::new("TOTAL A COBRAR")
                                .size(11.0)
                                .color(TEXT_MUTED)
                                .strong(),
                        );
                        ui.label(
                            RichText::new(format_money(total_cents))
                                .size(28.0)
                                .color(PRIMARY)
                                .strong(),
                        );
                        ui.label(
                            RichText::new(format!(
                                "{} artículos · Subtotal {}",
                                app.cart.lines().len(),
                                format_money(app.cart.subtotal().cents() as i64)
                            ))
                            .size(11.5)
                            .color(TEXT_MUTED),
                        );
                    });

                    ui.add_space(12.0);
                    ui.label(
                        RichText::new("MÉTODO DE PAGO")
                            .size(11.0)
                            .color(TEXT_MUTED)
                            .strong(),
                    );
                    ui.add_space(6.0);
                    ui.horizontal(|ui| {
                        for (code, label) in [
                            ("CASH", "Efectivo"),
                            ("CARD", "Tarjeta"),
                            ("MIXED", "Mixto"),
                        ] {
                            let active = app.payment_mode == code;
                            let btn = if active {
                                primary_button(label)
                            } else {
                                secondary_button(label)
                            };
                            if ui.add(btn.min_size(Vec2::new(92.0, 36.0))).clicked() {
                                app.payment_mode = code.into();
                                if code == "CASH" {
                                    app.cash_input =
                                        format!("{}.{:02}", total_cents / 100, total_cents % 100);
                                } else if code == "CARD" {
                                    app.card_input =
                                        format!("{}.{:02}", total_cents / 100, total_cents % 100);
                                }
                            }
                        }
                    });

                    if app.payment_mode == "CARD" || app.payment_mode == "MIXED" {
                        ui.add_space(10.0);
                        ui.label(
                            RichText::new("Referencia de tarjeta (opcional)")
                                .size(12.0)
                                .color(TEXT_BODY),
                        );
                        ui.text_edit_singleline(&mut app.card_reference);
                    }
                });

                // RIGHT: Received amount + Quick buttons + Change box
                cols[1].vertical(|ui| {
                    if app.payment_mode == "CASH" {
                        ui.label(
                            RichText::new("MONTO RECIBIDO EN EFECTIVO")
                                .size(11.0)
                                .color(TEXT_MUTED)
                                .strong(),
                        );
                        ui.add_space(4.0);
                        egui::Frame::none()
                            .fill(SURFACE)
                            .stroke(Stroke::new(1.8_f32, PRIMARY))
                            .rounding(Rounding::same(10.0))
                            .inner_margin(Margin::symmetric(12.0, 8.0))
                            .show(ui, |ui| {
                                ui.horizontal(|ui| {
                                    ui.label(
                                        RichText::new("$").size(22.0).color(PRIMARY).strong(),
                                    );
                                    ui.add(
                                        egui::TextEdit::singleline(&mut app.cash_input)
                                            .frame(false)
                                            .font(egui::FontId::proportional(22.0)),
                                    );
                                });
                            });
                        ui.add_space(8.0);
                        ui.horizontal(|ui| {
                            if ui
                                .add(secondary_button("Exacto").min_size(Vec2::new(66.0, 30.0)))
                                .clicked()
                            {
                                app.cash_input =
                                    format!("{}.{:02}", total_cents / 100, total_cents % 100);
                            }
                            for (lbl, val) in [
                                ("$100", "100.00"),
                                ("$200", "200.00"),
                                ("$500", "500.00"),
                            ] {
                                if ui
                                    .add(secondary_button(lbl).min_size(Vec2::new(62.0, 30.0)))
                                    .clicked()
                                {
                                    app.cash_input = val.into();
                                }
                            }
                        });
                        ui.add_space(12.0);
                        let received_cents = Money::parse(&app.cash_input)
                            .map(|m| m.cents() as i64)
                            .unwrap_or(0);
                        let change_cents = received_cents - total_cents;
                        let (bg, fg, title) = if change_cents >= 0 {
                            (MINT_SOFT, PRIMARY_DARK, "CAMBIO A ENTREGAR")
                        } else {
                            (DANGER_BG, DANGER, "FALTA POR CUBRIR")
                        };
                        egui::Frame::none()
                            .fill(bg)
                            .rounding(Rounding::same(12.0))
                            .inner_margin(Margin::same(12.0))
                            .show(ui, |ui| {
                                ui.label(RichText::new(title).size(11.0).color(fg).strong());
                                ui.label(
                                    RichText::new(format_money(change_cents.abs()))
                                        .size(24.0)
                                        .color(fg)
                                        .strong(),
                                );
                            });
                    } else if app.payment_mode == "CARD" {
                        egui::Frame::none()
                            .fill(MINT_BG)
                            .rounding(Rounding::same(12.0))
                            .inner_margin(Margin::same(14.0))
                            .show(ui, |ui| {
                                ui.label(
                                    RichText::new("PAGO CON TARJETA")
                                        .size(11.0)
                                        .color(PRIMARY_DARK)
                                        .strong(),
                                );
                                ui.label(
                                    RichText::new(format_money(total_cents))
                                        .size(24.0)
                                        .color(PRIMARY_DARK)
                                        .strong(),
                                );
                                ui.label(
                                    RichText::new(
                                        "Se registrará como cobro exacto sin movimiento de efectivo en gaveta.",
                                    )
                                    .size(11.5)
                                    .color(TEXT_BODY),
                                );
                            });
                    } else {
                        ui.label(
                            RichText::new("DESGLOSE DE PAGO MIXTO")
                                .size(11.0)
                                .color(TEXT_MUTED)
                                .strong(),
                        );
                        ui.add_space(6.0);
                        egui::Grid::new("mixed-pay-grid")
                            .spacing(Vec2::new(8.0, 8.0))
                            .show(ui, |ui| {
                                ui.label("Efectivo recibido ($):");
                                ui.text_edit_singleline(&mut app.cash_input);
                                ui.end_row();
                                ui.label("Tarjeta ($):");
                                ui.text_edit_singleline(&mut app.card_input);
                                ui.end_row();
                                ui.label("Transferencia ($):");
                                ui.text_edit_singleline(&mut app.transfer_input);
                                ui.end_row();
                            });
                    }
                });
            });

            ui.add_space(16.0);
            ui.separator();
            ui.add_space(8.0);
            ui.horizontal(|ui| {
                if ui
                    .add(secondary_button("Cancelar").min_size(Vec2::new(110.0, 38.0)))
                    .clicked()
                {
                    app.show_checkout_modal = false;
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .add(primary_button("Confirmar Cobro").min_size(Vec2::new(180.0, 38.0)))
                        .clicked()
                    {
                        app.checkout();
                    }
                });
            });
        });
    if !open {
        app.show_checkout_modal = false;
    }
}

fn show_auth_modal(app: &mut PosApp, ctx: &egui::Context) {
    let Some(mut modal) = app.auth_modal.clone() else {
        return;
    };
    let mut keep_open = true;
    let mut should_submit = false;
    let mut should_cancel = false;

    egui::Window::new(&modal.title)
        .open(&mut keep_open)
        .collapsible(false)
        .resizable(false)
        .anchor(egui::Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(500.0, 420.0))
        .show(ctx, |ui| {
            ui.label(RichText::new(&modal.subtitle).size(12.5).color(TEXT_MUTED));
            ui.add_space(10.0);

            ui.label(
                RichText::new("SELECCIONA UN SUPERVISOR (ADMIN / ENCARGADO)")
                    .size(11.0)
                    .color(TEXT_MUTED)
                    .strong(),
            );
            ui.add_space(6.0);

            if modal.authorizers.is_empty() {
                ui.label(
                    RichText::new("No hay cuentas de Administrador o Encargado disponibles.")
                        .color(DANGER),
                );
            } else {
                egui::ScrollArea::vertical()
                    .max_height(130.0)
                    .show(ui, |ui| {
                        egui::Grid::new("auth-sup-grid")
                            .spacing(Vec2::new(8.0, 8.0))
                            .show(ui, |ui| {
                                for (idx, sup) in modal.authorizers.iter().enumerate() {
                                    let selected = modal
                                        .selected_username
                                        .eq_ignore_ascii_case(&sup.username);
                                    let (fill, stroke) = if selected {
                                        (MINT_BG, Stroke::new(1.8_f32, PRIMARY))
                                    } else {
                                        (SURFACE, Stroke::new(1.0_f32, BORDER))
                                    };
                                    let tile = egui::Frame::none()
                                        .fill(fill)
                                        .stroke(stroke)
                                        .rounding(Rounding::same(10.0))
                                        .inner_margin(Margin::same(8.0))
                                        .show(ui, |ui| {
                                            ui.set_min_width(210.0);
                                            ui.horizontal(|ui| {
                                                user_avatar(ui, &sup.display_name, &sup.role, 30.0);
                                                ui.vertical(|ui| {
                                                    ui.label(
                                                        RichText::new(&sup.display_name)
                                                            .size(12.5)
                                                            .color(TEXT_DARK)
                                                            .strong(),
                                                    );
                                                    let (bg, fg) = role_badge_colors(&sup.role);
                                                    pill_badge(ui, role_label(&sup.role), bg, fg);
                                                });
                                            });
                                        });
                                    let click = ui.interact(
                                        tile.response.rect,
                                        ui.id().with(("sup_tile", sup.id)),
                                        egui::Sense::click(),
                                    );
                                    if click.clicked() {
                                        modal.selected_username = sup.username.clone();
                                        modal.error.clear();
                                    }
                                    if (idx + 1) % 2 == 0 {
                                        ui.end_row();
                                    }
                                }
                            });
                    });
            }

            ui.add_space(10.0);
            ui.label(
                RichText::new("Contraseña del supervisor")
                    .size(12.0)
                    .color(TEXT_BODY)
                    .strong(),
            );
            let pass_resp = ui.add_sized(
                Vec2::new(470.0, 34.0),
                egui::TextEdit::singleline(&mut modal.password).password(true),
            );
            if pass_resp.lost_focus() && ui.input(|i| i.key_pressed(egui::Key::Enter)) {
                should_submit = true;
            }

            ui.add_space(8.0);
            ui.label(
                RichText::new("Motivo (obligatorio)")
                    .size(12.0)
                    .color(TEXT_BODY)
                    .strong(),
            );
            ui.add_sized(
                Vec2::new(470.0, 34.0),
                egui::TextEdit::singleline(&mut modal.reason)
                    .hint_text("Ej. Cliente cambió de opinión / Error de captura"),
            );

            if !modal.error.is_empty() {
                ui.add_space(8.0);
                egui::Frame::none()
                    .fill(DANGER_BG)
                    .rounding(Rounding::same(8.0))
                    .inner_margin(Margin::symmetric(10.0, 6.0))
                    .show(ui, |ui| {
                        ui.label(RichText::new(&modal.error).color(DANGER).size(12.0));
                    });
            }

            ui.add_space(14.0);
            ui.horizontal(|ui| {
                if ui
                    .add(secondary_button("Cancelar").min_size(Vec2::new(110.0, 36.0)))
                    .clicked()
                {
                    should_cancel = true;
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .add(primary_button("Autorizar").min_size(Vec2::new(140.0, 36.0)))
                        .clicked()
                    {
                        should_submit = true;
                    }
                });
            });
        });

    if should_cancel || !keep_open {
        app.auth_modal = None;
    } else {
        app.auth_modal = Some(modal);
        if should_submit {
            app.submit_auth_modal();
        }
    }
}

fn show_managerial_modal(app: &mut PosApp, ctx: &egui::Context) {
    let mut open = app.show_managerial_modal;
    let is_admin = app.is_admin();
    egui::Window::new("Opciones Gerenciales")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(egui::Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(560.0, 360.0))
        .show(ctx, |ui| {
            ui.label(
                RichText::new("Operaciones de turno, caja y consultas administrativas")
                    .size(12.5)
                    .color(TEXT_MUTED),
            );
            ui.add_space(12.0);

            // Group 1: Turno y Caja Actual
            ui.label(
                RichText::new("TURNO Y CAJA ACTUAL")
                    .size(11.0)
                    .color(PRIMARY)
                    .strong(),
            );
            ui.add_space(6.0);
            ui.columns(2, |cols| {
                if cols[0]
                    .add(
                        secondary_button("＋ Entrada de efectivo")
                            .min_size(Vec2::new(250.0, 40.0)),
                    )
                    .clicked()
                {
                    app.show_managerial_modal = false;
                    app.mov_amount.clear();
                    app.mov_concept.clear();
                    app.mov_ref.clear();
                    app.cash_movement_modal = Some(CashMovementKind::CashIn);
                }
                cols[0].add_space(6.0);
                if cols[0]
                    .add(
                        secondary_button("🧾 Corte X (Parcial)")
                            .min_size(Vec2::new(250.0, 40.0)),
                    )
                    .clicked()
                {
                    app.show_managerial_modal = false;
                    app.generate_corte_x();
                }

                if cols[1]
                    .add(
                        secondary_button("− Retiro de efectivo")
                            .min_size(Vec2::new(250.0, 40.0)),
                    )
                    .clicked()
                {
                    app.show_managerial_modal = false;
                    app.mov_amount.clear();
                    app.mov_concept.clear();
                    app.mov_ref.clear();
                    app.cash_movement_modal = Some(CashMovementKind::CashOut);
                }
                cols[1].add_space(6.0);
                if cols[1]
                    .add(
                        primary_button("🔒 Corte Z / Cambio de turno")
                            .min_size(Vec2::new(250.0, 40.0)),
                    )
                    .clicked()
                {
                    app.show_managerial_modal = false;
                    app.refresh_cash_state();
                    app.z_counts = vec!["0".into(); 12];
                    app.z_notes.clear();
                    app.show_corte_z_modal = true;
                }
            });

            ui.add_space(14.0);
            ui.label(
                RichText::new("CONSULTAS Y GESTIÓN")
                    .size(11.0)
                    .color(PRIMARY)
                    .strong(),
            );
            ui.add_space(6.0);
            ui.columns(2, |cols| {
                if cols[0]
                    .add(secondary_button("↩ Devoluciones").min_size(Vec2::new(250.0, 40.0)))
                    .clicked()
                {
                    app.show_managerial_modal = false;
                    app.navigate_to(Page::Returns);
                }
                cols[0].add_space(6.0);
                if cols[0]
                    .add(
                        secondary_button("💵 Control de caja y gastos")
                            .min_size(Vec2::new(250.0, 40.0)),
                    )
                    .clicked()
                {
                    app.show_managerial_modal = false;
                    app.navigate_to(Page::CashControl);
                }

                if cols[1]
                    .add(
                        secondary_button("▧ Historial de ventas")
                            .min_size(Vec2::new(250.0, 40.0)),
                    )
                    .clicked()
                {
                    app.show_managerial_modal = false;
                    app.navigate_to(Page::Sales);
                }
                cols[1].add_space(6.0);
                if is_admin {
                    if cols[1]
                        .add(
                            secondary_button("🏠 Panel Administrativo")
                                .min_size(Vec2::new(250.0, 40.0)),
                        )
                        .clicked()
                    {
                        app.show_managerial_modal = false;
                        app.navigate_to(Page::Dashboard);
                    }
                } else if cols[1]
                    .add(danger_button("Cerrar sesión").min_size(Vec2::new(250.0, 40.0)))
                    .clicked()
                {
                    app.show_managerial_modal = false;
                    app.logout();
                }
            });
        });
    if !open {
        app.show_managerial_modal = false;
    }
}

fn show_corte_x_modal(app: &mut PosApp, ctx: &egui::Context) {
    let mut open = app.show_corte_x_modal;
    egui::Window::new("Corte X — Resumen de Turno Actual")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(egui::Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(620.0, 460.0))
        .show(ctx, |ui| {
            let Some(summary) = app.cash_summary.clone() else {
                ui.label("No hay turno abierto.");
                return;
            };
            ui.horizontal(|ui| {
                pill_badge(ui, "● TURNO ABIERTO", MINT_SOFT, GREEN_OK);
                ui.label(
                    RichText::new(format!(
                        "Folio Corte X: {}",
                        if app.last_corte_x_folio.is_empty() {
                            &summary.folio
                        } else {
                            &app.last_corte_x_folio
                        }
                    ))
                    .size(12.0)
                    .color(TEXT_MUTED),
                );
            });
            ui.add_space(10.0);

            // Hero expected cash card
            egui::Frame::none()
                .fill(MINT_BG)
                .stroke(Stroke::new(1.2_f32, PRIMARY))
                .rounding(Rounding::same(12.0))
                .inner_margin(Margin::same(14.0))
                .show(ui, |ui| {
                    ui.horizontal(|ui| {
                        ui.vertical(|ui| {
                            ui.label(
                                RichText::new("EFECTIVO ESPERADO EN CAJA")
                                    .size(11.0)
                                    .color(PRIMARY_DARK)
                                    .strong(),
                            );
                            ui.label(
                                RichText::new(format_money(summary.expected_cash_cents))
                                    .size(28.0)
                                    .color(PRIMARY_DARK)
                                    .strong(),
                            );
                        });
                        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                            ui.vertical(|ui| {
                                ui.label(
                                    RichText::new(format!("Cajero: {}", summary.opened_by_name))
                                        .size(12.0)
                                        .color(TEXT_DARK)
                                        .strong(),
                                );
                                ui.label(
                                    RichText::new(format!("Apertura: {}", summary.opened_at))
                                        .size(11.5)
                                        .color(TEXT_MUTED),
                                );
                            });
                        });
                    });
                });

            ui.add_space(12.0);
            // 2-column breakdown
            ui.columns(2, |cols| {
                soft_strip_frame().show(&mut cols[0], |ui| {
                    ui.label(
                        RichText::new("FLUJO DE EFECTIVO")
                            .size(11.0)
                            .color(PRIMARY)
                            .strong(),
                    );
                    ui.add_space(4.0);
                    kv_row(ui, "Fondo inicial", &format_money(summary.opening_fund_cents));
                    kv_row(ui, "+ Ventas en efectivo", &format_money(summary.sales_cash_cents));
                    kv_row(ui, "+ Entradas", &format_money(summary.cash_in_cents));
                    kv_row(ui, "− Retiros", &format_money(summary.cash_out_cents));
                    kv_row(ui, "− Gastos", &format_money(summary.expenses_cash_cents));
                    kv_row(ui, "− Devoluciones", &format_money(summary.refunds_cash_cents));
                });

                soft_strip_frame().show(&mut cols[1], |ui| {
                    ui.label(
                        RichText::new("RESUMEN DE VENTAS")
                            .size(11.0)
                            .color(PRIMARY)
                            .strong(),
                    );
                    ui.add_space(4.0);
                    let total_sales = summary.sales_cash_cents
                        + summary.sales_card_cents
                        + summary.sales_transfer_cents;
                    kv_row(ui, "Total ventas", &format_money(total_sales));
                    kv_row(ui, "Tickets emitidos", &summary.sales_count.to_string());
                    kv_row(ui, "Efectivo", &format_money(summary.sales_cash_cents));
                    kv_row(ui, "Tarjeta", &format_money(summary.sales_card_cents));
                    kv_row(
                        ui,
                        "Transferencia",
                        &format_money(summary.sales_transfer_cents),
                    );
                    kv_row(
                        ui,
                        "Devoluciones",
                        &format!("{} ({})", summary.refunds_count, format_money(summary.refunds_cash_cents)),
                    );
                });
            });

            ui.add_space(10.0);
            ui.label(
                RichText::new("ÚLTIMOS MOVIMIENTOS DEL TURNO")
                    .size(11.0)
                    .color(TEXT_MUTED)
                    .strong(),
            );
            egui::ScrollArea::vertical()
                .max_height(110.0)
                .show(ui, |ui| {
                    for m in app.cash_movements.iter().take(10) {
                        let (lbl, bg, fg) = movement_type_label(&m.movement_type);
                        ui.horizontal(|ui| {
                            pill_badge(ui, lbl, bg, fg);
                            ui.label(RichText::new(&m.concept).size(12.0).color(TEXT_DARK));
                            ui.with_layout(
                                egui::Layout::right_to_left(egui::Align::Center),
                                |ui| {
                                    ui.label(
                                        RichText::new(format_money(m.amount_cents))
                                            .size(12.0)
                                            .color(TEXT_DARK)
                                            .strong(),
                                    );
                                },
                            );
                        });
                    }
                });

            ui.add_space(10.0);
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui
                    .add(primary_button("Cerrar").min_size(Vec2::new(110.0, 34.0)))
                    .clicked()
                {
                    app.show_corte_x_modal = false;
                }
            });
        });
    if !open {
        app.show_corte_x_modal = false;
    }
}

fn show_corte_z_modal(app: &mut PosApp, ctx: &egui::Context) {
    let mut open = app.show_corte_z_modal;
    let expected_cents = app
        .cash_summary
        .as_ref()
        .map(|s| s.expected_cash_cents)
        .unwrap_or(0);
    let counted_cents = PosApp::counts_total_cents(&app.z_counts);
    let diff_cents = counted_cents - expected_cents;

    egui::Window::new("Arqueo y Corte Z")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(egui::Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(720.0, 560.0))
        .show(ctx, |ui| {
            // 3 Live KPI Cards
            ui.columns(3, |cols| {
                soft_strip_frame().show(&mut cols[0], |ui| {
                    ui.label(RichText::new("ESPERADO").size(10.5).color(TEXT_MUTED).strong());
                    ui.label(
                        RichText::new(format_money(expected_cents))
                            .size(20.0)
                            .color(TEXT_DARK)
                            .strong(),
                    );
                });
                soft_strip_frame().show(&mut cols[1], |ui| {
                    ui.label(RichText::new("CONTADO").size(10.5).color(PRIMARY).strong());
                    ui.label(
                        RichText::new(format_money(counted_cents))
                            .size(20.0)
                            .color(PRIMARY)
                            .strong(),
                    );
                });
                let (diff_bg, diff_fg, diff_lbl) = if diff_cents == 0 {
                    (MINT_SOFT, GREEN_OK, "CUADRADO")
                } else if diff_cents > 0 {
                    (BLUE_BG, BLUE_INFO, "SOBRANTE")
                } else {
                    (DANGER_BG, DANGER, "FALTANTE")
                };
                egui::Frame::none()
                    .fill(diff_bg)
                    .rounding(Rounding::same(10.0))
                    .inner_margin(Margin::symmetric(12.0, 8.0))
                    .show(&mut cols[2], |ui| {
                        ui.label(RichText::new(diff_lbl).size(10.5).color(diff_fg).strong());
                        ui.label(
                            RichText::new(format_money(diff_cents))
                                .size(20.0)
                                .color(diff_fg)
                                .strong(),
                        );
                    });
            });

            ui.add_space(12.0);
            let denoms = cash_denominations();

            // 2 aligned columns: BILLETES left (0..6), MONEDAS right (6..12)
            ui.columns(2, |cols| {
                soft_strip_frame().show(&mut cols[0], |ui| {
                    ui.label(RichText::new("BILLETES").size(11.0).color(PRIMARY).strong());
                    ui.add_space(6.0);
                    for i in 0..6 {
                        denomination_stepper_row(ui, denoms[i].label, denoms[i].value.cents() as i64, &mut app.z_counts[i]);
                    }
                });
                soft_strip_frame().show(&mut cols[1], |ui| {
                    ui.label(RichText::new("MONEDAS").size(11.0).color(PRIMARY).strong());
                    ui.add_space(6.0);
                    for i in 6..12 {
                        denomination_stepper_row(ui, denoms[i].label, denoms[i].value.cents() as i64, &mut app.z_counts[i]);
                    }
                });
            });

            ui.add_space(10.0);
            ui.label(
                RichText::new(if diff_cents != 0 {
                    "Observaciones de diferencia (obligatorio al existir faltante o sobrante)"
                } else {
                    "Observaciones de cierre (opcional)"
                })
                .size(12.0)
                .color(if diff_cents != 0 { AMBER } else { TEXT_BODY })
                .strong(),
            );
            ui.add_sized(
                Vec2::new(690.0, 44.0),
                egui::TextEdit::multiline(&mut app.z_notes)
                    .hint_text("Describe el motivo si existe diferencia en el arqueo..."),
            );

            ui.add_space(8.0);
            ui.checkbox(
                &mut app.z_logout_after_close,
                "Cerrar sesión al finalizar (Cambio de turno)",
            );

            ui.add_space(12.0);
            ui.horizontal(|ui| {
                if ui
                    .add(secondary_button("Cancelar").min_size(Vec2::new(110.0, 36.0)))
                    .clicked()
                {
                    app.show_corte_z_modal = false;
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .add(
                            primary_button("Confirmar Cierre y Corte Z")
                                .min_size(Vec2::new(220.0, 38.0)),
                        )
                        .clicked()
                    {
                        app.close_cash_z();
                    }
                });
            });
        });
    if !open {
        app.show_corte_z_modal = false;
    }
}

fn denomination_stepper_row(ui: &mut egui::Ui, label: &str, value_cents: i64, qty_text: &mut String) {
    let mut qty = qty_text.trim().parse::<i64>().unwrap_or(0).max(0);
    ui.horizontal(|ui| {
        ui.allocate_ui(Vec2::new(115.0, 24.0), |ui| {
            ui.label(RichText::new(label).size(12.5).color(TEXT_DARK));
        });
        if ui.small_button("−").clicked() && qty > 0 {
            qty -= 1;
            *qty_text = qty.to_string();
        }
        ui.add(egui::TextEdit::singleline(qty_text).desired_width(44.0));
        if ui.small_button("+").clicked() {
            qty += 1;
            *qty_text = qty.to_string();
        }
        let sub = qty_text.trim().parse::<i64>().unwrap_or(0).max(0) * value_cents;
        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
            ui.label(
                RichText::new(format_money(sub))
                    .size(12.0)
                    .color(if sub > 0 { PRIMARY_DARK } else { TEXT_MUTED })
                    .strong(),
            );
        });
    });
    ui.add_space(4.0);
}

fn show_cash_movement_modal(app: &mut PosApp, ctx: &egui::Context) {
    let Some(kind) = app.cash_movement_modal else {
        return;
    };
    let title = match kind {
        CashMovementKind::CashIn => "Registrar Entrada de Efectivo",
        CashMovementKind::CashOut => "Registrar Retiro de Efectivo",
        CashMovementKind::Expense => "Registrar Gasto de Caja",
    };
    let mut open = true;
    egui::Window::new(title)
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(egui::Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(420.0, 260.0))
        .show(ctx, |ui| {
            ui.label(RichText::new("Importe ($ MXN)").size(12.0).color(TEXT_BODY).strong());
            ui.add_sized(
                Vec2::new(390.0, 34.0),
                egui::TextEdit::singleline(&mut app.mov_amount).hint_text("Ej. 200.00"),
            );
            ui.add_space(8.0);
            ui.label(RichText::new("Concepto / Motivo").size(12.0).color(TEXT_BODY).strong());
            ui.add_sized(
                Vec2::new(390.0, 34.0),
                egui::TextEdit::singleline(&mut app.mov_concept)
                    .hint_text("Ej. Cambio para caja / Pago a proveedor"),
            );
            ui.add_space(8.0);
            ui.label(RichText::new("Referencia / Categoría (opcional)").size(12.0).color(TEXT_MUTED));
            ui.add_sized(
                Vec2::new(390.0, 32.0),
                egui::TextEdit::singleline(&mut app.mov_ref),
            );
            ui.add_space(14.0);
            ui.horizontal(|ui| {
                if ui.add(secondary_button("Cancelar")).clicked() {
                    app.cash_movement_modal = None;
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.add(primary_button("Guardar movimiento")).clicked() {
                        app.submit_cash_movement();
                    }
                });
            });
        });
    if !open {
        app.cash_movement_modal = None;
    }
}

fn show_return_modal(app: &mut PosApp, ctx: &egui::Context) {
    let mut open = app.show_return_modal;
    let sale_info = app
        .selected_return_sale
        .and_then(|id| app.sales_history.iter().find(|s| s.id == id))
        .cloned();
    egui::Window::new("Devolver productos")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(egui::Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(720.0, 500.0))
        .show(ctx, |ui| {
            if let Some(sale) = &sale_info {
                soft_strip_frame().show(ui, |ui| {
                    ui.horizontal(|ui| {
                        ui.label(
                            RichText::new(format!("Venta {}", sale.folio))
                                .size(15.0)
                                .color(TEXT_DARK)
                                .strong(),
                        );
                        ui.label(
                            RichText::new(format!("· {} · {}", sale.sold_at, sale.cashier))
                                .size(12.0)
                                .color(TEXT_MUTED),
                        );
                        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                            if ui.add(secondary_button("Devolver todo")).clicked() {
                                for line in &app.returnable_lines {
                                    app.return_quantities.insert(
                                        line.sale_line_id,
                                        format_short_qty(&line.returnable_quantity),
                                    );
                                }
                            }
                        });
                    });
                });
            }

            ui.add_space(10.0);
            egui::ScrollArea::vertical()
                .max_height(210.0)
                .show(ui, |ui| {
                    egui::Grid::new("return-modal-lines")
                        .striped(true)
                        .spacing(Vec2::new(10.0, 8.0))
                        .show(ui, |ui| {
                            for hdr in [
                                "Producto",
                                "Disponible",
                                "A devolver",
                                "Reintegrar stock",
                                "Precio",
                                "Restante",
                            ] {
                                ui.label(RichText::new(hdr).size(11.5).color(TEXT_MUTED).strong());
                            }
                            ui.end_row();
                            for line in app.returnable_lines.clone() {
                                ui.label(
                                    RichText::new(format!("{} · {}", line.code, line.name))
                                        .size(12.5)
                                        .color(TEXT_DARK),
                                );
                                ui.label(format_short_qty(&line.returnable_quantity));
                                let can_return = line.returnable_quantity != "0"
                                    && line.returnable_quantity != "0.0000";
                                ui.add_enabled_ui(can_return, |ui| {
                                    ui.add(
                                        egui::TextEdit::singleline(
                                            app.return_quantities
                                                .entry(line.sale_line_id)
                                                .or_default(),
                                        )
                                        .desired_width(64.0),
                                    );
                                });
                                let mut restock = app.return_restock.contains(&line.sale_line_id);
                                if ui.checkbox(&mut restock, "Sí").changed() {
                                    if restock {
                                        app.return_restock.insert(line.sale_line_id);
                                    } else {
                                        app.return_restock.remove(&line.sale_line_id);
                                    }
                                }
                                ui.label(format!("${}", line.unit_price));
                                ui.label(
                                    RichText::new(format_money(line.remaining_refund_cents))
                                        .color(PRIMARY_DARK)
                                        .strong(),
                                );
                                ui.end_row();
                            }
                        });
                });

            ui.add_space(10.0);
            ui.label(RichText::new("Motivo rápido:").size(11.5).color(TEXT_MUTED));
            ui.horizontal_wrapped(|ui| {
                for chip in [
                    "Producto dañado",
                    "Producto caducado",
                    "Error en cobro",
                    "Cliente desistió",
                ] {
                    if ui
                        .add(
                            egui::Button::new(RichText::new(chip).size(11.5).color(PRIMARY_DARK))
                                .fill(MINT_BG)
                                .stroke(Stroke::new(1.0_f32, BORDER_STRONG))
                                .rounding(Rounding::same(14.0)),
                        )
                        .clicked()
                    {
                        app.return_reason = chip.into();
                    }
                }
            });
            ui.add_space(6.0);
            ui.horizontal(|ui| {
                ui.label(RichText::new("Motivo:").strong());
                ui.add_sized(
                    Vec2::new(360.0, 32.0),
                    egui::TextEdit::singleline(&mut app.return_reason)
                        .hint_text("Describe el motivo de la devolución"),
                );
                egui::ComboBox::from_id_salt("return-refund-method")
                    .selected_text(match app.refund_method.as_str() {
                        "CARD" => "Tarjeta",
                        "TRANSFER" => "Transferencia",
                        _ => "Efectivo",
                    })
                    .show_ui(ui, |ui| {
                        ui.selectable_value(&mut app.refund_method, "CASH".into(), "Efectivo");
                        ui.selectable_value(&mut app.refund_method, "CARD".into(), "Tarjeta");
                        ui.selectable_value(
                            &mut app.refund_method,
                            "TRANSFER".into(),
                            "Transferencia",
                        );
                    });
            });

            ui.add_space(14.0);
            ui.horizontal(|ui| {
                if ui.add(secondary_button("Cancelar")).clicked() {
                    app.show_return_modal = false;
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .add(
                            primary_button("Confirmar devolución")
                                .min_size(Vec2::new(190.0, 38.0)),
                        )
                        .clicked()
                    {
                        app.submit_return();
                    }
                });
            });
        });
    if !open {
        app.show_return_modal = false;
    }
}

fn kv_row(ui: &mut egui::Ui, label: &str, value: &str) {
    ui.horizontal(|ui| {
        ui.label(RichText::new(label).size(12.0).color(TEXT_BODY));
        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
            ui.label(RichText::new(value).size(12.0).color(TEXT_DARK).strong());
        });
    });
}

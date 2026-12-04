use crate::controller::{Page, PosApp};
use crate::dao::sqlite_store::cash_denominations;
use crate::view::theme::{
    brand_logo, card_frame, format_money, pill_badge, primary_button, role_badge_colors,
    role_label, secondary_button, soft_strip_frame, user_avatar, BG_CANVAS, BORDER, BORDER_STRONG,
    DANGER, DANGER_BG, MINT_BG, PRIMARY, SURFACE, TEXT_BODY, TEXT_DARK, TEXT_MUTED,
};
use eframe::egui::{self, Align, Layout, Margin, RichText, Rounding, Stroke, Vec2};

pub fn show_login(app: &mut PosApp, ctx: &egui::Context) {
    egui::CentralPanel::default()
        .frame(egui::Frame::none().fill(BG_CANVAS))
        .show(ctx, |ui| {
            let avail = ui.available_size();
            let card_w = 560.0_f32.min(avail.x - 32.0).max(320.0);
            let margin_x = ((avail.x - card_w) * 0.5).max(16.0);
            let top_space = ((avail.y - 520.0) * 0.35).max(24.0);

            egui::ScrollArea::vertical()
                .id_salt("login-scroll")
                .auto_shrink([false, false])
                .show(ui, |ui| {
                    ui.add_space(top_space);
                    ui.horizontal(|ui| {
                        ui.add_space(margin_x);
                        ui.allocate_ui_with_layout(
                            Vec2::new(card_w, 0.0),
                            Layout::top_down(Align::Min),
                            |ui| {
                                card_frame().show(ui, |ui| {
                                    let inner_w = card_w - 32.0;
                                    ui.set_min_width(inner_w);
                                    ui.set_max_width(inner_w);

                                    // Header
                                    ui.horizontal(|ui| {
                                        brand_logo(ui, 42.0);
                                        ui.add_space(8.0);
                                        ui.vertical(|ui| {
                                            ui.label(
                                                RichText::new("Bienestar POS")
                                                    .size(22.0)
                                                    .color(TEXT_DARK)
                                                    .strong(),
                                            );
                                            ui.label(
                                                RichText::new(
                                                    "Selecciona tu cuenta e ingresa tu contraseña",
                                                )
                                                .size(12.5)
                                                .color(TEXT_MUTED),
                                            );
                                        });
                                    });

                                    ui.add_space(16.0);
                                    ui.label(
                                        RichText::new("CUENTAS ACTIVAS")
                                            .size(11.0)
                                            .color(TEXT_MUTED)
                                            .strong(),
                                    );
                                    ui.add_space(6.0);

                                    if app.login_users.is_empty() {
                                        soft_strip_frame().show(ui, |ui| {
                                            ui.label(
                                                RichText::new(
                                                    "No se encontraron usuarios activos en SQLite.",
                                                )
                                                .color(DANGER),
                                            );
                                            ui.horizontal(|ui| {
                                                ui.label("Usuario:");
                                                ui.text_edit_singleline(&mut app.username);
                                            });
                                        });
                                    } else {
                                        let users = app.login_users.clone();
                                        let cols = if users.len() <= 1 { 1 } else { 2 };
                                        let tile_w =
                                            ((inner_w - 10.0 * (cols as f32 - 1.0)) / cols as f32)
                                                .floor();
                                        egui::ScrollArea::vertical()
                                            .id_salt("login-users-list")
                                            .max_height(210.0)
                                            .show(ui, |ui| {
                                                for chunk in users.chunks(cols) {
                                                    ui.horizontal(|ui| {
                                                        for user in chunk {
                                                            let selected = app
                                                                .username
                                                                .eq_ignore_ascii_case(
                                                                    &user.username,
                                                                );
                                                            let (fill, stroke) = if selected {
                                                                (
                                                                    MINT_BG,
                                                                    Stroke::new(2.0_f32, PRIMARY),
                                                                )
                                                            } else {
                                                                (
                                                                    SURFACE,
                                                                    Stroke::new(1.0_f32, BORDER),
                                                                )
                                                            };
                                                            ui.allocate_ui_with_layout(
                                                                Vec2::new(tile_w, 78.0),
                                                                Layout::top_down(Align::Min),
                                                                |ui| {
                                                                    let resp = egui::Frame::none()
                                                                        .fill(fill)
                                                                        .stroke(stroke)
                                                                        .rounding(Rounding::same(
                                                                            12.0,
                                                                        ))
                                                                        .inner_margin(Margin::same(
                                                                            10.0,
                                                                        ))
                                                                        .show(ui, |ui| {
                                                                            ui.set_min_width(
                                                                                tile_w - 22.0,
                                                                            );
                                                                            ui.set_max_width(
                                                                                tile_w - 22.0,
                                                                            );
                                                                            ui.set_min_height(52.0);
                                                                            ui.horizontal(|ui| {
                                                                                user_avatar(
                                                                                    ui,
                                                                                    &user.display_name,
                                                                                    &user.role,
                                                                                    34.0,
                                                                                );
                                                                                ui.vertical(|ui| {
                                                                                    ui.label(
                                                                                        RichText::new(
                                                                                            &user.display_name,
                                                                                        )
                                                                                        .size(13.0)
                                                                                        .color(TEXT_DARK)
                                                                                        .strong(),
                                                                                    );
                                                                                    ui.horizontal(|ui| {
                                                                                        let (bg, fg) =
                                                                                            role_badge_colors(&user.role);
                                                                                        pill_badge(
                                                                                            ui,
                                                                                            role_label(&user.role),
                                                                                            bg,
                                                                                            fg,
                                                                                        );
                                                                                        ui.label(
                                                                                            RichText::new(format!(
                                                                                                "@{}",
                                                                                                user.username
                                                                                            ))
                                                                                            .size(10.5)
                                                                                            .color(TEXT_MUTED),
                                                                                        );
                                                                                    });
                                                                                });
                                                                            });
                                                                        });
                                                                    let click = ui.interact(
                                                                        resp.response.rect,
                                                                        ui.id().with((
                                                                            "login_tile",
                                                                            user.id,
                                                                        )),
                                                                        egui::Sense::click(),
                                                                    );
                                                                    if click.clicked() {
                                                                        app.username =
                                                                            user.username.clone();
                                                                        app.message.clear();
                                                                    }
                                                                },
                                                            );
                                                        }
                                                    });
                                                    ui.add_space(6.0);
                                                }
                                            });
                                    }

                                    ui.add_space(12.0);
                                    ui.label(
                                        RichText::new("Contraseña")
                                            .size(12.5)
                                            .color(TEXT_BODY)
                                            .strong(),
                                    );
                                    ui.add_space(4.0);
                                    let pass_resp = ui.add_sized(
                                        Vec2::new(inner_w, 38.0),
                                        egui::TextEdit::singleline(&mut app.password)
                                            .password(true)
                                            .vertical_align(Align::Center)
                                            .margin(Margin::symmetric(12.0, 9.0))
                                            .hint_text("Ingresa tu contraseña y presiona Enter"),
                                    );
                                    let enter = pass_resp.lost_focus()
                                        && ui.input(|i| i.key_pressed(egui::Key::Enter));

                                    if !app.message.is_empty() {
                                        ui.add_space(8.0);
                                        let (bg, fg) = if app.message_is_error {
                                            (DANGER_BG, DANGER)
                                        } else {
                                            (MINT_BG, PRIMARY)
                                        };
                                        egui::Frame::none()
                                            .fill(bg)
                                            .rounding(Rounding::same(8.0))
                                            .inner_margin(Margin::symmetric(10.0, 6.0))
                                            .show(ui, |ui| {
                                                ui.set_min_width(inner_w - 20.0);
                                                ui.label(
                                                    RichText::new(&app.message)
                                                        .color(fg)
                                                        .size(12.5),
                                                );
                                            });
                                    }

                                    ui.add_space(14.0);
                                    let submit = ui
                                        .add_sized(
                                            Vec2::new(inner_w, 42.0),
                                            primary_button("Iniciar sesión"),
                                        )
                                        .clicked();
                                    if submit || enter {
                                        app.login();
                                    }
                                });
                            },
                        );
                    });
                    ui.add_space(24.0);
                });
        });
}

pub fn show_open_cash(app: &mut PosApp, ctx: &egui::Context) {
    let user_name = app
        .session
        .as_ref()
        .map(|u| u.display_name.clone())
        .unwrap_or_default();
    let user_role = app
        .session
        .as_ref()
        .map(|u| u.role.clone())
        .unwrap_or_default();
    let is_admin = app.is_admin();

    egui::TopBottomPanel::top("open-cash-top")
        .show_separator_line(false)
        .frame(
            egui::Frame::none()
                .fill(SURFACE)
                .stroke(Stroke::new(1.0_f32, BORDER))
                .inner_margin(Margin::symmetric(20.0, 10.0)),
        )
        .show(ctx, |ui| {
            ui.horizontal(|ui| {
                brand_logo(ui, 34.0);
                ui.add_space(4.0);
                ui.label(
                    RichText::new("Bienestar")
                        .size(19.0)
                        .color(TEXT_DARK)
                        .strong(),
                );
                pill_badge(ui, "Apertura de Caja", MINT_BG, PRIMARY);
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.add(secondary_button("Cerrar sesión")).clicked() {
                        app.logout();
                    }
                    if is_admin && ui.add(secondary_button("< Volver al Dashboard")).clicked() {
                        app.admin_opening_cash = false;
                        app.page = Page::Dashboard;
                    }
                });
            });
        });

    egui::CentralPanel::default()
        .frame(egui::Frame::none().fill(BG_CANVAS))
        .show(ctx, |ui| {
            let avail = ui.available_size();
            let card_w = 560.0_f32.min(avail.x - 32.0).max(340.0);
            let margin_x = ((avail.x - card_w) * 0.5).max(16.0);

            egui::ScrollArea::vertical()
                .id_salt("open-cash-scroll")
                .auto_shrink([false, false])
                .show(ui, |ui| {
                    ui.add_space(24.0);
                    ui.horizontal(|ui| {
                        ui.add_space(margin_x);
                        ui.allocate_ui_with_layout(
                            Vec2::new(card_w, 0.0),
                            Layout::top_down(Align::Min),
                            |ui| {
                                card_frame().show(ui, |ui| {
                                    let inner_w = card_w - 32.0;
                                    ui.set_min_width(inner_w);
                                    ui.set_max_width(inner_w);

                                    ui.label(
                                        RichText::new("Apertura de Turno y Fondo de Caja")
                                            .size(20.0)
                                            .color(TEXT_DARK)
                                            .strong(),
                                    );
                                    ui.label(
                                        RichText::new(
                                            "Captura el efectivo inicial con el que comienzas tu turno en CAJA-1.",
                                        )
                                        .size(12.5)
                                        .color(TEXT_MUTED),
                                    );
                                    ui.add_space(12.0);

                                    soft_strip_frame().show(ui, |ui| {
                                        ui.set_min_width(inner_w - 24.0);
                                        ui.columns(3, |cols| {
                                            cols[0].label(
                                                RichText::new("CAJERO")
                                                    .size(10.5)
                                                    .color(TEXT_MUTED)
                                                    .strong(),
                                            );
                                            cols[0].label(
                                                RichText::new(&user_name)
                                                    .size(13.0)
                                                    .color(TEXT_DARK)
                                                    .strong(),
                                            );
                                            cols[1].label(
                                                RichText::new("CAJA")
                                                    .size(10.5)
                                                    .color(TEXT_MUTED)
                                                    .strong(),
                                            );
                                            cols[1].label(
                                                RichText::new("CAJA-1")
                                                    .size(13.0)
                                                    .color(TEXT_DARK)
                                                    .strong(),
                                            );
                                            cols[2].label(
                                                RichText::new("ROL")
                                                    .size(10.5)
                                                    .color(TEXT_MUTED)
                                                    .strong(),
                                            );
                                            cols[2].label(
                                                RichText::new(role_label(&user_role))
                                                    .size(13.0)
                                                    .color(PRIMARY)
                                                    .strong(),
                                            );
                                        });
                                    });

                                    ui.add_space(14.0);
                                    ui.label(
                                        RichText::new("Fondo inicial ($ MXN)")
                                            .size(13.0)
                                            .color(TEXT_BODY)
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
                                                    RichText::new("$")
                                                        .size(22.0)
                                                        .color(PRIMARY)
                                                        .strong(),
                                                );
                                                if app.show_opening_breakdown {
                                                    let sum = PosApp::counts_total_cents(
                                                        &app.opening_counts,
                                                    );
                                                    app.opening_fund =
                                                        format!("{}.{:02}", sum / 100, sum % 100);
                                                }
                                                ui.add_enabled(
                                                    !app.show_opening_breakdown,
                                                    egui::TextEdit::singleline(
                                                        &mut app.opening_fund,
                                                    )
                                                    .frame(false)
                                                    .font(egui::FontId::proportional(22.0))
                                                    .desired_width(inner_w - 50.0),
                                                );
                                            });
                                        });

                                    ui.add_space(10.0);
                                    ui.horizontal_wrapped(|ui| {
                                        ui.label(
                                            RichText::new("Montos rápidos:")
                                                .size(12.0)
                                                .color(TEXT_MUTED),
                                        );
                                        for (label, val) in [
                                            ("$500", "500.00"),
                                            ("$1,000", "1000.00"),
                                            ("$1,500", "1500.00"),
                                            ("$2,000", "2000.00"),
                                        ] {
                                            if ui
                                                .add(
                                                    egui::Button::new(
                                                        RichText::new(label)
                                                            .color(PRIMARY)
                                                            .strong(),
                                                    )
                                                    .fill(MINT_BG)
                                                    .stroke(Stroke::new(1.0_f32, BORDER_STRONG))
                                                    .rounding(Rounding::same(8.0)),
                                                )
                                                .clicked()
                                            {
                                                app.show_opening_breakdown = false;
                                                app.opening_fund = val.into();
                                            }
                                        }
                                    });

                                    ui.add_space(10.0);
                                    ui.checkbox(
                                        &mut app.show_opening_breakdown,
                                        "Desglosar billetes y monedas (12 denominaciones)",
                                    );

                                    if app.show_opening_breakdown {
                                        ui.add_space(6.0);
                                        soft_strip_frame().show(ui, |ui| {
                                            let denoms = cash_denominations();
                                            egui::Grid::new("opening-breakdown-grid")
                                                .num_columns(4)
                                                .spacing(Vec2::new(12.0, 6.0))
                                                .show(ui, |ui| {
                                                    for i in 0..6 {
                                                        ui.label(
                                                            RichText::new(denoms[i].label)
                                                                .size(12.0)
                                                                .color(TEXT_DARK),
                                                        );
                                                        ui.add(
                                                            egui::TextEdit::singleline(
                                                                &mut app.opening_counts[i],
                                                            )
                                                            .desired_width(54.0),
                                                        );
                                                        let j = i + 6;
                                                        ui.label(
                                                            RichText::new(denoms[j].label)
                                                                .size(12.0)
                                                                .color(TEXT_DARK),
                                                        );
                                                        ui.add(
                                                            egui::TextEdit::singleline(
                                                                &mut app.opening_counts[j],
                                                            )
                                                            .desired_width(54.0),
                                                        );
                                                        ui.end_row();
                                                    }
                                                });
                                            ui.add_space(6.0);
                                            let sum =
                                                PosApp::counts_total_cents(&app.opening_counts);
                                            ui.label(
                                                RichText::new(format!(
                                                    "Total del desglose: {}",
                                                    format_money(sum)
                                                ))
                                                .color(PRIMARY)
                                                .strong(),
                                            );
                                        });
                                    }

                                    ui.add_space(10.0);
                                    ui.label(
                                        RichText::new("Observaciones (opcional)")
                                            .size(12.0)
                                            .color(TEXT_MUTED),
                                    );
                                    ui.add_sized(
                                        Vec2::new(inner_w, 32.0),
                                        egui::TextEdit::singleline(&mut app.opening_notes)
                                            .hint_text("Notas de apertura del turno"),
                                    );

                                    if !app.message.is_empty() {
                                        ui.add_space(8.0);
                                        let (bg, fg) = if app.message_is_error {
                                            (DANGER_BG, DANGER)
                                        } else {
                                            (MINT_BG, PRIMARY)
                                        };
                                        egui::Frame::none()
                                            .fill(bg)
                                            .rounding(Rounding::same(8.0))
                                            .inner_margin(Margin::symmetric(10.0, 6.0))
                                            .show(ui, |ui| {
                                                ui.set_min_width(inner_w - 20.0);
                                                ui.label(
                                                    RichText::new(&app.message)
                                                        .color(fg)
                                                        .size(12.5),
                                                );
                                            });
                                    }

                                    ui.add_space(16.0);
                                    if ui
                                        .add_sized(
                                            Vec2::new(inner_w, 44.0),
                                            primary_button("Abrir Caja e Iniciar Turno"),
                                        )
                                        .clicked()
                                    {
                                        app.open_cash();
                                    }
                                });
                            },
                        );
                    });
                    ui.add_space(24.0);
                });
        });
}

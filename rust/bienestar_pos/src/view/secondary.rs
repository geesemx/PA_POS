use crate::controller::{CashMovementKind, Page, PosApp};
use crate::view::theme::{
    brand_logo, card_frame, danger_button, format_datetime, format_money, format_short_qty,
    kpi_card, kpi_card_java, movement_type_label, nav_pill, payment_method_label, pill_badge,
    primary_button, role_badge_colors, role_label, secondary_button, soft_strip_frame,
    stock_badge_colors, AMBER, AMBER_BG, BLUE_INFO, BORDER, DANGER, DANGER_BG, GREEN_OK, MINT_BG,
    MINT_SOFT, PRIMARY, PRIMARY_DARK, PURPLE, SURFACE, SURFACE_ALT, TEXT_BODY, TEXT_DARK,
    TEXT_MUTED,
};
use eframe::egui::{self, Align, Color32, Layout, Margin, RichText, Rounding, Stroke, Vec2};

pub fn show_top_nav_bar(app: &mut PosApp, ctx: &egui::Context) {
    let (module_title, module_sub) = match app.page {
        Page::Dashboard => ("Dashboard", "Resumen ejecutivo y estado del negocio"),
        Page::CashControl => ("Control de caja", "Turno, efectivo y movimientos auditables"),
        Page::Products => ("Productos", "Catálogo, precios y administración de artículos"),
        Page::Categories => ("Categorías", "Categorías y subcategorías del catálogo"),
        Page::Inventory => ("Inventario", "Entradas, salidas y ajustes auditados"),
        Page::Sales => ("Historial de ventas", "Consulta, filtra y reimprime tickets"),
        Page::Returns => ("Devoluciones", "Consulta ventas elegibles y administra devoluciones"),
        Page::Users => ("Usuarios", "Cuentas activas, roles y auditoría"),
        Page::Pos => ("POS", "Punto de venta"),
    };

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
    let is_supervisor = app.is_supervisor();

    egui::TopBottomPanel::top("bienestar-top-header")
        .show_separator_line(false)
        .frame(
            egui::Frame::none()
                .fill(SURFACE)
                .stroke(Stroke::new(1.0_f32, BORDER))
                .inner_margin(Margin::symmetric(20.0, 10.0)),
        )
        .show(ctx, |ui| {
            // Row 1: Disjoint Left (Brand + Module) and Right (< Punto de venta + Compact User Pill)
            let total_w = ui.available_width();
            let right_w = 345.0_f32.min(total_w * 0.45);
            let left_w = (total_w - right_w - 12.0).max(220.0);

            ui.horizontal(|ui| {
                ui.allocate_ui_with_layout(
                    Vec2::new(left_w, 44.0),
                    Layout::left_to_right(Align::Center),
                    |ui| {
                        brand_logo(ui, 36.0);
                        ui.add_space(8.0);
                        ui.vertical(|ui| {
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("Bienestar")
                                        .size(19.0)
                                        .color(TEXT_DARK)
                                        .strong(),
                                );
                                pill_badge(ui, module_title, SURFACE_ALT, TEXT_MUTED);
                            });
                            ui.label(RichText::new(module_sub).size(11.5).color(TEXT_MUTED));
                        });
                    },
                );

                ui.allocate_ui_with_layout(
                    Vec2::new(right_w, 44.0),
                    Layout::right_to_left(Align::Center),
                    |ui| {
                        // Compact User Pill (fixed width so it never stretches!)
                        ui.allocate_ui_with_layout(
                            Vec2::new(178.0, 38.0),
                            Layout::left_to_right(Align::Center),
                            |ui| {
                                egui::Frame::none()
                                    .fill(SURFACE_ALT)
                                    .stroke(Stroke::new(1.0_f32, BORDER))
                                    .rounding(Rounding::same(18.0))
                                    .inner_margin(Margin::symmetric(12.0, 4.0))
                                    .show(ui, |ui| {
                                        ui.set_min_width(152.0);
                                        ui.set_max_width(152.0);
                                        ui.horizontal(|ui| {
                                            ui.allocate_ui(Vec2::new(108.0, 28.0), |ui| {
                                                ui.vertical(|ui| {
                                                    ui.add(
                                                        egui::Label::new(
                                                            RichText::new(&user_name)
                                                                .size(11.5)
                                                                .color(TEXT_DARK)
                                                                .strong(),
                                                        )
                                                        .truncate(),
                                                    );
                                                    ui.label(
                                                        RichText::new(role_label(&user_role).to_uppercase())
                                                            .size(9.5)
                                                            .color(TEXT_MUTED),
                                                    );
                                                });
                                            });
                                            if ui
                                                .add(
                                                    egui::Button::new(
                                                        RichText::new("Salir")
                                                            .size(10.5)
                                                            .color(TEXT_BODY),
                                                    )
                                                    .fill(SURFACE)
                                                    .stroke(Stroke::new(1.0_f32, BORDER))
                                                    .rounding(Rounding::same(8.0)),
                                                )
                                                .on_hover_text("Cerrar sesión")
                                                .clicked()
                                            {
                                                app.logout();
                                            }
                                        });
                                    });
                            },
                        );

                        ui.add_space(8.0);
                        if ui
                            .add(
                                primary_button("< Punto de venta")
                                    .min_size(Vec2::new(142.0, 36.0)),
                            )
                            .clicked()
                        {
                            if app.cash_open {
                                app.navigate_to(Page::Pos);
                            } else {
                                app.admin_opening_cash = true;
                            }
                        }
                    },
                );
            });

            ui.add_space(10.0);
            // Row 2: Horizontal nav pills matching Java screenshot
            ui.horizontal_wrapped(|ui| {
                if is_admin && nav_pill(ui, "Dashboard", app.page == Page::Dashboard).clicked() {
                    app.navigate_to(Page::Dashboard);
                }
                if nav_pill(ui, "Control de caja", app.page == Page::CashControl).clicked() {
                    app.navigate_to(Page::CashControl);
                }
                if nav_pill(ui, "Productos", app.page == Page::Products).clicked() {
                    app.navigate_to(Page::Products);
                }
                if nav_pill(ui, "Ventas", app.page == Page::Sales).clicked() {
                    app.navigate_to(Page::Sales);
                }
                if nav_pill(ui, "Devoluciones", app.page == Page::Returns).clicked() {
                    if app.is_cashier() && app.page != Page::Returns {
                        app.request_open_returns();
                    } else {
                        app.navigate_to(Page::Returns);
                    }
                }
                if is_admin && nav_pill(ui, "Categorías", app.page == Page::Categories).clicked() {
                    app.navigate_to(Page::Categories);
                }
                if is_supervisor
                    && nav_pill(ui, "Inventario", app.page == Page::Inventory).clicked()
                {
                    app.navigate_to(Page::Inventory);
                }
                if is_admin && nav_pill(ui, "Usuarios", app.page == Page::Users).clicked() {
                    app.navigate_to(Page::Users);
                }
            });
        });
}

pub fn show_feedback_banner(app: &mut PosApp, ui: &mut egui::Ui) {
    if app.message.is_empty() {
        return;
    }
    let (bg, fg) = if app.message_is_error {
        (DANGER_BG, DANGER)
    } else {
        (MINT_BG, PRIMARY_DARK)
    };
    egui::Frame::none()
        .fill(bg)
        .rounding(Rounding::same(10.0))
        .inner_margin(Margin::symmetric(14.0, 8.0))
        .show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.label(RichText::new(&app.message).color(fg).size(12.5).strong());
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.small_button("×").clicked() {
                        app.message.clear();
                    }
                });
            });
        });
    ui.add_space(10.0);
}

pub fn show_cash_control(app: &mut PosApp, ui: &mut egui::Ui) {
    egui::ScrollArea::vertical()
        .id_salt("cash-control-scroll")
        .auto_shrink([false, false])
        .show(ui, |ui| {
        let summary = app.cash_summary.clone();
        // Header strip
        ui.horizontal(|ui| {
            if let Some(s) = &summary {
                pill_badge(
                    ui,
                    &format!("Turno abierto · {}", s.folio),
                    MINT_SOFT,
                    GREEN_OK,
                );
                ui.label(
                    RichText::new(format!("Cajero: {} · Apertura {}", s.opened_by_name, s.opened_at))
                        .size(12.0)
                        .color(TEXT_MUTED),
                );
            } else {
                pill_badge(ui, "Turno cerrado", DANGER_BG, DANGER);
            }
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui.add(secondary_button("Actualizar")).clicked() {
                    app.refresh_cash_state();
                    app.refresh_histories();
                }
            });
        });
        ui.add_space(10.0);

        // KPI Cards
        let (opening, expected, cash_in, outflows, refunds) = if let Some(s) = &summary {
            (
                s.opening_fund_cents,
                s.expected_cash_cents,
                s.cash_in_cents,
                s.cash_out_cents + s.expenses_cash_cents,
                s.refunds_cash_cents,
            )
        } else {
            (0, 0, 0, 0, 0)
        };
        ui.columns(5, |cols| {
            kpi_card(
                &mut cols[0],
                "FONDO INICIAL",
                &format_money(opening),
                "Apertura del turno",
                BLUE_INFO,
            );
            kpi_card(
                &mut cols[1],
                "EFECTIVO ESPERADO",
                &format_money(expected),
                "Saldo actual en caja",
                PRIMARY,
            );
            kpi_card(
                &mut cols[2],
                "ENTRADAS",
                &format_money(cash_in),
                "Ingresos manuales",
                GREEN_OK,
            );
            kpi_card(
                &mut cols[3],
                "RETIROS Y GASTOS",
                &format_money(outflows),
                "Salidas de efectivo",
                AMBER,
            );
            kpi_card(
                &mut cols[4],
                "DEVOLUCIONES",
                &format_money(refunds),
                "Reembolsos en efectivo",
                DANGER,
            );
        });

        ui.add_space(12.0);
        // Action toolbar
        card_frame().show(ui, |ui| {
            ui.horizontal_wrapped(|ui| {
                if !app.cash_open {
                    if ui.add(primary_button("Abrir caja")).clicked() {
                        app.admin_opening_cash = true;
                    }
                } else {
                    if ui.add(secondary_button("+ Entrada de efectivo")).clicked() {
                        app.mov_amount.clear();
                        app.mov_concept.clear();
                        app.mov_ref.clear();
                        app.cash_movement_modal = Some(CashMovementKind::CashIn);
                    }
                    if ui.add(secondary_button("− Retiro")).clicked() {
                        if app.is_supervisor() {
                            app.mov_amount.clear();
                            app.mov_concept.clear();
                            app.mov_ref.clear();
                            app.cash_movement_modal = Some(CashMovementKind::CashOut);
                        } else {
                            app.open_auth_modal(
                                crate::controller::AuthPurpose::CashOut,
                                "CASH_OUT",
                                "Autorización para retiro de efectivo",
                                "Un Administrador o Encargado debe autorizar el retiro de efectivo de la caja.",
                            );
                        }
                    }
                    if ui.add(secondary_button("Registrar gasto")).clicked() {
                        app.mov_amount.clear();
                        app.mov_concept.clear();
                        app.mov_ref.clear();
                        app.cash_movement_modal = Some(CashMovementKind::Expense);
                    }
                    if ui.add(secondary_button("Generar Corte X")).clicked() {
                        app.generate_corte_x();
                    }
                    if ui.add(primary_button("Arqueo y Corte Z")).clicked() {
                        app.refresh_cash_state();
                        app.z_counts = vec!["0".into(); 12];
                        app.z_notes.clear();
                        app.show_corte_z_modal = true;
                    }
                }
            });
        });

        ui.add_space(12.0);
        // Movements + Z History side by side
        ui.columns(2, |cols| {
            card_frame().show(&mut cols[0], |ui| {
                ui.set_min_width((ui.available_width() - 32.0).max(200.0));
                ui.label(
                    RichText::new("Movimientos del turno")
                        .size(15.0)
                        .color(TEXT_DARK)
                        .strong(),
                );
                ui.add_space(8.0);
                egui::ScrollArea::vertical()
                    .id_salt("cash-movements-scroll")
                    .max_height(280.0)
                    .auto_shrink([false, false])
                    .show(ui, |ui| {
                        if app.cash_movements.is_empty() {
                            ui.label(RichText::new("Sin movimientos registrados.").color(TEXT_MUTED));
                        } else {
                            for (i, m) in app.cash_movements.iter().enumerate() {
                                let (lbl, bg, fg) = movement_type_label(&m.movement_type);
                                egui::Frame::none()
                                    .fill(if i % 2 == 0 { SURFACE_ALT } else { Color32::WHITE })
                                    .rounding(Rounding::same(8.0))
                                    .inner_margin(Margin::symmetric(10.0, 6.0))
                                    .show(ui, |ui| {
                                        ui.horizontal(|ui| {
                                            pill_badge(ui, lbl, bg, fg);
                                            ui.vertical(|ui| {
                                                ui.label(
                                                    RichText::new(&m.concept)
                                                        .size(12.5)
                                                        .color(TEXT_DARK)
                                                        .strong(),
                                                );
                                                ui.label(
                                                    RichText::new(format!(
                                                        "{} · {}",
                                                        m.occurred_at, m.reference
                                                    ))
                                                    .size(10.5)
                                                    .color(TEXT_MUTED),
                                                );
                                            });
                                            ui.with_layout(
                                                egui::Layout::right_to_left(egui::Align::Center),
                                                |ui| {
                                                    ui.label(
                                                        RichText::new(format_money(m.amount_cents))
                                                            .size(13.0)
                                                            .color(TEXT_DARK)
                                                            .strong(),
                                                    );
                                                },
                                            );
                                        });
                                    });
                                ui.add_space(3.0);
                            }
                        }
                    });
            });

            card_frame().show(&mut cols[1], |ui| {
                ui.set_min_width((ui.available_width() - 32.0).max(200.0));
                ui.label(
                    RichText::new("Historial de Cortes Z")
                        .size(15.0)
                        .color(TEXT_DARK)
                        .strong(),
                );
                ui.add_space(8.0);
                egui::ScrollArea::vertical()
                    .id_salt("cash-z-history-scroll")
                    .max_height(280.0)
                    .auto_shrink([false, false])
                    .show(ui, |ui| {
                        if app.z_history.is_empty() {
                            ui.label(RichText::new("Aún no hay Cortes Z registrados.").color(TEXT_MUTED));
                        } else {
                            egui::Grid::new("cash-z-table")
                                .striped(true)
                                .spacing(Vec2::new(12.0, 8.0))
                                .show(ui, |ui| {
                                    for hdr in ["Folio", "Fecha", "Esperado", "Contado", "Dif."] {
                                        ui.label(
                                            RichText::new(hdr)
                                                .size(11.5)
                                                .color(TEXT_MUTED)
                                                .strong(),
                                        );
                                    }
                                    ui.end_row();
                                    for z in &app.z_history {
                                        ui.label(RichText::new(&z.folio).size(11.5).strong());
                                        ui.label(RichText::new(&z.created_at).size(11.5));
                                        ui.label(format_money(z.expected_cents));
                                        ui.label(format_money(z.counted_cents));
                                        let color = if z.difference_cents == 0 {
                                            GREEN_OK
                                        } else {
                                            DANGER
                                        };
                                        ui.label(
                                            RichText::new(format_money(z.difference_cents))
                                                .color(color)
                                                .strong(),
                                        );
                                        ui.end_row();
                                    }
                                });
                        }
                    });
            });
        });
    });
}

pub fn show_sales(app: &mut PosApp, ui: &mut egui::Ui) {
    let query = app.sales_search.trim().to_ascii_lowercase();
    let pay_filter = app.sales_payment_filter.clone();
    let filtered: Vec<_> = app
        .sales_history
        .iter()
        .filter(|s| {
            let matches_text = query.is_empty()
                || s.folio.to_ascii_lowercase().contains(&query)
                || s.cashier.to_ascii_lowercase().contains(&query);
            let matches_pay = pay_filter == "ALL" || s.payment_method == pay_filter;
            matches_text && matches_pay
        })
        .cloned()
        .collect();

    let total_cents: i64 = filtered.iter().map(|s| s.total_cents).sum();
    let count = filtered.len() as i64;
    let avg_cents = if count > 0 {
        (total_cents + count / 2) / count
    } else {
        0
    };
    let total_items: i64 = filtered.iter().map(|s| s.item_count).sum();

    egui::ScrollArea::vertical()
        .id_salt("sales-main-scroll")
        .auto_shrink([false, false])
        .show(ui, |ui| {
            // 4 KPI cards matching Java Ventas screenshot
            ui.columns(4, |cols| {
                kpi_card_java(
                    &mut cols[0],
                    "TOTAL FILTRADO",
                    &format_money(total_cents),
                    PRIMARY,
                    "Suma de ventas visibles",
                    "$",
                    MINT_SOFT,
                    PRIMARY_DARK,
                    Some(PRIMARY),
                );
                kpi_card_java(
                    &mut cols[1],
                    "VENTAS ENCONTRADAS",
                    &count.to_string(),
                    TEXT_DARK,
                    "Tickets en consulta",
                    "#",
                    MINT_SOFT,
                    PRIMARY_DARK,
                    None,
                );
                kpi_card_java(
                    &mut cols[2],
                    "TICKET PROMEDIO",
                    &format_money(avg_cents),
                    TEXT_DARK,
                    "Promedio por operación",
                    "~",
                    AMBER_BG,
                    AMBER,
                    None,
                );
                kpi_card_java(
                    &mut cols[3],
                    "ARTÍCULOS VENDIDOS",
                    &total_items.to_string(),
                    TEXT_DARK,
                    "Unidades en el periodo",
                    "=",
                    Color32::from_rgb(0xED, 0xE9, 0xFE),
                    PURPLE,
                    None,
                );
            });

            ui.add_space(12.0);

            // Filter card (2 rows matching Java screenshot)
            card_frame().show(ui, |ui| {
                ui.set_min_width((ui.available_width() - 32.0).max(200.0));
                ui.horizontal_wrapped(|ui| {
                    ui.add(
                        egui::TextEdit::singleline(&mut app.sales_search)
                            .hint_text("Buscar por folio o cajero...")
                            .desired_width(320.0),
                    );
                    ui.add(
                        egui::TextEdit::singleline(&mut app.period_from)
                            .hint_text("Desde (AAAA-MM-DD)")
                            .desired_width(130.0),
                    );
                    ui.add(
                        egui::TextEdit::singleline(&mut app.period_to)
                            .hint_text("Hasta (AAAA-MM-DD)")
                            .desired_width(130.0),
                    );
                    egui::ComboBox::from_id_salt("sales-pay-filter")
                        .selected_text(match app.sales_payment_filter.as_str() {
                            "CASH" => "Efectivo",
                            "CARD" => "Tarjeta",
                            "TRANSFER" => "Transferencia",
                            "MIXED" => "Mixto",
                            _ => "Todas",
                        })
                        .width(110.0)
                        .show_ui(ui, |ui| {
                            ui.selectable_value(&mut app.sales_payment_filter, "ALL".into(), "Todas");
                            ui.selectable_value(&mut app.sales_payment_filter, "CASH".into(), "Efectivo");
                            ui.selectable_value(&mut app.sales_payment_filter, "CARD".into(), "Tarjeta");
                            ui.selectable_value(&mut app.sales_payment_filter, "TRANSFER".into(), "Transferencia");
                            ui.selectable_value(&mut app.sales_payment_filter, "MIXED".into(), "Mixto");
                        });
                    if ui.add(primary_button("Buscar")).clicked() {
                        app.refresh_histories();
                    }
                    if ui.add(secondary_button("Limpiar")).clicked() {
                        app.sales_search.clear();
                        app.period_from.clear();
                        app.period_to.clear();
                        app.sales_payment_filter = "ALL".into();
                        app.sales_quick_period = "ALL".into();
                        app.refresh_histories();
                    }
                    if ui.add(secondary_button("Exportar CSV")).clicked() {
                        let from = (!app.period_from.trim().is_empty())
                            .then_some(app.period_from.trim());
                        let to =
                            (!app.period_to.trim().is_empty()).then_some(app.period_to.trim());
                        if let (Some(user), Ok(service)) = (app.session.as_ref(), &app.store) {
                            match service.export_sales_csv(user.id, from, to) {
                                Ok(path) => app.set_info(format!("CSV listo: {}", path.display())),
                                Err(err) => app.set_error(err),
                            }
                        }
                    }
                });

                ui.add_space(8.0);
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("Periodo rápido:")
                            .size(12.0)
                            .color(TEXT_MUTED),
                    );
                    if nav_pill(ui, "Todas", app.sales_quick_period == "ALL").clicked() {
                        app.sales_quick_period = "ALL".into();
                        app.period_from.clear();
                        app.period_to.clear();
                        app.refresh_histories();
                    }
                    if nav_pill(ui, "Hoy", app.sales_quick_period == "TODAY").clicked() {
                        app.sales_quick_period = "TODAY".into();
                        if let Some(today) = app.daily_sales_summary.last().map(|d| d.date.clone()) {
                            app.period_from = today.clone();
                            app.period_to = today;
                            app.refresh_histories();
                        }
                    }
                });
            });

            ui.add_space(12.0);

            // 2-column split matching Java Ventas (65% left table / 35% right live detail panel)
            let total_w = ui.available_width();
            let left_w = (total_w * 0.64).max(400.0);
            let right_w = (total_w - left_w - 14.0).max(260.0);
            let mut select_sale = None;
            let mut export_ticket_sale = None;

            ui.horizontal_top(|ui| {
                ui.allocate_ui_with_layout(
                    Vec2::new(left_w, 420.0),
                    Layout::top_down(Align::Min),
                    |ui| {
                        card_frame().show(ui, |ui| {
                            let inner_w = (left_w - 32.0).max(240.0);
                            ui.set_min_width(inner_w);
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("Historial de ventas")
                                        .size(15.0)
                                        .color(TEXT_DARK)
                                        .strong(),
                                );
                                pill_badge(
                                    ui,
                                    &format!("{} ventas", filtered.len()),
                                    MINT_BG,
                                    PRIMARY_DARK,
                                );
                                ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                                    ui.label(
                                        RichText::new("Clic para ver detalle · doble clic para ticket")
                                            .size(11.0)
                                            .color(TEXT_MUTED),
                                    );
                                });
                            });
                            ui.add_space(8.0);

                            // Header row
                            egui::Frame::none()
                                .fill(SURFACE_ALT)
                                .rounding(Rounding::same(8.0))
                                .inner_margin(Margin::symmetric(10.0, 7.0))
                                .show(ui, |ui| {
                                    ui.set_min_width(inner_w - 20.0);
                                    ui.horizontal(|ui| {
                                        col_header(ui, "Folio", inner_w * 0.28);
                                        col_header(ui, "Fecha y hora", inner_w * 0.20);
                                        col_header(ui, "Cajero", inner_w * 0.18);
                                        col_header(ui, "Art.", inner_w * 0.08);
                                        col_header(ui, "Pago", inner_w * 0.13);
                                        col_header(ui, "Total", inner_w * 0.11);
                                    });
                                });

                            ui.add_space(4.0);
                            egui::ScrollArea::vertical()
                                .id_salt("sales-table-scroll")
                                .max_height(330.0)
                                .auto_shrink([false, false])
                                .show(ui, |ui| {
                                    for sale in &filtered {
                                        let selected = app.selected_sale_id == Some(sale.id);
                                        let row_bg = if selected { MINT_SOFT } else { SURFACE };
                                        let row_resp = egui::Frame::none()
                                            .fill(row_bg)
                                            .stroke(Stroke::new(
                                                if selected { 1.2_f32 } else { 0.5_f32 },
                                                if selected { PRIMARY } else { BORDER },
                                            ))
                                            .rounding(Rounding::same(8.0))
                                            .inner_margin(Margin::symmetric(10.0, 8.0))
                                            .show(ui, |ui| {
                                                ui.set_min_width(inner_w - 20.0);
                                                ui.horizontal(|ui| {
                                                    ui.allocate_ui(
                                                        Vec2::new(inner_w * 0.28, 22.0),
                                                        |ui| {
                                                            ui.add(
                                                                egui::Label::new(
                                                                    RichText::new(&sale.folio)
                                                                        .size(12.0)
                                                                        .color(TEXT_DARK)
                                                                        .strong(),
                                                                )
                                                                .truncate(),
                                                            );
                                                        },
                                                    );
                                                    ui.allocate_ui(
                                                        Vec2::new(inner_w * 0.20, 22.0),
                                                        |ui| {
                                                            ui.label(
                                                                RichText::new(format_datetime(
                                                                    &sale.sold_at,
                                                                ))
                                                                .size(12.0)
                                                                .color(TEXT_BODY),
                                                            );
                                                        },
                                                    );
                                                    ui.allocate_ui(
                                                        Vec2::new(inner_w * 0.18, 22.0),
                                                        |ui| {
                                                            ui.add(
                                                                egui::Label::new(
                                                                    RichText::new(&sale.cashier)
                                                                        .size(12.0)
                                                                        .color(TEXT_BODY),
                                                                )
                                                                .truncate(),
                                                            );
                                                        },
                                                    );
                                                    ui.allocate_ui(
                                                        Vec2::new(inner_w * 0.08, 22.0),
                                                        |ui| {
                                                            let (c, _) = ui.allocate_exact_size(
                                                                Vec2::splat(22.0),
                                                                egui::Sense::hover(),
                                                            );
                                                            ui.painter().circle_filled(
                                                                c.center(),
                                                                11.0,
                                                                MINT_BG,
                                                            );
                                                            ui.painter().text(
                                                                c.center(),
                                                                egui::Align2::CENTER_CENTER,
                                                                sale.item_count.to_string(),
                                                                egui::FontId::proportional(11.0),
                                                                PRIMARY_DARK,
                                                            );
                                                        },
                                                    );
                                                    ui.allocate_ui(
                                                        Vec2::new(inner_w * 0.13, 22.0),
                                                        |ui| {
                                                            pill_badge(
                                                                ui,
                                                                payment_method_label(
                                                                    &sale.payment_method,
                                                                ),
                                                                SURFACE_ALT,
                                                                TEXT_BODY,
                                                            );
                                                        },
                                                    );
                                                    ui.allocate_ui(
                                                        Vec2::new(inner_w * 0.11, 22.0),
                                                        |ui| {
                                                            ui.label(
                                                                RichText::new(format_money(
                                                                    sale.total_cents,
                                                                ))
                                                                .size(12.5)
                                                                .color(TEXT_DARK)
                                                                .strong(),
                                                            );
                                                        },
                                                    );
                                                });
                                            });
                                        let click = ui.interact(
                                            row_resp.response.rect,
                                            ui.id().with(("sale_row", sale.id)),
                                            egui::Sense::click(),
                                        );
                                        if click.double_clicked() {
                                            export_ticket_sale = Some(sale.id);
                                        } else if click.clicked() {
                                            select_sale = Some(sale.id);
                                        }
                                        ui.add_space(4.0);
                                    }
                                });
                        });
                    },
                );

                ui.add_space(14.0);

                // Right column: Selected Sale Detail Card (matching Java right panel!)
                ui.allocate_ui_with_layout(
                    Vec2::new(right_w, 420.0),
                    Layout::top_down(Align::Min),
                    |ui| {
                        card_frame().show(ui, |ui| {
                            let inner_w = (right_w - 32.0).max(200.0);
                            ui.set_min_width(inner_w);
                            ui.set_min_height(388.0);
                            if let Some(sale) = app
                                .selected_sale_id
                                .and_then(|id| filtered.iter().find(|s| s.id == id))
                                .or_else(|| filtered.first())
                            {
                                ui.horizontal(|ui| {
                                    ui.label(
                                        RichText::new(&sale.folio)
                                            .size(14.5)
                                            .color(TEXT_DARK)
                                            .strong(),
                                    );
                                    pill_badge(
                                        ui,
                                        payment_method_label(&sale.payment_method),
                                        MINT_BG,
                                        PRIMARY_DARK,
                                    );
                                });
                                ui.label(
                                    RichText::new(format!(
                                        "{} · Cajero: {}",
                                        format_datetime(&sale.sold_at),
                                        sale.cashier
                                    ))
                                    .size(11.5)
                                    .color(TEXT_MUTED),
                                );
                                ui.add_space(10.0);
                                ui.separator();
                                ui.add_space(8.0);
                                ui.horizontal(|ui| {
                                    ui.label(
                                        RichText::new("PRODUCTOS VENDIDOS")
                                            .size(10.5)
                                            .color(TEXT_MUTED)
                                            .strong(),
                                    );
                                    ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                                        let n = app.selected_sale_lines.len();
                                        pill_badge(
                                            ui,
                                            &format!(
                                                "{n} {}",
                                                if n == 1 { "producto" } else { "productos" }
                                            ),
                                            SURFACE_ALT,
                                            TEXT_MUTED,
                                        );
                                    });
                                });
                                ui.add_space(8.0);
                                egui::ScrollArea::vertical()
                                    .id_salt("sales-detail-lines")
                                    .max_height(215.0)
                                    .auto_shrink([false, false])
                                    .show(ui, |ui| {
                                        for line in &app.selected_sale_lines {
                                            egui::Frame::none()
                                                .fill(SURFACE_ALT)
                                                .stroke(Stroke::new(1.0_f32, BORDER))
                                                .rounding(Rounding::same(10.0))
                                                .inner_margin(Margin::same(10.0))
                                                .show(ui, |ui| {
                                                    ui.set_min_width(inner_w - 22.0);
                                                    ui.horizontal(|ui| {
                                                        ui.allocate_ui(
                                                            Vec2::new((inner_w - 98.0).max(100.0), 36.0),
                                                            |ui| {
                                                                ui.vertical(|ui| {
                                                                    ui.label(
                                                                        RichText::new(&line.name)
                                                                            .size(12.0)
                                                                            .color(TEXT_DARK)
                                                                            .strong(),
                                                                    );
                                                                    ui.label(
                                                                        RichText::new(format!(
                                                                            "{} x ${}",
                                                                            format_short_qty(&line.sold_quantity),
                                                                            line.unit_price
                                                                        ))
                                                                        .size(11.0)
                                                                        .color(TEXT_MUTED),
                                                                    );
                                                                });
                                                            },
                                                        );
                                                        ui.with_layout(
                                                            Layout::right_to_left(Align::Center),
                                                            |ui| {
                                                                ui.label(
                                                                    RichText::new(format_money(
                                                                        line.remaining_refund_cents,
                                                                    ))
                                                                    .size(12.5)
                                                                    .color(TEXT_DARK)
                                                                    .strong(),
                                                                );
                                                            },
                                                        );
                                                    });
                                                });
                                            ui.add_space(6.0);
                                        }
                                    });
                                ui.add_space(10.0);
                                if ui
                                    .add_sized(
                                        Vec2::new(inner_w, 36.0),
                                        primary_button("Ver ticket HTML"),
                                    )
                                    .clicked()
                                {
                                    export_ticket_sale = Some(sale.id);
                                }
                            } else {
                                ui.label(
                                    RichText::new("Selecciona una venta para ver su detalle.")
                                        .color(TEXT_MUTED),
                                );
                            }
                        });
                    },
                );
            });

            if let Some(id) = select_sale {
                app.select_sale_for_detail(id);
            }
            if let Some(id) = export_ticket_sale {
                if let Ok(service) = &app.store {
                    match service.export_ticket_html(id) {
                        Ok(path) => app.set_info(format!("Ticket HTML listo: {}", path.display())),
                        Err(err) => app.set_error(err),
                    }
                }
            }
        });
}

fn col_header(ui: &mut egui::Ui, label: &str, width: f32) {
    ui.allocate_ui(Vec2::new(width, 18.0), |ui| {
        ui.label(RichText::new(label).size(11.5).color(TEXT_MUTED).strong());
    });
}

pub fn show_returns(app: &mut PosApp, ui: &mut egui::Ui) {
    // 2 Full-height tabs matching redesigned Java Returns:
    // Tab 0: Nueva Devolución
    // Tab 1: Historial de Devoluciones (N)
    ui.horizontal(|ui| {
        if nav_pill(ui, "Nueva Devolución", app.returns_tab == 0).clicked() {
            app.returns_tab = 0;
        }
        let hist_label = format!("Historial de Devoluciones ({})", app.return_history.len());
        if nav_pill(ui, &hist_label, app.returns_tab == 1).clicked() {
            app.returns_tab = 1;
            app.refresh_histories();
        }
    });
    ui.add_space(12.0);

    if app.returns_tab == 0 {
        // Filter bar
        card_frame().show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.add(
                    egui::TextEdit::singleline(&mut app.returns_search)
                        .hint_text("Buscar venta por folio o cajero...")
                        .desired_width(300.0),
                );
                if ui.add(primary_button("Buscar")).clicked() {
                    app.refresh_histories();
                }
                if ui.add(secondary_button("Limpiar")).clicked() {
                    app.returns_search.clear();
                    app.refresh_histories();
                }
            });
        });
        ui.add_space(12.0);

        let query = app.returns_search.trim().to_ascii_lowercase();
        let sales: Vec<_> = app
            .sales_history
            .iter()
            .filter(|s| {
                query.is_empty()
                    || s.folio.to_ascii_lowercase().contains(&query)
                    || s.cashier.to_ascii_lowercase().contains(&query)
            })
            .cloned()
            .collect();

        let total_w = ui.available_width();
        let left_w = (total_w * 0.62).max(360.0);
        let right_w = (total_w - left_w - 14.0).max(260.0);
        let mut clicked_sale = None;
        let mut open_modal_sale = None;

        ui.horizontal_top(|ui| {
            // Left: Eligible sales list
            ui.allocate_ui_with_layout(
                Vec2::new(left_w, 430.0),
                Layout::top_down(Align::Min),
                |ui| {
                card_frame().show(ui, |ui| {
                    ui.set_min_width((left_w - 32.0).max(200.0));
                    ui.horizontal(|ui| {
                        ui.label(
                            RichText::new("1. Selecciona una venta")
                                .size(15.0)
                                .color(TEXT_DARK)
                                .strong(),
                        );
                        pill_badge(
                            ui,
                            &format!("{} ventas", sales.len()),
                            MINT_BG,
                            PRIMARY_DARK,
                        );
                    });
                    ui.add_space(8.0);
                    egui::ScrollArea::vertical()
                        .id_salt("returns-sales-scroll")
                        .max_height(350.0)
                        .auto_shrink([false, false])
                        .show(ui, |ui| {
                            for sale in &sales {
                                let selected = app.selected_return_sale == Some(sale.id);
                                let (fill, stroke) = if selected {
                                    (MINT_BG, Stroke::new(1.6_f32, PRIMARY))
                                } else {
                                    (SURFACE_ALT, Stroke::new(1.0_f32, BORDER))
                                };
                                let row = egui::Frame::none()
                                    .fill(fill)
                                    .stroke(stroke)
                                    .rounding(Rounding::same(10.0))
                                    .inner_margin(Margin::symmetric(12.0, 8.0))
                                    .show(ui, |ui| {
                                        ui.horizontal(|ui| {
                                            ui.vertical(|ui| {
                                                ui.label(
                                                    RichText::new(&sale.folio)
                                                        .size(13.0)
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
                                                        RichText::new(format_money(
                                                            sale.total_cents,
                                                        ))
                                                        .size(14.0)
                                                        .color(PRIMARY_DARK)
                                                        .strong(),
                                                    );
                                                    pill_badge(
                                                        ui,
                                                        payment_method_label(&sale.payment_method),
                                                        SURFACE,
                                                        TEXT_BODY,
                                                    );
                                                },
                                            );
                                        });
                                    });
                                let resp = ui.interact(
                                    row.response.rect,
                                    ui.id().with(("ret_sale", sale.id)),
                                    egui::Sense::click(),
                                );
                                if resp.double_clicked() {
                                    open_modal_sale = Some(sale.id);
                                } else if resp.clicked() {
                                    clicked_sale = Some(sale.id);
                                }
                                ui.add_space(5.0);
                            }
                        });
                });
            });

            ui.add_space(14.0);

            // Right: Live preview panel + single primary action button
            ui.allocate_ui_with_layout(
                Vec2::new(right_w, 430.0),
                Layout::top_down(Align::Min),
                |ui| {
                card_frame().show(ui, |ui| {
                    ui.set_min_width((right_w - 32.0).max(200.0));
                    ui.label(
                        RichText::new("2. Detalle de la venta seleccionada")
                            .size(15.0)
                            .color(TEXT_DARK)
                            .strong(),
                    );
                    ui.add_space(8.0);
                    if let Some(sale_id) = app.selected_return_sale {
                        if let Some(sale) =
                            app.sales_history.iter().find(|s| s.id == sale_id).cloned()
                        {
                            soft_strip_frame().show(ui, |ui| {
                                ui.label(
                                    RichText::new(&sale.folio)
                                        .size(14.0)
                                        .color(PRIMARY_DARK)
                                        .strong(),
                                );
                                ui.label(
                                    RichText::new(format!(
                                        "{} · {} · {}",
                                        sale.sold_at,
                                        sale.cashier,
                                        format_money(sale.total_cents)
                                    ))
                                    .size(11.5)
                                    .color(TEXT_MUTED),
                                );
                            });
                            ui.add_space(8.0);
                            egui::ScrollArea::vertical()
                                .id_salt("returns-preview-scroll")
                                .max_height(210.0)
                                .auto_shrink([false, false])
                                .show(ui, |ui| {
                                    for line in &app.returnable_lines {
                                        ui.horizontal(|ui| {
                                            ui.label(
                                                RichText::new(&line.name)
                                                    .size(12.0)
                                                    .color(TEXT_DARK),
                                            );
                                            ui.with_layout(
                                                egui::Layout::right_to_left(egui::Align::Center),
                                                |ui| {
                                                    ui.label(
                                                        RichText::new(format!(
                                                            "Disp. {}/{}",
                                                            format_short_qty(
                                                                &line.returnable_quantity
                                                            ),
                                                            format_short_qty(&line.sold_quantity)
                                                        ))
                                                        .size(11.5)
                                                        .color(PRIMARY),
                                                    );
                                                },
                                            );
                                        });
                                        ui.add_space(3.0);
                                    }
                                });
                            ui.add_space(12.0);
                            if ui
                                .add_sized(
                                    Vec2::new(right_w - 36.0, 40.0),
                                    primary_button("Devolver productos"),
                                )
                                .clicked()
                            {
                                app.show_return_modal = true;
                            }
                            ui.add_space(6.0);
                            if ui
                                .add_sized(
                                    Vec2::new(right_w - 36.0, 32.0),
                                    secondary_button("Ver ticket HTML"),
                                )
                                .clicked()
                            {
                                if let Ok(service) = &app.store {
                                    match service.export_ticket_html(sale.id) {
                                        Ok(path) => {
                                            app.set_info(format!("Ticket HTML: {}", path.display()))
                                        }
                                        Err(err) => app.set_error(err),
                                    }
                                }
                            }
                        }
                    } else {
                        ui.label(
                            RichText::new(
                                "Haz clic en una venta de la lista para ver sus artículos elegibles y registrar una devolución.",
                            )
                            .color(TEXT_MUTED),
                        );
                    }
                });
            });
        });

        if let Some(id) = clicked_sale {
            app.load_returnable_sale(id);
        }
        if let Some(id) = open_modal_sale {
            app.load_returnable_sale(id);
            app.show_return_modal = true;
        }
    } else {
        // Tab 1: Persisted Returns History (always loaded from SQLite!)
        card_frame().show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new("Historial de devoluciones registradas")
                        .size(15.0)
                        .color(TEXT_DARK)
                        .strong(),
                );
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.add(secondary_button("Actualizar")).clicked() {
                        app.refresh_histories();
                    }
                });
            });
            ui.add_space(10.0);
            if app.return_history.is_empty() {
                ui.label(RichText::new("No hay devoluciones registradas aún.").color(TEXT_MUTED));
            } else {
                egui::ScrollArea::vertical()
                    .max_height(420.0)
                    .show(ui, |ui| {
                        egui::Grid::new("returns-history-table")
                            .striped(true)
                            .spacing(Vec2::new(14.0, 8.0))
                            .show(ui, |ui| {
                                for hdr in [
                                    "Folio devolución",
                                    "Venta",
                                    "Fecha y hora",
                                    "Responsable",
                                    "Método",
                                    "Motivo",
                                    "Reembolso",
                                    "Comprobante",
                                ] {
                                    ui.label(
                                        RichText::new(hdr).size(11.5).color(TEXT_MUTED).strong(),
                                    );
                                }
                                ui.end_row();
                                for item in app.return_history.clone() {
                                    ui.label(RichText::new(&item.folio).size(12.0).strong());
                                    ui.label(RichText::new(&item.sale_folio).size(12.0));
                                    ui.label(RichText::new(&item.returned_at).size(12.0));
                                    ui.label(RichText::new(&item.cashier).size(12.0));
                                    pill_badge(
                                        ui,
                                        payment_method_label(&item.refund_method),
                                        SURFACE_ALT,
                                        TEXT_BODY,
                                    );
                                    ui.label(RichText::new(&item.reason).size(12.0));
                                    ui.label(
                                        RichText::new(format_money(item.total_cents))
                                            .color(DANGER)
                                            .strong(),
                                    );
                                    if ui.add(secondary_button("Ver HTML")).clicked() {
                                        if let (Some(user), Ok(service)) =
                                            (app.session.as_ref(), &app.store)
                                        {
                                            match service.export_return_html(user.id, item.id) {
                                                Ok(path) => app.set_info(format!(
                                                    "Comprobante: {}",
                                                    path.display()
                                                )),
                                                Err(err) => app.set_error(err),
                                            }
                                        }
                                    }
                                    ui.end_row();
                                }
                            });
                    });
            }
        });
    }
}

pub fn show_products(app: &mut PosApp, ui: &mut egui::Ui) {
    ui.columns(2, |cols| {
        card_frame().show(&mut cols[0], |ui| {
            ui.set_min_width((ui.available_width() - 32.0).max(200.0));
            ui.horizontal(|ui| {
                ui.label(RichText::new("Catálogo de productos").size(15.0).strong());
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.add(primary_button("+ Nuevo")).clicked() {
                        app.clear_product_form();
                    }
                });
            });
            ui.add_space(6.0);
            ui.horizontal(|ui| {
                let r = ui.add(
                    egui::TextEdit::singleline(&mut app.product_filter)
                        .hint_text("Buscar producto...")
                        .desired_width(220.0),
                );
                if r.changed() {
                    app.refresh_products_admin();
                }
                if ui
                    .checkbox(&mut app.show_inactive_products, "Inactivos")
                    .changed()
                {
                    app.refresh_products_admin();
                }
            });
            ui.add_space(8.0);
            let mut edit_id = None;
            let mut toggle_item = None;
            egui::ScrollArea::vertical()
                .id_salt("admin-products-scroll")
                .max_height(430.0)
                .auto_shrink([false, false])
                .show(ui, |ui| {
                    for p in &app.admin_products {
                        let (sbg, sfg) = stock_badge_colors(&p.stock, &p.minimum_stock);
                        egui::Frame::none()
                            .fill(SURFACE_ALT)
                            .stroke(Stroke::new(1.0_f32, BORDER))
                            .rounding(Rounding::same(8.0))
                            .inner_margin(Margin::symmetric(10.0, 6.0))
                            .show(ui, |ui| {
                                ui.horizontal(|ui| {
                                    ui.vertical(|ui| {
                                        ui.label(
                                            RichText::new(format!("{} · {}", p.code, p.name))
                                                .size(12.5)
                                                .strong(),
                                        );
                                        ui.horizontal(|ui| {
                                            ui.label(
                                                RichText::new(format_money(p.price_cents))
                                                    .color(PRIMARY)
                                                    .strong(),
                                            );
                                            pill_badge(
                                                ui,
                                                &format!(
                                                    "{} {}",
                                                    format_short_qty(&p.stock),
                                                    p.unit
                                                ),
                                                sbg,
                                                sfg,
                                            );
                                        });
                                    });
                                    ui.with_layout(
                                        egui::Layout::right_to_left(egui::Align::Center),
                                        |ui| {
                                            let lbl = if p.active { "Desactivar" } else { "Activar" };
                                            if ui.small_button(lbl).clicked() {
                                                toggle_item = Some((p.id, !p.active));
                                            }
                                            if ui.small_button("Editar").clicked() {
                                                edit_id = Some(p.id);
                                            }
                                        },
                                    );
                                });
                            });
                        ui.add_space(4.0);
                    }
                });
            if let Some(id) = edit_id {
                app.load_product_form(id);
            }
            if let Some((id, active)) = toggle_item {
                if let (Some(user), Ok(service)) = (app.session.as_ref(), &app.store) {
                    match service.set_product_active(user.id, id, active) {
                        Ok(()) => {
                            app.set_info("Estado del producto actualizado");
                            app.refresh_products_admin();
                            app.refresh_catalog();
                        }
                        Err(e) => app.set_error(e),
                    }
                }
            }
        });

        card_frame().show(&mut cols[1], |ui| {
            ui.set_min_width((ui.available_width() - 32.0).max(200.0));
            ui.label(
                RichText::new(if app.editing_product_id.is_some() {
                    "Editar producto"
                } else {
                    "Nuevo producto"
                })
                .size(15.0)
                .strong(),
            );
            ui.add_space(8.0);
            egui::Grid::new("prod-form")
                .spacing(Vec2::new(10.0, 8.0))
                .show(ui, |ui| {
                    ui.label("Código interno:");
                    ui.text_edit_singleline(&mut app.prod_code);
                    ui.end_row();
                    ui.label("Código de barras:");
                    ui.text_edit_singleline(&mut app.prod_barcode);
                    ui.end_row();
                    ui.label("Nombre:");
                    ui.text_edit_singleline(&mut app.prod_name);
                    ui.end_row();
                    ui.label("Categoría:");
                    let cat_name = app
                        .categories
                        .iter()
                        .find(|c| Some(c.id) == app.prod_category_id)
                        .map(|c| c.name.as_str())
                        .unwrap_or("Seleccionar...");
                    egui::ComboBox::from_id_salt("prod-cat-cb")
                        .selected_text(cat_name)
                        .show_ui(ui, |ui| {
                            for c in app.categories.clone() {
                                if c.active {
                                    ui.selectable_value(
                                        &mut app.prod_category_id,
                                        Some(c.id),
                                        &c.name,
                                    );
                                }
                            }
                        });
                    ui.end_row();
                    ui.label("Precio compra:");
                    ui.text_edit_singleline(&mut app.prod_purchase_price);
                    ui.end_row();
                    ui.label("Precio venta:");
                    ui.text_edit_singleline(&mut app.prod_sale_price);
                    ui.end_row();
                    ui.label("Stock mínimo:");
                    ui.text_edit_singleline(&mut app.prod_min_stock);
                    ui.end_row();
                    ui.label("Unidad:");
                    ui.text_edit_singleline(&mut app.prod_unit);
                    ui.end_row();
                });
            ui.add_space(12.0);
            ui.horizontal(|ui| {
                if ui.add(primary_button("Guardar producto")).clicked() {
                    app.save_product();
                }
                if ui.add(secondary_button("Limpiar")).clicked() {
                    app.clear_product_form();
                }
            });
        });
    });
}

pub fn show_categories(app: &mut PosApp, ui: &mut egui::Ui) {
    ui.horizontal(|ui| {
        if ui
            .checkbox(
                &mut app.show_inactive_classifications,
                "Mostrar inactivas",
            )
            .changed()
        {
            app.refresh_categories();
        }
    });
    ui.add_space(8.0);
    ui.columns(2, |cols| {
        card_frame().show(&mut cols[0], |ui| {
            ui.label(RichText::new("Categorías").size(15.0).strong());
            ui.add_space(6.0);
            ui.horizontal(|ui| {
                ui.add(
                    egui::TextEdit::singleline(&mut app.category_name)
                        .hint_text("Nombre de categoría")
                        .desired_width(220.0),
                );
                if ui.add(primary_button("Guardar")).clicked() {
                    app.save_category();
                }
            });
            ui.add_space(8.0);
            let mut select_cat = None;
            let mut toggle_cat = None;
            egui::ScrollArea::vertical()
                .id_salt("categories-scroll")
                .max_height(380.0)
                .auto_shrink([false, false])
                .show(ui, |ui| {
                    for cat in &app.categories {
                        let sel = app.selected_category_id == Some(cat.id);
                        ui.horizontal(|ui| {
                            if ui.selectable_label(sel, &cat.name).clicked() {
                                select_cat = Some(cat.id);
                            }
                            if !cat.active {
                                pill_badge(ui, "Inactiva", DANGER_BG, DANGER);
                            }
                            ui.with_layout(
                                egui::Layout::right_to_left(egui::Align::Center),
                                |ui| {
                                    let lbl = if cat.active { "Desactivar" } else { "Activar" };
                                    if ui.small_button(lbl).clicked() {
                                        toggle_cat = Some((cat.id, !cat.active));
                                    }
                                },
                            );
                        });
                    }
                });
            if let Some(id) = select_cat {
                app.selected_category_id = Some(id);
                app.refresh_categories();
            }
            if let Some((id, active)) = toggle_cat {
                if let (Some(user), Ok(service)) = (app.session.as_ref(), &app.store) {
                    match service.set_classification_active(user.id, "category", id, active) {
                        Ok(()) => {
                            app.set_info("Estado de categoría actualizado");
                            app.refresh_categories();
                        }
                        Err(e) => app.set_error(e),
                    }
                }
            }
        });

        card_frame().show(&mut cols[1], |ui| {
            ui.label(RichText::new("Subcategorías").size(15.0).strong());
            ui.add_space(6.0);
            ui.horizontal(|ui| {
                ui.add(
                    egui::TextEdit::singleline(&mut app.subcategory_name)
                        .hint_text("Nombre de subcategoría")
                        .desired_width(220.0),
                );
                if ui.add(primary_button("Guardar")).clicked() {
                    app.save_subcategory();
                }
            });
            ui.add_space(8.0);
            egui::ScrollArea::vertical()
                .id_salt("subcategories-scroll")
                .max_height(380.0)
                .auto_shrink([false, false])
                .show(ui, |ui| {
                    for sub in &app.subcategories {
                        ui.horizontal(|ui| {
                            ui.label(&sub.name);
                            if !sub.active {
                                pill_badge(ui, "Inactiva", DANGER_BG, DANGER);
                            }
                        });
                    }
                });
        });
    });
}

pub fn show_inventory(app: &mut PosApp, ui: &mut egui::Ui) {
    ui.columns(2, |cols| {
        card_frame().show(&mut cols[0], |ui| {
            ui.label(
                RichText::new("Registrar movimiento de inventario")
                    .size(15.0)
                    .strong(),
            );
            ui.add_space(8.0);
            let prod_label = app
                .admin_products
                .iter()
                .find(|p| Some(p.id) == app.inventory_product_id)
                .map(|p| format!("{} · {}", p.code, p.name))
                .unwrap_or_else(|| "Seleccionar producto...".into());
            egui::ComboBox::from_label("Producto")
                .selected_text(prod_label)
                .show_ui(ui, |ui| {
                    for p in app.admin_products.clone() {
                        if p.active {
                            ui.selectable_value(
                                &mut app.inventory_product_id,
                                Some(p.id),
                                format!("{} · {} (Stock {})", p.code, p.name, p.stock),
                            );
                        }
                    }
                });
            egui::ComboBox::from_label("Tipo")
                .selected_text(match app.inventory_type.as_str() {
                    "EXIT" => "Salida",
                    "ADJUSTMENT_INCREASE" => "Ajuste (+)",
                    "ADJUSTMENT_DECREASE" => "Ajuste (−)",
                    _ => "Entrada",
                })
                .show_ui(ui, |ui| {
                    ui.selectable_value(&mut app.inventory_type, "ENTRY".into(), "Entrada");
                    ui.selectable_value(&mut app.inventory_type, "EXIT".into(), "Salida");
                    ui.selectable_value(
                        &mut app.inventory_type,
                        "ADJUSTMENT_INCREASE".into(),
                        "Ajuste (+)",
                    );
                    ui.selectable_value(
                        &mut app.inventory_type,
                        "ADJUSTMENT_DECREASE".into(),
                        "Ajuste (−)",
                    );
                });
            ui.horizontal(|ui| {
                ui.label("Cantidad:");
                ui.add(egui::TextEdit::singleline(&mut app.inventory_qty).desired_width(100.0));
            });
            ui.horizontal(|ui| {
                ui.label("Motivo:");
                ui.text_edit_singleline(&mut app.inventory_reason);
            });
            ui.horizontal(|ui| {
                ui.label("Referencia:");
                ui.text_edit_singleline(&mut app.inventory_ref);
            });
            ui.add_space(10.0);
            if ui.add(primary_button("Registrar movimiento")).clicked() {
                app.save_inventory_movement();
            }
        });

        card_frame().show(&mut cols[1], |ui| {
            ui.label(
                RichText::new("Movimientos recientes")
                    .size(15.0)
                    .strong(),
            );
            ui.add_space(8.0);
            egui::ScrollArea::vertical()
                .id_salt("inventory-movements-scroll")
                .max_height(420.0)
                .auto_shrink([false, false])
                .show(ui, |ui| {
                    egui::Grid::new("inv-mov-table")
                        .striped(true)
                        .spacing(Vec2::new(10.0, 6.0))
                        .show(ui, |ui| {
                            for hdr in ["Fecha", "Producto", "Tipo", "Cant.", "Stock"] {
                                ui.label(RichText::new(hdr).size(11.5).color(TEXT_MUTED).strong());
                            }
                            ui.end_row();
                            for m in &app.inventory_movements {
                                ui.label(RichText::new(&m.occurred_at).size(11.0));
                                ui.label(RichText::new(&m.product_name).size(11.5));
                                ui.label(RichText::new(&m.movement_type).size(11.0));
                                ui.label(format_short_qty(&m.quantity));
                                ui.label(format!(
                                    "{} → {}",
                                    format_short_qty(&m.previous_stock),
                                    format_short_qty(&m.new_stock)
                                ));
                                ui.end_row();
                            }
                        });
                });
        });
    });
}

pub fn show_users(app: &mut PosApp, ui: &mut egui::Ui) {
    ui.columns(2, |cols| {
        card_frame().show(&mut cols[0], |ui| {
            ui.horizontal(|ui| {
                ui.label(RichText::new("Cuentas de usuario").size(15.0).strong());
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.add(primary_button("+ Nuevo usuario")).clicked() {
                        app.clear_user_form();
                    }
                });
            });
            ui.add_space(6.0);
            ui.horizontal(|ui| {
                if ui
                    .add(
                        egui::TextEdit::singleline(&mut app.users_query)
                            .hint_text("Buscar usuario...")
                            .desired_width(200.0),
                    )
                    .changed()
                {
                    app.refresh_users();
                }
                if ui
                    .checkbox(&mut app.show_inactive_users, "Inactivos")
                    .changed()
                {
                    app.refresh_users();
                }
            });
            ui.add_space(8.0);
            let mut edit_user = None;
            let mut toggle_user = None;
            egui::ScrollArea::vertical()
                .id_salt("admin-users-scroll")
                .max_height(400.0)
                .auto_shrink([false, false])
                .show(ui, |ui| {
                    for u in &app.managed_users {
                        let (rbg, rfg) = role_badge_colors(&u.role);
                        egui::Frame::none()
                            .fill(SURFACE_ALT)
                            .stroke(Stroke::new(1.0_f32, BORDER))
                            .rounding(Rounding::same(8.0))
                            .inner_margin(Margin::symmetric(10.0, 6.0))
                            .show(ui, |ui| {
                                ui.horizontal(|ui| {
                                    ui.vertical(|ui| {
                                        ui.label(
                                            RichText::new(format!(
                                                "{} {} (@{})",
                                                u.first_name, u.last_name, u.username
                                            ))
                                            .size(12.5)
                                            .strong(),
                                        );
                                        ui.horizontal(|ui| {
                                            pill_badge(ui, role_label(&u.role), rbg, rfg);
                                            if !u.active {
                                                pill_badge(ui, "Inactivo", DANGER_BG, DANGER);
                                            }
                                        });
                                    });
                                    ui.with_layout(
                                        egui::Layout::right_to_left(egui::Align::Center),
                                        |ui| {
                                            let lbl = if u.active { "Desactivar" } else { "Activar" };
                                            if ui.small_button(lbl).clicked() {
                                                toggle_user = Some((u.id, !u.active));
                                            }
                                            if ui.small_button("Editar").clicked() {
                                                edit_user = Some(u.clone());
                                            }
                                        },
                                    );
                                });
                            });
                        ui.add_space(4.0);
                    }
                });
            if let Some(u) = edit_user {
                app.editing_user_id = Some(u.id);
                app.user_first_name = u.first_name;
                app.user_last_name = u.last_name;
                app.user_username = u.username;
                app.user_role = u.role;
                app.user_password.clear();
                app.user_password_confirm.clear();
                app.refresh_users();
            }
            if let Some((id, active)) = toggle_user {
                if let (Some(actor), Ok(service)) = (app.session.as_ref(), &app.store) {
                    match service.set_managed_user_active(actor.id, id, active) {
                        Ok(()) => {
                            app.set_info("Estado de usuario actualizado");
                            app.refresh_users();
                        }
                        Err(e) => app.set_error(e),
                    }
                }
            }
        });

        card_frame().show(&mut cols[1], |ui| {
            ui.label(
                RichText::new(if app.editing_user_id.is_some() {
                    "Editar usuario"
                } else {
                    "Nuevo usuario"
                })
                .size(15.0)
                .strong(),
            );
            ui.add_space(8.0);
            egui::Grid::new("user-form")
                .spacing(Vec2::new(10.0, 8.0))
                .show(ui, |ui| {
                    ui.label("Nombre:");
                    ui.text_edit_singleline(&mut app.user_first_name);
                    ui.end_row();
                    ui.label("Apellidos:");
                    ui.text_edit_singleline(&mut app.user_last_name);
                    ui.end_row();
                    ui.label("Usuario:");
                    ui.text_edit_singleline(&mut app.user_username);
                    ui.end_row();
                    ui.label("Rol:");
                    egui::ComboBox::from_id_salt("user-role-cb")
                        .selected_text(role_label(&app.user_role))
                        .show_ui(ui, |ui| {
                            ui.selectable_value(&mut app.user_role, "ADMIN".into(), "Administrador");
                            ui.selectable_value(
                                &mut app.user_role,
                                "ENCARGADO".into(),
                                "Encargado",
                            );
                            ui.selectable_value(&mut app.user_role, "CAJERO".into(), "Cajero");
                        });
                    ui.end_row();
                    ui.label("Contraseña:");
                    ui.add(egui::TextEdit::singleline(&mut app.user_password).password(true));
                    ui.end_row();
                    ui.label("Confirmar:");
                    ui.add(
                        egui::TextEdit::singleline(&mut app.user_password_confirm).password(true),
                    );
                    ui.end_row();
                });
            ui.add_space(10.0);
            ui.horizontal(|ui| {
                if ui.add(primary_button("Guardar")).clicked() {
                    app.save_managed_user();
                }
                if app.editing_user_id.is_some()
                    && ui.add(danger_button("Restablecer contraseña")).clicked()
                {
                    app.reset_user_password();
                }
                if ui.add(secondary_button("Limpiar")).clicked() {
                    app.clear_user_form();
                }
            });
        });
    });
}

use crate::controller::{Page, PosApp};
use crate::view::theme::{
    brand_logo, card_frame, danger_button, format_money, format_short_qty, pill_badge,
    primary_button, secondary_button, stock_badge_colors, BG_CANVAS, BORDER, BORDER_STRONG,
    DANGER, DANGER_BG, GREEN_OK, MINT_BG, PRIMARY, PRIMARY_DARK, SURFACE, SURFACE_ALT, TEXT_BODY,
    TEXT_DARK, TEXT_MUTED,
};
use eframe::egui::{self, Align, Color32, Layout, Margin, RichText, Rounding, Stroke, Vec2};

pub fn show_pos(app: &mut PosApp, ctx: &egui::Context) {
    // Keyboard shortcuts when no modal is open
    let modal_open = app.show_checkout_modal
        || app.show_managerial_modal
        || app.show_corte_x_modal
        || app.show_corte_z_modal
        || app.cash_movement_modal.is_some()
        || app.auth_modal.is_some()
        || app.show_return_modal;

    if !modal_open {
        let mut press_f12 = false;
        let mut press_up = false;
        let mut press_down = false;
        let mut press_right = false;
        let mut press_left = false;
        let mut press_del = false;
        ctx.input(|i| {
            press_f12 = i.key_pressed(egui::Key::F12);
            press_up = i.key_pressed(egui::Key::ArrowUp);
            press_down = i.key_pressed(egui::Key::ArrowDown);
            press_right = i.key_pressed(egui::Key::ArrowRight);
            press_left = i.key_pressed(egui::Key::ArrowLeft);
            press_del = i.key_pressed(egui::Key::Delete);
        });
        if press_f12 {
            app.open_checkout_modal();
        }
        let cart_len = app.cart.lines().len();
        if cart_len > 0 {
            if press_up {
                let next = match app.selected_cart_index {
                    Some(i) if i > 0 => i - 1,
                    _ => 0,
                };
                app.selected_cart_index = Some(next);
            }
            if press_down {
                let next = match app.selected_cart_index {
                    Some(i) if i + 1 < cart_len => i + 1,
                    _ => cart_len - 1,
                };
                app.selected_cart_index = Some(next);
            }
            if !ctx.wants_keyboard_input() {
                if let Some(idx) = app.selected_cart_index {
                    if press_right {
                        app.increase_cart_line(idx);
                    } else if press_left {
                        app.request_decrease_cart_line(idx);
                    } else if press_del {
                        app.request_remove_cart_line(idx);
                    }
                }
            }
        }
    }

    // 1. Top white bar matching Java POS header (disjoint left / center / right zones)
    egui::TopBottomPanel::top("pos-top-bar")
        .show_separator_line(false)
        .frame(
            egui::Frame::none()
                .fill(SURFACE)
                .stroke(Stroke::new(1.0_f32, BORDER))
                .inner_margin(Margin::symmetric(18.0, 10.0)),
        )
        .show(ctx, |ui| {
            let total_w = ui.available_width();
            let left_w = 210.0_f32;
            let right_w = if app.is_admin() { 200.0_f32 } else { 96.0_f32 };
            let center_w = (total_w - left_w - right_w - 16.0).max(200.0);

            ui.horizontal(|ui| {
                ui.allocate_ui_with_layout(
                    Vec2::new(left_w, 38.0),
                    Layout::left_to_right(Align::Center),
                    |ui| {
                        brand_logo(ui, 34.0);
                        ui.add_space(6.0);
                        ui.label(
                            RichText::new("Bienestar")
                                .size(19.0)
                                .color(TEXT_DARK)
                                .strong(),
                        );
                        pill_badge(ui, "POS", SURFACE_ALT, TEXT_MUTED);
                    },
                );

                ui.allocate_ui_with_layout(
                    Vec2::new(center_w, 38.0),
                    Layout::top_down(Align::Center),
                    |ui| {
                        ui.add_space(3.0);
                        let user_name = app
                            .session
                            .as_ref()
                            .map(|u| u.display_name.as_str())
                            .unwrap_or("Cajero");
                        let expected = app
                            .cash_summary
                            .as_ref()
                            .map(|s| format_money(s.expected_cash_cents))
                            .unwrap_or_else(|| "$0.00".into());
                        let opened_hhmm = app
                            .cash_summary
                            .as_ref()
                            .and_then(|s| s.opened_at.get(11..16))
                            .unwrap_or("--:--");

                        egui::Frame::none()
                            .fill(SURFACE_ALT)
                            .stroke(Stroke::new(1.0_f32, BORDER))
                            .rounding(Rounding::same(18.0))
                            .inner_margin(Margin::symmetric(14.0, 5.0))
                            .show(ui, |ui| {
                                ui.horizontal(|ui| {
                                    let (dot_rect, _) = ui.allocate_exact_size(
                                        Vec2::splat(10.0),
                                        egui::Sense::hover(),
                                    );
                                    ui.painter().circle_filled(dot_rect.center(), 4.5, GREEN_OK);
                                    ui.label(
                                        RichText::new(format!("{user_name} · CAJA-1"))
                                            .size(12.5)
                                            .color(TEXT_DARK)
                                            .strong(),
                                    );
                                    ui.label(
                                        RichText::new(format!(
                                            "· Apertura {opened_hhmm} · Esperado {expected}"
                                        ))
                                        .size(11.5)
                                        .color(TEXT_MUTED),
                                    );
                                });
                            });
                    },
                );

                ui.allocate_ui_with_layout(
                    Vec2::new(right_w, 38.0),
                    Layout::right_to_left(Align::Center),
                    |ui| {
                        if ui
                            .add(secondary_button("Salir").min_size(Vec2::new(72.0, 32.0)))
                            .clicked()
                        {
                            app.logout();
                        }
                        if app.is_admin()
                            && ui
                                .add(
                                    secondary_button("Panel Admin")
                                        .min_size(Vec2::new(108.0, 32.0)),
                                )
                                .clicked()
                        {
                            app.navigate_to(Page::Dashboard);
                        }
                    },
                );
            });
        });

    // 2. Left column: native SidePanel (no dark separator line!)
    let screen_w = ctx.screen_rect().width();
    let left_w = (screen_w * 0.34).clamp(360.0, 440.0);

    egui::SidePanel::left("pos-left-panel")
        .exact_width(left_w)
        .resizable(false)
        .show_separator_line(false)
        .frame(
            egui::Frame::none()
                .fill(BG_CANVAS)
                .inner_margin(Margin {
                    left: 14.0,
                    right: 7.0,
                    top: 14.0,
                    bottom: 14.0,
                }),
        )
        .show(ctx, |ui| {
            let inner_w = ui.available_width();
            let avail_h = ui.available_height();

            // Barcode scanner input
            egui::Frame::none()
                .fill(SURFACE)
                .stroke(Stroke::new(1.8_f32, PRIMARY))
                .rounding(Rounding::same(12.0))
                .inner_margin(Margin::symmetric(12.0, 7.0))
                .show(ui, |ui| {
                    ui.set_min_width(inner_w - 24.0);
                    ui.set_max_width(inner_w - 24.0);
                    ui.horizontal(|ui| {
                        ui.label(RichText::new("|||").size(14.0).color(PRIMARY).strong());
                        let scan_resp = ui.add(
                            egui::TextEdit::singleline(&mut app.barcode_input)
                                .frame(false)
                                .hint_text("Escanear o ingresar código (Enter)")
                                .desired_width((inner_w - 130.0).max(140.0)),
                        );
                        if scan_resp.lost_focus()
                            && ui.input(|i| i.key_pressed(egui::Key::Enter))
                        {
                            app.scan_barcode_or_code();
                            scan_resp.request_focus();
                        }
                        if ui.add(primary_button("Agregar")).clicked() {
                            app.scan_barcode_or_code();
                        }
                    });
                });

            ui.add_space(10.0);

            // Cart card (takes exact space between scan bar and bottom checkout card)
            let cart_card_h = (avail_h - 196.0).max(180.0);
            card_frame().show(ui, |ui| {
                ui.set_min_width(inner_w - 32.0);
                ui.set_max_width(inner_w - 32.0);
                ui.set_min_height(cart_card_h - 32.0);
                ui.set_max_height(cart_card_h - 32.0);

                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("Artículos en venta")
                            .size(15.0)
                            .color(TEXT_DARK)
                            .strong(),
                    );
                    ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                        pill_badge(
                            ui,
                            &format!("{} artículos", app.cart.lines().len()),
                            MINT_BG,
                            PRIMARY_DARK,
                        );
                    });
                });
                ui.add_space(8.0);

                let scroll_h = (cart_card_h - 92.0).max(110.0);
                if app.cart.is_empty() {
                    ui.allocate_ui_with_layout(
                        Vec2::new(inner_w - 32.0, scroll_h),
                        Layout::top_down(Align::Center),
                        |ui| {
                            ui.add_space((scroll_h * 0.30).max(20.0));
                            ui.label(
                                RichText::new("La venta está vacía")
                                    .size(15.0)
                                    .color(TEXT_BODY)
                                    .strong(),
                            );
                            ui.add_space(4.0);
                            ui.label(
                                RichText::new(
                                    "Escanea un código o haz clic en un producto del catálogo.",
                                )
                                .size(12.0)
                                .color(TEXT_MUTED),
                            );
                        },
                    );
                } else {
                    let lines = app.cart.lines().to_vec();
                    let mut inc_idx = None;
                    let mut dec_idx = None;
                    let mut rem_idx = None;
                    egui::ScrollArea::vertical()
                        .id_salt("pos-cart-scroll")
                        .max_height(scroll_h)
                        .auto_shrink([false, false])
                        .show(ui, |ui| {
                            for (idx, line) in lines.iter().enumerate() {
                                let selected = app.selected_cart_index == Some(idx);
                                let (fill, stroke) = if selected {
                                    (MINT_BG, Stroke::new(1.5_f32, PRIMARY))
                                } else {
                                    (SURFACE_ALT, Stroke::new(1.0_f32, BORDER))
                                };
                                let row = egui::Frame::none()
                                    .fill(fill)
                                    .stroke(stroke)
                                    .rounding(Rounding::same(10.0))
                                    .inner_margin(Margin::symmetric(10.0, 7.0))
                                    .show(ui, |ui| {
                                        ui.set_min_width(inner_w - 58.0);
                                        ui.horizontal(|ui| {
                                            // Green circle qty badge
                                            let qty_str = format_short_qty(&format!(
                                                "{:.4}",
                                                line.quantity.units() as f64 / 10_000.0
                                            ));
                                            let (badge_rect, _) = ui.allocate_exact_size(
                                                Vec2::splat(26.0),
                                                egui::Sense::hover(),
                                            );
                                            ui.painter().circle_filled(
                                                badge_rect.center(),
                                                13.0,
                                                PRIMARY,
                                            );
                                            ui.painter().text(
                                                badge_rect.center(),
                                                egui::Align2::CENTER_CENTER,
                                                &qty_str,
                                                egui::FontId::proportional(11.5),
                                                Color32::WHITE,
                                            );

                                            ui.allocate_ui(
                                                Vec2::new((inner_w - 220.0).max(110.0), 34.0),
                                                |ui| {
                                                    ui.vertical(|ui| {
                                                        ui.add(
                                                            egui::Label::new(
                                                                RichText::new(&line.product.name)
                                                                    .size(12.5)
                                                                    .color(TEXT_DARK)
                                                                    .strong(),
                                                            )
                                                            .truncate(),
                                                        );
                                                        ui.label(
                                                            RichText::new(format!(
                                                                "{} c/u",
                                                                format_money(
                                                                    line.product
                                                                        .sale_price
                                                                        .cents()
                                                                        as i64
                                                                )
                                                            ))
                                                            .size(10.5)
                                                            .color(TEXT_MUTED),
                                                        );
                                                    });
                                                },
                                            );

                                            ui.with_layout(
                                                Layout::right_to_left(Align::Center),
                                                |ui| {
                                                    if ui.small_button("×").clicked() {
                                                        rem_idx = Some(idx);
                                                    }
                                                    if ui.small_button("+").clicked() {
                                                        inc_idx = Some(idx);
                                                    }
                                                    if ui.small_button("−").clicked() {
                                                        dec_idx = Some(idx);
                                                    }
                                                    ui.label(
                                                        RichText::new(format_money(
                                                            line.total().cents() as i64,
                                                        ))
                                                        .size(13.0)
                                                        .color(PRIMARY_DARK)
                                                        .strong(),
                                                    );
                                                },
                                            );
                                        });
                                    });
                                let click = ui.interact(
                                    row.response.rect,
                                    ui.id().with(("cart_row", idx)),
                                    egui::Sense::click(),
                                );
                                if click.clicked() {
                                    app.selected_cart_index = Some(idx);
                                }
                                ui.add_space(5.0);
                            }
                        });
                    if let Some(idx) = inc_idx {
                        app.increase_cart_line(idx);
                    }
                    if let Some(idx) = dec_idx {
                        app.request_decrease_cart_line(idx);
                    }
                    if let Some(idx) = rem_idx {
                        app.request_remove_cart_line(idx);
                    }
                }

                ui.add_space(4.0);
                ui.label(
                    RichText::new("Flechas: seleccionar / +/- cantidad · Supr: quitar · F12: cobrar")
                        .size(10.5)
                        .color(TEXT_MUTED),
                );
            });

            ui.add_space(10.0);

            // Checkout card
            card_frame().show(ui, |ui| {
                ui.set_min_width(inner_w - 32.0);
                ui.set_max_width(inner_w - 32.0);
                ui.horizontal(|ui| {
                    ui.vertical(|ui| {
                        ui.label(
                            RichText::new("TOTAL A PAGAR")
                                .size(11.0)
                                .color(TEXT_MUTED)
                                .strong(),
                        );
                        ui.label(
                            RichText::new(format_money(app.cart.total().cents() as i64))
                                .size(25.0)
                                .color(TEXT_DARK)
                                .strong(),
                        );
                    });
                    ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                        if ui
                            .add_enabled(
                                !app.cart.is_empty(),
                                primary_button("Cobrar · F12").min_size(Vec2::new(136.0, 44.0)),
                            )
                            .clicked()
                        {
                            app.open_checkout_modal();
                        }
                    });
                });

                ui.add_space(10.0);
                ui.horizontal(|ui| {
                    if ui
                        .add(
                            secondary_button("Opciones Gerenciales")
                                .min_size(Vec2::new(172.0, 34.0)),
                        )
                        .clicked()
                    {
                        app.request_managerial_menu();
                    }
                    ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                        if ui
                            .add_enabled(
                                !app.cart.is_empty(),
                                danger_button("Cancelar venta").min_size(Vec2::new(116.0, 34.0)),
                            )
                            .clicked()
                        {
                            app.request_cancel_sale();
                        }
                    });
                });
            });
        });

    // 3. Right column: CentralPanel with integrated Product Catalog (vertical layout!)
    egui::CentralPanel::default()
        .frame(
            egui::Frame::none()
                .fill(BG_CANVAS)
                .inner_margin(Margin {
                    left: 7.0,
                    right: 14.0,
                    top: 14.0,
                    bottom: 14.0,
                }),
        )
        .show(ctx, |ui| {
            // Feedback banner if any
            if !app.message.is_empty() {
                let (bg, fg) = if app.message_is_error {
                    (DANGER_BG, DANGER)
                } else {
                    (MINT_BG, PRIMARY_DARK)
                };
                egui::Frame::none()
                    .fill(bg)
                    .rounding(Rounding::same(8.0))
                    .inner_margin(Margin::symmetric(12.0, 6.0))
                    .show(ui, |ui| {
                        ui.set_min_width(ui.available_width() - 24.0);
                        ui.horizontal(|ui| {
                            ui.label(RichText::new(&app.message).color(fg).size(12.5).strong());
                            ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                                if ui.small_button("×").clicked() {
                                    app.message.clear();
                                }
                            });
                        });
                    });
                ui.add_space(8.0);
            }

            let panel_w = ui.available_width();
            let panel_h = ui.available_height();

            card_frame().show(ui, |ui| {
                let inner_w = (panel_w - 32.0).max(260.0);
                ui.set_min_width(inner_w);
                ui.set_min_height((panel_h - 32.0).max(260.0));

                let filtered: Vec<_> = app
                    .catalog
                    .iter()
                    .filter(|p| {
                        app.pos_category_filter
                            .is_none_or(|cid| p.category_id == cid)
                    })
                    .cloned()
                    .collect();

                // Row 1: Search bar + product count pill
                ui.horizontal(|ui| {
                    egui::Frame::none()
                        .fill(SURFACE)
                        .stroke(Stroke::new(1.4_f32, PRIMARY))
                        .rounding(Rounding::same(10.0))
                        .inner_margin(Margin::symmetric(10.0, 6.0))
                        .show(ui, |ui| {
                            ui.horizontal(|ui| {
                                let search_w = (inner_w - 155.0).max(160.0);
                                let resp = ui.add(
                                    egui::TextEdit::singleline(&mut app.pos_search)
                                        .frame(false)
                                        .hint_text("Buscar producto por nombre o código...")
                                        .desired_width(search_w),
                                );
                                if resp.changed() {
                                    app.refresh_catalog();
                                }
                                if !app.pos_search.is_empty() && ui.small_button("×").clicked() {
                                    app.pos_search.clear();
                                    app.refresh_catalog();
                                }
                            });
                        });
                    ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                        pill_badge(
                            ui,
                            &format!("{} productos", filtered.len()),
                            MINT_BG,
                            PRIMARY_DARK,
                        );
                    });
                });

                ui.add_space(10.0);

                // Row 2: Horizontal category filter pills
                egui::ScrollArea::horizontal()
                    .id_salt("pos-cat-pills")
                    .max_height(36.0)
                    .show(ui, |ui| {
                        ui.horizontal(|ui| {
                            let all_active = app.pos_category_filter.is_none();
                            if category_pill(ui, "Todos", all_active).clicked() {
                                app.pos_category_filter = None;
                            }
                            for cat in &app.categories {
                                if !cat.active {
                                    continue;
                                }
                                let active = app.pos_category_filter == Some(cat.id);
                                if category_pill(ui, &cat.name, active).clicked() {
                                    app.pos_category_filter = Some(cat.id);
                                }
                            }
                        });
                    });

                ui.add_space(10.0);

                // Row 3: Responsive fixed-size Product Card Grid with real product images
                let gap = 10.0_f32;
                let cols = ((inner_w + gap) / 185.0).floor().clamp(2.0, 5.0) as usize;
                let tile_w = ((inner_w - 14.0 - gap * (cols as f32 - 1.0)) / cols as f32)
                    .floor()
                    .max(145.0);
                let tile_h = 192.0_f32;
                let mut to_add = None;
                let mut img_budget: usize = 6;

                let grid_h = ui.available_height().max(220.0);
                egui::ScrollArea::vertical()
                    .id_salt("pos-product-grid-scroll")
                    .max_height(grid_h)
                    .auto_shrink([false, false])
                    .show(ui, |ui| {
                        if filtered.is_empty() {
                            ui.add_space(40.0);
                            ui.vertical_centered(|ui| {
                                ui.label(
                                    RichText::new("No se encontraron productos")
                                        .size(15.0)
                                        .color(TEXT_BODY)
                                        .strong(),
                                );
                                ui.label(
                                    RichText::new(
                                        "Prueba limpiando el buscador o seleccionando 'Todos'.",
                                    )
                                    .size(12.0)
                                    .color(TEXT_MUTED),
                                );
                            });
                        } else {
                            for chunk in filtered.chunks(cols) {
                                ui.horizontal(|ui| {
                                    ui.spacing_mut().item_spacing.x = gap;
                                    for product in chunk {
                                        let (stock_bg, stock_fg) = stock_badge_colors(
                                            &product.stock,
                                            &product.minimum_stock,
                                        );
                                        let tex_id = product
                                            .image_path
                                            .as_deref()
                                            .and_then(|p| {
                                                app.image_cache.get_or_load(ctx, p, &mut img_budget)
                                            })
                                            .map(|h| (h.id(), h.size_vec2()));

                                        ui.allocate_ui_with_layout(
                                            Vec2::new(tile_w, tile_h),
                                            Layout::top_down(Align::Min),
                                            |ui| {
                                                let tile = egui::Frame::none()
                                                    .fill(SURFACE)
                                                    .stroke(Stroke::new(1.0_f32, BORDER))
                                                    .rounding(Rounding::same(12.0))
                                                    .inner_margin(Margin::same(10.0))
                                                    .show(ui, |ui| {
                                                        let content_w = tile_w - 22.0;
                                                        ui.set_min_width(content_w);
                                                        ui.set_max_width(content_w);
                                                        ui.set_min_height(tile_h - 22.0);
                                                        ui.set_max_height(tile_h - 22.0);

                                                        // Image box with stock pill overlaid at top-right
                                                        let img_box_h = 94.0_f32;
                                                        let (img_rect, _) = ui.allocate_exact_size(
                                                            Vec2::new(content_w, img_box_h),
                                                            egui::Sense::hover(),
                                                        );
                                                        ui.painter().rect_filled(
                                                            img_rect,
                                                            Rounding::same(8.0),
                                                            SURFACE_ALT,
                                                        );
                                                        if let Some((tid, nat_size)) = tex_id {
                                                            let pad = 6.0_f32;
                                                            let max_w = (img_rect.width() - pad * 2.0).max(10.0);
                                                            let max_h = (img_rect.height() - pad * 2.0).max(10.0);
                                                            let scale = (max_w / nat_size.x.max(1.0))
                                                                .min(max_h / nat_size.y.max(1.0));
                                                            let draw_size = nat_size * scale;
                                                            let draw_rect = egui::Rect::from_center_size(
                                                                img_rect.center(),
                                                                draw_size,
                                                            );
                                                            ui.painter().image(
                                                                tid,
                                                                draw_rect,
                                                                egui::Rect::from_min_max(
                                                                    egui::pos2(0.0, 0.0),
                                                                    egui::pos2(1.0, 1.0),
                                                                ),
                                                                Color32::WHITE,
                                                            );
                                                        } else {
                                                            ui.painter().text(
                                                                img_rect.center(),
                                                                egui::Align2::CENTER_CENTER,
                                                                "IMG",
                                                                egui::FontId::proportional(11.0),
                                                                TEXT_MUTED,
                                                            );
                                                        }

                                                        // Stock badge in top-right corner of image box
                                                        let stock_text = format!(
                                                            "{} {}",
                                                            format_short_qty(&product.stock),
                                                            product.unit
                                                        );
                                                        let galley = ui.painter().layout_no_wrap(
                                                            stock_text,
                                                            egui::FontId::proportional(10.5),
                                                            stock_fg,
                                                        );
                                                        let badge_w = galley.size().x + 12.0;
                                                        let badge_h = galley.size().y + 5.0;
                                                        let badge_rect = egui::Rect::from_min_size(
                                                            egui::pos2(
                                                                img_rect.right() - badge_w - 4.0,
                                                                img_rect.top() + 4.0,
                                                            ),
                                                            Vec2::new(badge_w, badge_h),
                                                        );
                                                        ui.painter().rect_filled(
                                                            badge_rect,
                                                            Rounding::same(10.0),
                                                            stock_bg,
                                                        );
                                                        ui.painter().galley(
                                                            egui::pos2(
                                                                badge_rect.left() + 6.0,
                                                                badge_rect.top() + 2.5,
                                                            ),
                                                            galley,
                                                            stock_fg,
                                                        );

                                                        ui.add_space(6.0);
                                                        ui.add(
                                                            egui::Label::new(
                                                                RichText::new(&product.name)
                                                                    .size(12.5)
                                                                    .color(TEXT_DARK)
                                                                    .strong(),
                                                            )
                                                            .truncate(),
                                                        );
                                                        ui.add(
                                                            egui::Label::new(
                                                                RichText::new(&product.code)
                                                                    .size(10.5)
                                                                    .color(TEXT_MUTED),
                                                            )
                                                            .truncate(),
                                                        );
                                                        ui.add_space(4.0);
                                                        ui.label(
                                                            RichText::new(format_money(
                                                                product.price_cents,
                                                            ))
                                                            .size(15.0)
                                                            .color(PRIMARY)
                                                            .strong(),
                                                        );
                                                    });
                                                let click = ui.interact(
                                                    tile.response.rect,
                                                    ui.id().with(("pos_tile", product.id)),
                                                    egui::Sense::click(),
                                                );
                                                if click.hovered() {
                                                    ui.painter().rect_stroke(
                                                        tile.response.rect,
                                                        Rounding::same(12.0),
                                                        Stroke::new(1.6_f32, PRIMARY),
                                                    );
                                                }
                                                if click.clicked() {
                                                    to_add = Some(product.clone());
                                                }
                                            },
                                        );
                                    }
                                });
                                ui.add_space(gap);
                            }
                        }
                    });
                if let Some(prod) = to_add {
                    app.add_product_to_cart(&prod);
                }
            });
        });
}

fn category_pill(ui: &mut egui::Ui, label: &str, active: bool) -> egui::Response {
    let (fill, fg, stroke) = if active {
        (PRIMARY, Color32::WHITE, Stroke::new(1.0_f32, PRIMARY_DARK))
    } else {
        (SURFACE, TEXT_BODY, Stroke::new(1.0_f32, BORDER_STRONG))
    };
    ui.add(
        egui::Button::new(RichText::new(label).color(fg).size(12.0).strong())
            .fill(fill)
            .stroke(stroke)
            .rounding(Rounding::same(16.0))
            .min_size(Vec2::new(0.0, 28.0)),
    )
}

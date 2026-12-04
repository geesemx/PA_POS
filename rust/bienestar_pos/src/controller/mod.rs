use crate::dao::sqlite_store::{
    cash_denominations, hash_password, CashCountLine, CashMovementItem, CashSessionSummary,
    CashXHistoryItem, CashZHistoryItem, CategoryItem, ClassificationWrite, DailySalesSummaryItem,
    DashboardSummary, InventoryMovementItem, ManagedUser, Product, ProductWrite,
    ReturnHistoryItem, ReturnLineWrite, ReturnableSaleLine, SaleHistoryItem,
    SalesPaymentSummaryItem, SubcategoryItem, TopProductItem, User, UserAuditItem,
};
use crate::service::PosService;
use crate::view::images::ImageCache;
use crate::view::theme::{apply_theme, format_money};
use crate::view::{dashboard, login, modals, pos, secondary};
use bienestar_pos_engine::{
    Money, PaymentAllocation, PaymentMethod, Product as SaleProduct, Quantity, ShoppingCart,
};
use eframe::egui;
use std::collections::{BTreeMap, BTreeSet};

#[derive(Clone, Copy, PartialEq, Eq)]
pub enum Page {
    Dashboard,
    CashControl,
    Pos,
    Products,
    Categories,
    Inventory,
    Sales,
    Returns,
    Users,
}

#[derive(Clone)]
pub enum AuthPurpose {
    OpenManagerialMenu,
    CancelSale,
    DecreaseItemQty(usize),
    RemoveCartItem(usize),
    OpenReturns,
    CashOut,
}

#[derive(Clone, Copy, PartialEq, Eq)]
pub enum CashMovementKind {
    CashIn,
    CashOut,
    Expense,
}

#[derive(Clone)]
pub struct AuthModalState {
    pub purpose: AuthPurpose,
    pub action_code: String,
    pub title: String,
    pub subtitle: String,
    pub authorizers: Vec<User>,
    pub selected_username: String,
    pub password: String,
    pub reason: String,
    pub error: String,
}

pub struct PosApp {
    pub store: Result<PosService, String>,
    pub theme_applied: bool,
    pub image_cache: ImageCache,

    // Auth & Session
    pub login_users: Vec<User>,
    pub username: String,
    pub password: String,
    pub session: Option<User>,
    pub cash_open: bool,
    pub cash_summary: Option<CashSessionSummary>,
    pub admin_opening_cash: bool,
    pub page: Page,

    // Feedback banner
    pub message: String,
    pub message_is_error: bool,

    // Opening cash screen
    pub opening_fund: String,
    pub opening_notes: String,
    pub show_opening_breakdown: bool,
    pub opening_counts: Vec<String>,

    // POS screen
    pub barcode_input: String,
    pub pos_search: String,
    pub pos_category_filter: Option<i64>,
    pub catalog: Vec<Product>,
    pub cart: ShoppingCart,
    pub selected_cart_index: Option<usize>,
    pub checkout_key: String,
    pub payment_mode: String,
    pub cash_input: String,
    pub card_input: String,
    pub transfer_input: String,
    pub card_reference: String,

    // Modals
    pub show_checkout_modal: bool,
    pub show_managerial_modal: bool,
    pub show_corte_x_modal: bool,
    pub last_corte_x_folio: String,
    pub show_corte_z_modal: bool,
    pub z_counts: Vec<String>,
    pub z_notes: String,
    pub z_logout_after_close: bool,
    pub cash_movement_modal: Option<CashMovementKind>,
    pub mov_amount: String,
    pub mov_concept: String,
    pub mov_ref: String,
    pub auth_modal: Option<AuthModalState>,
    pub show_return_modal: bool,

    // Dashboard
    pub dashboard: DashboardSummary,
    pub top_products: Vec<TopProductItem>,
    pub inventory_alerts: Vec<Product>,

    // Products admin
    pub product_filter: String,
    pub show_inactive_products: bool,
    pub admin_products: Vec<Product>,
    pub editing_product_id: Option<i64>,
    pub prod_code: String,
    pub prod_barcode: String,
    pub prod_name: String,
    pub prod_description: String,
    pub prod_category_id: Option<i64>,
    pub prod_subcategory_id: Option<i64>,
    pub prod_purchase_price: String,
    pub prod_sale_price: String,
    pub prod_min_stock: String,
    pub prod_unit: String,
    pub prod_image_path: String,

    // Categories
    pub show_inactive_classifications: bool,
    pub categories: Vec<CategoryItem>,
    pub subcategories: Vec<SubcategoryItem>,
    pub selected_category_id: Option<i64>,
    pub editing_category_id: Option<i64>,
    pub category_name: String,
    pub category_description: String,
    pub editing_subcategory_id: Option<i64>,
    pub subcategory_name: String,
    pub subcategory_description: String,

    // Inventory
    pub inventory_product_id: Option<i64>,
    pub inventory_type: String,
    pub inventory_qty: String,
    pub inventory_reason: String,
    pub inventory_ref: String,
    pub inventory_movements: Vec<InventoryMovementItem>,

    // Sales & Returns & Cash histories
    pub period_from: String,
    pub period_to: String,
    pub sales_search: String,
    pub sales_payment_filter: String,
    pub sales_quick_period: String,
    pub selected_sale_id: Option<i64>,
    pub selected_sale_lines: Vec<ReturnableSaleLine>,
    pub sales_history: Vec<SaleHistoryItem>,
    pub sales_payment_summary: Vec<SalesPaymentSummaryItem>,
    pub daily_sales_summary: Vec<DailySalesSummaryItem>,
    pub returns_tab: usize,
    pub returns_search: String,
    pub selected_return_sale: Option<i64>,
    pub returnable_lines: Vec<ReturnableSaleLine>,
    pub return_quantities: BTreeMap<i64, String>,
    pub return_restock: BTreeSet<i64>,
    pub return_reason: String,
    pub refund_method: String,
    pub return_history: Vec<ReturnHistoryItem>,
    pub cash_movements: Vec<CashMovementItem>,
    pub z_history: Vec<CashZHistoryItem>,
    pub x_history: Vec<CashXHistoryItem>,

    // Users admin
    pub users_query: String,
    pub show_inactive_users: bool,
    pub managed_users: Vec<ManagedUser>,
    pub editing_user_id: Option<i64>,
    pub user_first_name: String,
    pub user_last_name: String,
    pub user_username: String,
    pub user_role: String,
    pub user_password: String,
    pub user_password_confirm: String,
    pub user_audit: Vec<UserAuditItem>,
}

impl PosApp {
    pub fn new() -> Self {
        let store = PosService::open();
        let login_users = store
            .as_ref()
            .ok()
            .and_then(|s| s.list_active_users().ok())
            .unwrap_or_default();
        let default_user = login_users
            .first()
            .map(|u| u.username.clone())
            .unwrap_or_default();
        Self {
            store,
            theme_applied: false,
            image_cache: ImageCache::new(),
            login_users,
            username: default_user,
            password: String::new(),
            session: None,
            cash_open: false,
            cash_summary: None,
            admin_opening_cash: false,
            page: Page::Pos,
            message: String::new(),
            message_is_error: false,
            opening_fund: "500.00".into(),
            opening_notes: String::new(),
            show_opening_breakdown: false,
            opening_counts: vec!["0".into(); 12],
            barcode_input: String::new(),
            pos_search: String::new(),
            pos_category_filter: None,
            catalog: Vec::new(),
            cart: ShoppingCart::new(),
            selected_cart_index: None,
            checkout_key: uuid::Uuid::new_v4().to_string(),
            payment_mode: "CASH".into(),
            cash_input: String::new(),
            card_input: String::new(),
            transfer_input: String::new(),
            card_reference: String::new(),
            show_checkout_modal: false,
            show_managerial_modal: false,
            show_corte_x_modal: false,
            last_corte_x_folio: String::new(),
            show_corte_z_modal: false,
            z_counts: vec!["0".into(); 12],
            z_notes: String::new(),
            z_logout_after_close: false,
            cash_movement_modal: None,
            mov_amount: String::new(),
            mov_concept: String::new(),
            mov_ref: String::new(),
            auth_modal: None,
            show_return_modal: false,
            dashboard: DashboardSummary::default(),
            top_products: Vec::new(),
            inventory_alerts: Vec::new(),
            product_filter: String::new(),
            show_inactive_products: false,
            admin_products: Vec::new(),
            editing_product_id: None,
            prod_code: String::new(),
            prod_barcode: String::new(),
            prod_name: String::new(),
            prod_description: String::new(),
            prod_category_id: None,
            prod_subcategory_id: None,
            prod_purchase_price: "0.00".into(),
            prod_sale_price: "0.00".into(),
            prod_min_stock: "5".into(),
            prod_unit: "pieza".into(),
            prod_image_path: String::new(),
            show_inactive_classifications: false,
            categories: Vec::new(),
            subcategories: Vec::new(),
            selected_category_id: None,
            editing_category_id: None,
            category_name: String::new(),
            category_description: String::new(),
            editing_subcategory_id: None,
            subcategory_name: String::new(),
            subcategory_description: String::new(),
            inventory_product_id: None,
            inventory_type: "ENTRY".into(),
            inventory_qty: "1".into(),
            inventory_reason: String::new(),
            inventory_ref: String::new(),
            inventory_movements: Vec::new(),
            period_from: String::new(),
            period_to: String::new(),
            sales_search: String::new(),
            sales_payment_filter: "ALL".into(),
            sales_quick_period: "ALL".into(),
            selected_sale_id: None,
            selected_sale_lines: Vec::new(),
            sales_history: Vec::new(),
            sales_payment_summary: Vec::new(),
            daily_sales_summary: Vec::new(),
            returns_tab: 0,
            returns_search: String::new(),
            selected_return_sale: None,
            returnable_lines: Vec::new(),
            return_quantities: BTreeMap::new(),
            return_restock: BTreeSet::new(),
            return_reason: String::new(),
            refund_method: "CASH".into(),
            return_history: Vec::new(),
            cash_movements: Vec::new(),
            z_history: Vec::new(),
            x_history: Vec::new(),
            users_query: String::new(),
            show_inactive_users: false,
            managed_users: Vec::new(),
            editing_user_id: None,
            user_first_name: String::new(),
            user_last_name: String::new(),
            user_username: String::new(),
            user_role: "CAJERO".into(),
            user_password: String::new(),
            user_password_confirm: String::new(),
            user_audit: Vec::new(),
        }
    }

    pub fn set_info(&mut self, msg: impl Into<String>) {
        self.message = msg.into();
        self.message_is_error = false;
    }

    pub fn set_error(&mut self, msg: impl Into<String>) {
        self.message = msg.into();
        self.message_is_error = true;
    }

    pub fn is_admin(&self) -> bool {
        self.session.as_ref().is_some_and(|u| u.role == "ADMIN")
    }

    pub fn is_supervisor(&self) -> bool {
        self.session
            .as_ref()
            .is_some_and(|u| u.role == "ADMIN" || u.role == "ENCARGADO")
    }

    pub fn is_cashier(&self) -> bool {
        self.session.as_ref().is_some_and(|u| u.role == "CAJERO")
    }

    pub fn login(&mut self) {
        let Ok(service) = &self.store else {
            self.set_error("No se pudo abrir la base de datos SQLite");
            return;
        };
        if self.username.trim().is_empty() {
            self.set_error("Selecciona un usuario para iniciar sesión");
            return;
        }
        match service.authenticate(&self.username, &self.password) {
            Ok(Some(user)) => {
                self.cash_open = service.has_open_cash_session(user.id).unwrap_or(false);
                self.cash_summary = service.current_cash_session_summary().ok().flatten();
                let is_admin = user.role == "ADMIN";
                self.session = Some(user);
                self.password.clear();
                self.admin_opening_cash = false;
                self.page = if is_admin { Page::Dashboard } else { Page::Pos };
                self.set_info("Sesión iniciada correctamente");
                self.refresh_all_data();
            }
            Ok(None) => self.set_error("Contraseña incorrecta o usuario inactivo"),
            Err(error) => self.set_error(format!("Error al iniciar sesión: {error}")),
        }
    }

    pub fn logout(&mut self) {
        self.session = None;
        self.cash_open = false;
        self.cash_summary = None;
        self.admin_opening_cash = false;
        self.cart.clear();
        self.selected_cart_index = None;
        self.show_checkout_modal = false;
        self.show_managerial_modal = false;
        self.show_corte_x_modal = false;
        self.show_corte_z_modal = false;
        self.cash_movement_modal = None;
        self.auth_modal = None;
        self.show_return_modal = false;
        self.password.clear();
        self.message.clear();
        if let Ok(service) = &self.store {
            self.login_users = service.list_active_users().unwrap_or_default();
        }
    }

    pub fn refresh_all_data(&mut self) {
        self.refresh_catalog();
        self.refresh_categories();
        self.refresh_cash_state();
        self.refresh_dashboard();
        self.refresh_histories();
        self.refresh_inventory();
        self.refresh_products_admin();
        if self.is_admin() {
            self.refresh_users();
        }
    }

    pub fn refresh_cash_state(&mut self) {
        if let (Some(user), Ok(service)) = (self.session.as_ref(), &self.store) {
            self.cash_open = service.has_open_cash_session(user.id).unwrap_or(false);
            self.cash_summary = service.current_cash_session_summary().ok().flatten();
        }
    }

    pub fn refresh_catalog(&mut self) {
        if let Ok(service) = &self.store {
            match service.search_products(&self.pos_search) {
                Ok(items) => self.catalog = items,
                Err(err) => {
                    self.message = format!("No se pudo cargar el catálogo: {err}");
                    self.message_is_error = true;
                }
            }
        }
    }

    pub fn refresh_dashboard(&mut self) {
        if let Ok(service) = &self.store {
            if let Ok(summary) = service.dashboard_summary() {
                self.dashboard = summary;
            }
            self.top_products = service.dashboard_top_products(5).unwrap_or_default();
            self.inventory_alerts = service.dashboard_inventory_alerts(10).unwrap_or_default();
        }
    }

    pub fn refresh_categories(&mut self) {
        if let Ok(service) = &self.store {
            self.categories = service
                .list_categories(self.show_inactive_classifications)
                .unwrap_or_default();
            if self.selected_category_id.is_none() {
                self.selected_category_id = self.categories.first().map(|c| c.id);
            }
            if let Some(cat_id) = self.selected_category_id {
                self.subcategories = service
                    .list_subcategories(cat_id, self.show_inactive_classifications)
                    .unwrap_or_default();
            } else {
                self.subcategories.clear();
            }
        }
    }

    pub fn refresh_products_admin(&mut self) {
        if let Ok(service) = &self.store {
            self.admin_products = service
                .list_products_admin(&self.product_filter, self.show_inactive_products)
                .unwrap_or_default();
            if self.inventory_product_id.is_none() {
                self.inventory_product_id = self
                    .admin_products
                    .iter()
                    .find(|p| p.active)
                    .map(|p| p.id);
            }
        }
    }

    pub fn refresh_inventory(&mut self) {
        if let Ok(service) = &self.store {
            self.inventory_movements = service.list_inventory_movements(100).unwrap_or_default();
        }
    }

    pub fn refresh_histories(&mut self) {
        let Some(user) = self.session.clone() else {
            return;
        };
        let Ok(service) = &self.store else {
            return;
        };
        let from = (!self.period_from.trim().is_empty()).then_some(self.period_from.trim());
        let to = (!self.period_to.trim().is_empty()).then_some(self.period_to.trim());
        match (
            service.sales_period(user.id, from, to, 150),
            service.sales_by_payment(user.id, from, to),
            service.sales_by_day(user.id, from, to),
        ) {
            (Ok(sales), Ok(by_pay), Ok(by_day)) => {
                self.sales_history = sales;
                self.sales_payment_summary = by_pay;
                self.daily_sales_summary = by_day;
                if self.selected_sale_id.is_none() {
                    if let Some(first) = self.sales_history.first().map(|s| s.id) {
                        self.selected_sale_id = Some(first);
                        self.selected_sale_lines = service
                            .returnable_sale_lines(user.id, first)
                            .unwrap_or_default();
                    }
                }
            }
            (Err(err), _, _) | (_, Err(err), _) | (_, _, Err(err)) => {
                self.message = format!("No se pudo consultar ventas: {err}");
                self.message_is_error = true;
            }
        }
        let scope_user = if user.role == "CAJERO" {
            Some(user.id)
        } else {
            None
        };
        self.return_history = service.list_returns(scope_user, 100).unwrap_or_default();
        if let Some(summary) = &self.cash_summary {
            self.cash_movements = service
                .list_session_movements(summary.id, 150)
                .unwrap_or_default();
        } else {
            self.cash_movements = service
                .list_cash_movements(user.id, 150)
                .unwrap_or_default();
        }
        let is_cashier = user.role == "CAJERO";
        self.z_history = service
            .list_z_reports(user.id, is_cashier, 100)
            .unwrap_or_default();
        self.x_history = service
            .list_x_reports(user.id, is_cashier, 100)
            .unwrap_or_default();
    }

    pub fn refresh_users(&mut self) {
        let Some(user) = self.session.as_ref() else {
            return;
        };
        if user.role != "ADMIN" {
            return;
        }
        if let Ok(service) = &self.store {
            self.managed_users = service
                .list_managed_users(user.id, &self.users_query, self.show_inactive_users)
                .unwrap_or_default();
            if let Some(id) = self.editing_user_id {
                self.user_audit = service.user_audit(user.id, id).unwrap_or_default();
            }
        }
    }

    pub fn open_cash(&mut self) {
        let Some(user) = self.session.as_ref() else {
            return;
        };
        let Ok(service) = &self.store else {
            return;
        };
        let counts = if self.show_opening_breakdown {
            match self.parse_counts(&self.opening_counts) {
                Ok(c) => c,
                Err(e) => {
                    self.set_error(e);
                    return;
                }
            }
        } else {
            Vec::new()
        };
        let fund = if !counts.is_empty() {
            let cents: i128 = counts
                .iter()
                .map(|c| c.value.cents() * c.quantity as i128)
                .sum();
            Money::from_cents(cents)
        } else {
            match Money::parse(&self.opening_fund) {
                Ok(m) => m,
                Err(e) => {
                    self.set_error(format!("Fondo inicial inválido: {e}"));
                    return;
                }
            }
        };
        match service.open_cash_session(user.id, fund, &counts) {
            Ok(()) => {
                self.cash_open = true;
                self.admin_opening_cash = false;
                self.opening_counts = vec!["0".into(); 12];
                self.opening_notes.clear();
                self.page = Page::Pos;
                self.set_info(format!("Turno abierto con fondo inicial {}", format_money(fund.cents() as i64)));
                self.refresh_all_data();
            }
            Err(error) => self.set_error(format!("No se pudo abrir caja: {error}")),
        }
    }

    pub fn parse_counts(&self, inputs: &[String]) -> Result<Vec<CashCountLine>, String> {
        let mut counts = Vec::with_capacity(12);
        for (denom, raw) in cash_denominations().iter().zip(inputs.iter()) {
            let text = raw.trim();
            let qty = if text.is_empty() {
                0
            } else {
                text.parse::<i64>()
                    .map_err(|_| format!("Cantidad inválida para {}", denom.label))?
            };
            if qty < 0 {
                return Err(format!("La cantidad de {} no puede ser negativa", denom.label));
            }
            counts.push(CashCountLine {
                code: denom.code.into(),
                label: denom.label.into(),
                value: denom.value,
                quantity: qty,
            });
        }
        Ok(counts)
    }

    pub fn counts_total_cents(inputs: &[String]) -> i64 {
        cash_denominations()
            .iter()
            .zip(inputs.iter())
            .map(|(d, raw)| {
                let qty = raw.trim().parse::<i64>().unwrap_or(0).max(0);
                (d.value.cents() as i64) * qty
            })
            .sum()
    }

    pub fn add_product_to_cart(&mut self, product: &Product) {
        let Ok(stock) = Quantity::parse(&product.stock) else {
            self.set_error("Existencia inválida en catálogo");
            return;
        };
        let sale_product = SaleProduct {
            id: product.id,
            internal_code: product.code.clone(),
            name: product.name.clone(),
            sale_price: Money::from_cents(product.price_cents as i128),
            stock,
            active: product.active,
        };
        match self.cart.add(sale_product) {
            Ok(()) => {
                if let Some(idx) = self
                    .cart
                    .lines()
                    .iter()
                    .position(|l| l.product.id == product.id)
                {
                    self.selected_cart_index = Some(idx);
                }
                self.message.clear();
            }
            Err(error) => self.set_error(error.to_string()),
        }
    }

    pub fn scan_barcode_or_code(&mut self) {
        let query = self.barcode_input.trim().to_owned();
        if query.is_empty() {
            return;
        }
        if let Some(product) = self
            .catalog
            .iter()
            .find(|p| {
                p.code.eq_ignore_ascii_case(&query)
                    || (!p.barcode.is_empty() && p.barcode.eq_ignore_ascii_case(&query))
            })
            .cloned()
        {
            self.add_product_to_cart(&product);
            self.barcode_input.clear();
            return;
        }
        if let Ok(service) = &self.store {
            if let Ok(found) = service.search_products(&query) {
                if let Some(exact) = found.iter().find(|p| {
                    p.code.eq_ignore_ascii_case(&query)
                        || (!p.barcode.is_empty() && p.barcode.eq_ignore_ascii_case(&query))
                }) {
                    self.add_product_to_cart(exact);
                    self.barcode_input.clear();
                    return;
                }
                if found.len() == 1 {
                    self.add_product_to_cart(&found[0]);
                    self.barcode_input.clear();
                    return;
                }
            }
        }
        self.set_error(format!("No se encontró producto con código '{query}'"));
    }

    pub fn increase_cart_line(&mut self, index: usize) {
        if let Some(line) = self.cart.lines().get(index).cloned() {
            let new_qty = Quantity::from_ten_thousandths(line.quantity.units() + 10_000);
            if let Err(err) = self.cart.set_quantity(line.product.id, new_qty) {
                self.set_error(err.to_string());
            }
        }
    }

    pub fn request_decrease_cart_line(&mut self, index: usize) {
        if self.is_supervisor() {
            self.apply_decrease_cart_line(index);
        } else {
            self.open_auth_modal(
                AuthPurpose::DecreaseItemQty(index),
                "DEC_QTY",
                "Autorización para reducir cantidad",
                "Un Administrador o Encargado debe autorizar la reducción de piezas en venta.",
            );
        }
    }

    pub fn apply_decrease_cart_line(&mut self, index: usize) {
        if let Some(line) = self.cart.lines().get(index).cloned() {
            if line.quantity.units() <= 10_000 {
                self.cart.remove(line.product.id);
                if self.cart.is_empty() {
                    self.selected_cart_index = None;
                } else {
                    self.selected_cart_index =
                        Some(index.min(self.cart.lines().len().saturating_sub(1)));
                }
            } else {
                let new_qty = Quantity::from_ten_thousandths(line.quantity.units() - 10_000);
                if let Err(err) = self.cart.set_quantity(line.product.id, new_qty) {
                    self.set_error(err.to_string());
                }
            }
        }
    }

    pub fn request_remove_cart_line(&mut self, index: usize) {
        if self.is_supervisor() {
            self.apply_remove_cart_line(index);
        } else {
            self.open_auth_modal(
                AuthPurpose::RemoveCartItem(index),
                "REMOVE_LINE",
                "Autorización para quitar artículo",
                "Un Administrador o Encargado debe autorizar retirar un artículo del carrito.",
            );
        }
    }

    pub fn apply_remove_cart_line(&mut self, index: usize) {
        if let Some(line) = self.cart.lines().get(index).cloned() {
            self.cart.remove(line.product.id);
            if self.cart.is_empty() {
                self.selected_cart_index = None;
            } else {
                self.selected_cart_index =
                    Some(index.min(self.cart.lines().len().saturating_sub(1)));
            }
        }
    }

    pub fn request_cancel_sale(&mut self) {
        if self.cart.is_empty() {
            return;
        }
        if self.is_supervisor() {
            self.cart.clear();
            self.selected_cart_index = None;
            self.set_info("Venta cancelada");
        } else {
            self.open_auth_modal(
                AuthPurpose::CancelSale,
                "CANCEL_SALE",
                "Autorización para cancelar venta",
                "Un Administrador o Encargado debe autorizar la cancelación de la venta en curso.",
            );
        }
    }

    pub fn request_managerial_menu(&mut self) {
        if self.is_supervisor() {
            self.show_managerial_modal = true;
        } else {
            self.open_auth_modal(
                AuthPurpose::OpenManagerialMenu,
                "MANAGERIAL_MENU",
                "Acceso a Opciones Gerenciales",
                "Ingresa las credenciales de un Administrador o Encargado para continuar.",
            );
        }
    }

    pub fn request_open_returns(&mut self) {
        if self.is_supervisor() {
            self.navigate_to(Page::Returns);
        } else {
            self.open_auth_modal(
                AuthPurpose::OpenReturns,
                "OPEN_RETURNS",
                "Autorización para Devoluciones",
                "Un Administrador o Encargado debe autorizar el acceso al módulo de devoluciones.",
            );
        }
    }

    pub fn open_auth_modal(
        &mut self,
        purpose: AuthPurpose,
        action_code: &str,
        title: &str,
        subtitle: &str,
    ) {
        let requester_id = self.session.as_ref().map(|u| u.id).unwrap_or(0);
        let authorizers = self
            .store
            .as_ref()
            .ok()
            .and_then(|s| s.list_active_authorizers(requester_id).ok())
            .unwrap_or_default();
        let selected_username = authorizers
            .first()
            .map(|u| u.username.clone())
            .unwrap_or_default();
        self.auth_modal = Some(AuthModalState {
            purpose,
            action_code: action_code.to_owned(),
            title: title.to_owned(),
            subtitle: subtitle.to_owned(),
            authorizers,
            selected_username,
            password: String::new(),
            reason: String::new(),
            error: String::new(),
        });
    }

    pub fn submit_auth_modal(&mut self) {
        let Some(modal) = self.auth_modal.clone() else {
            return;
        };
        let Some(requester) = self.session.as_ref() else {
            return;
        };
        let Ok(service) = &self.store else {
            return;
        };
        if modal.selected_username.trim().is_empty() {
            if let Some(m) = self.auth_modal.as_mut() {
                m.error = "Selecciona un supervisor".into();
            }
            return;
        }
        match service.authorize_pos_override(
            requester.id,
            &modal.selected_username,
            &modal.password,
            &modal.action_code,
            &modal.reason,
        ) {
            Ok(authorizer) => {
                self.auth_modal = None;
                self.set_info(format!("Autorizado por {}", authorizer.display_name));
                match modal.purpose {
                    AuthPurpose::OpenManagerialMenu => self.show_managerial_modal = true,
                    AuthPurpose::CancelSale => {
                        self.cart.clear();
                        self.selected_cart_index = None;
                        self.set_info(format!(
                            "Venta cancelada (autorizó {})",
                            authorizer.display_name
                        ));
                    }
                    AuthPurpose::DecreaseItemQty(idx) => self.apply_decrease_cart_line(idx),
                    AuthPurpose::RemoveCartItem(idx) => self.apply_remove_cart_line(idx),
                    AuthPurpose::OpenReturns => self.navigate_to(Page::Returns),
                    AuthPurpose::CashOut => {
                        self.mov_amount.clear();
                        self.mov_concept.clear();
                        self.mov_ref.clear();
                        self.cash_movement_modal = Some(CashMovementKind::CashOut);
                    }
                }
            }
            Err(err) => {
                if let Some(m) = self.auth_modal.as_mut() {
                    m.error = err;
                }
            }
        }
    }

    pub fn open_checkout_modal(&mut self) {
        if self.cart.is_empty() {
            self.set_error("Agrega al menos un producto antes de cobrar");
            return;
        }
        let total_cents = self.cart.total().cents() as i64;
        self.payment_mode = "CASH".into();
        self.cash_input = format!("{}.{:02}", total_cents / 100, total_cents % 100);
        self.card_input = "0.00".into();
        self.transfer_input = "0.00".into();
        self.card_reference.clear();
        self.show_checkout_modal = true;
    }

    pub fn checkout(&mut self) {
        let Some(user) = self.session.as_ref() else {
            return;
        };
        let Ok(service) = &self.store else {
            return;
        };
        let total = self.cart.total();
        let allocations = match self.payment_mode.as_str() {
            "CARD" => vec![PaymentAllocation {
                method: PaymentMethod::Card,
                applied_amount: total,
                received_amount: total,
                reference: self.card_reference.trim().to_owned(),
            }],
            "MIXED" => {
                let Ok(cash) = Money::parse(&self.cash_input) else {
                    self.set_error("Importe de efectivo inválido");
                    return;
                };
                let Ok(card) = Money::parse(&self.card_input) else {
                    self.set_error("Importe de tarjeta inválido");
                    return;
                };
                let Ok(transfer) = Money::parse(&self.transfer_input) else {
                    self.set_error("Importe de transferencia inválido");
                    return;
                };
                let applied_cash =
                    Money::from_cents((total.cents() - card.cents() - transfer.cents()).max(0));
                let mut list = Vec::new();
                if applied_cash.is_positive() || cash.is_positive() {
                    list.push(PaymentAllocation {
                        method: PaymentMethod::Cash,
                        applied_amount: applied_cash,
                        received_amount: cash,
                        reference: String::new(),
                    });
                }
                if card.is_positive() {
                    list.push(PaymentAllocation {
                        method: PaymentMethod::Card,
                        applied_amount: card,
                        received_amount: card,
                        reference: self.card_reference.trim().to_owned(),
                    });
                }
                if transfer.is_positive() {
                    list.push(PaymentAllocation {
                        method: PaymentMethod::Transfer,
                        applied_amount: transfer,
                        received_amount: transfer,
                        reference: String::new(),
                    });
                }
                list
            }
            _ => {
                let Ok(received) = Money::parse(&self.cash_input) else {
                    self.set_error("Importe recibido inválido");
                    return;
                };
                vec![PaymentAllocation {
                    method: PaymentMethod::Cash,
                    applied_amount: total,
                    received_amount: received,
                    reference: String::new(),
                }]
            }
        };
        match service.checkout(&self.cart, user.id, &self.checkout_key, &allocations) {
            Ok(folio) => {
                self.cart.clear();
                self.selected_cart_index = None;
                self.checkout_key = uuid::Uuid::new_v4().to_string();
                self.show_checkout_modal = false;
                self.set_info(format!("Venta completada · Folio {folio}"));
                self.refresh_all_data();
            }
            Err(error) => self.set_error(format!("No se pudo completar la venta: {error}")),
        }
    }

    pub fn generate_corte_x(&mut self) {
        let Some(user) = self.session.as_ref() else {
            return;
        };
        let Ok(service) = &self.store else {
            return;
        };
        match service.create_x_report(user.id) {
            Ok(folio) => {
                self.last_corte_x_folio = folio.clone();
                self.refresh_cash_state();
                self.refresh_histories();
                self.show_corte_x_modal = true;
                self.set_info(format!("Corte X generado: {folio}"));
            }
            Err(error) => self.set_error(format!("No se pudo generar Corte X: {error}")),
        }
    }

    pub fn close_cash_z(&mut self) {
        let Some(user) = self.session.as_ref() else {
            return;
        };
        let Ok(service) = &self.store else {
            return;
        };
        let counts = match self.parse_counts(&self.z_counts) {
            Ok(c) => c,
            Err(e) => {
                self.set_error(e);
                return;
            }
        };
        match service.close_cash_session(user.id, &counts, &self.z_notes) {
            Ok(folio) => {
                let logout_after = self.z_logout_after_close;
                self.show_corte_z_modal = false;
                self.z_counts = vec!["0".into(); 12];
                self.z_notes.clear();
                self.z_logout_after_close = false;
                self.cash_open = false;
                self.cash_summary = None;
                if logout_after {
                    self.logout();
                    self.set_info(format!("Corte Z {folio} cerrado · Cambio de turno listo"));
                } else {
                    self.set_info(format!("Corte Z registrado correctamente · Folio {folio}"));
                    self.refresh_all_data();
                    if self.is_admin() {
                        self.page = Page::Dashboard;
                    }
                }
            }
            Err(error) => self.set_error(format!("No se pudo cerrar caja: {error}")),
        }
    }

    pub fn submit_cash_movement(&mut self) {
        let Some(kind) = self.cash_movement_modal else {
            return;
        };
        let Some(user) = self.session.as_ref() else {
            return;
        };
        let Ok(service) = &self.store else {
            return;
        };
        let Ok(amount) = Money::parse(&self.mov_amount) else {
            self.set_error("Importe inválido");
            return;
        };
        let code = match kind {
            CashMovementKind::CashIn => "CASH_IN",
            CashMovementKind::CashOut => "CASH_OUT",
            CashMovementKind::Expense => "EXPENSE",
        };
        match service.record_cash_movement(user.id, code, amount, &self.mov_concept, &self.mov_ref)
        {
            Ok(()) => {
                self.cash_movement_modal = None;
                self.mov_amount.clear();
                self.mov_concept.clear();
                self.mov_ref.clear();
                self.set_info("Movimiento de caja registrado correctamente");
                self.refresh_cash_state();
                self.refresh_histories();
            }
            Err(error) => self.set_error(error),
        }
    }

    pub fn select_sale_for_detail(&mut self, sale_id: i64) {
        self.selected_sale_id = Some(sale_id);
        if let (Some(user), Ok(service)) = (self.session.as_ref(), &self.store) {
            self.selected_sale_lines = service
                .returnable_sale_lines(user.id, sale_id)
                .unwrap_or_default();
        }
    }

    pub fn load_returnable_sale(&mut self, sale_id: i64) {
        let Some(user) = self.session.as_ref() else {
            return;
        };
        let Ok(service) = &self.store else {
            return;
        };
        match service.returnable_sale_lines(user.id, sale_id) {
            Ok(lines) => {
                self.selected_return_sale = Some(sale_id);
                self.return_quantities.clear();
                self.return_restock.clear();
                for line in &lines {
                    self.return_quantities.insert(line.sale_line_id, "0".into());
                    self.return_restock.insert(line.sale_line_id);
                }
                self.returnable_lines = lines;
            }
            Err(error) => self.set_error(format!("No se pudo cargar la venta: {error}")),
        }
    }

    pub fn submit_return(&mut self) {
        let (Some(user), Some(sale_id), Ok(service)) =
            (self.session.as_ref(), self.selected_return_sale, &self.store)
        else {
            return;
        };
        let mut lines = Vec::new();
        for item in &self.returnable_lines {
            let text = self
                .return_quantities
                .get(&item.sale_line_id)
                .map(|s| s.trim())
                .unwrap_or("");
            if text.is_empty() || text == "0" || text == "0.00" {
                continue;
            }
            let Ok(qty) = Quantity::parse(text) else {
                self.set_error(format!("Cantidad inválida para {}", item.name));
                return;
            };
            if qty.is_positive() {
                lines.push(ReturnLineWrite {
                    sale_line_id: item.sale_line_id,
                    quantity: qty,
                    restock: self.return_restock.contains(&item.sale_line_id),
                });
            }
        }
        if lines.is_empty() {
            self.set_error("Indica al menos un artículo a devolver");
            return;
        }
        match service.process_return(
            user.id,
            sale_id,
            &self.return_reason,
            &self.refund_method,
            &lines,
        ) {
            Ok(folio) => {
                self.return_reason.clear();
                self.show_return_modal = false;
                self.returns_tab = 1; // Switch directly to History tab so user sees persisted return
                self.set_info(format!("Devolución registrada · Folio {folio}"));
                self.refresh_all_data();
                self.load_returnable_sale(sale_id);
            }
            Err(error) => self.set_error(format!("No se pudo registrar devolución: {error}")),
        }
    }

    pub fn navigate_to(&mut self, page: Page) {
        self.page = page;
        match page {
            Page::Dashboard => {
                self.refresh_dashboard();
                self.refresh_histories();
            }
            Page::CashControl => {
                self.refresh_cash_state();
                self.refresh_histories();
            }
            Page::Pos => {
                self.refresh_cash_state();
                self.refresh_catalog();
                self.refresh_categories();
            }
            Page::Products => {
                self.refresh_categories();
                self.refresh_products_admin();
            }
            Page::Categories => self.refresh_categories(),
            Page::Inventory => {
                self.refresh_products_admin();
                self.refresh_inventory();
            }
            Page::Sales | Page::Returns => self.refresh_histories(),
            Page::Users => self.refresh_users(),
        }
    }

    // --- Admin helpers preserved from original controller ---
    pub fn clear_product_form(&mut self) {
        self.editing_product_id = None;
        self.prod_code.clear();
        self.prod_barcode.clear();
        self.prod_name.clear();
        self.prod_description.clear();
        self.prod_purchase_price = "0.00".into();
        self.prod_sale_price = "0.00".into();
        self.prod_min_stock = "5".into();
        self.prod_unit = "pieza".into();
        self.prod_image_path.clear();
    }

    pub fn load_product_form(&mut self, product_id: i64) {
        let Ok(service) = &self.store else { return };
        if let Ok(Some(detail)) = service.product_detail(product_id) {
            self.editing_product_id = Some(detail.id);
            self.prod_code = detail.code;
            self.prod_barcode = detail.barcode;
            self.prod_name = detail.name;
            self.prod_description = detail.description;
            self.prod_category_id = Some(detail.category_id);
            self.prod_subcategory_id = detail.subcategory_id;
            self.prod_purchase_price = detail.purchase_price;
            self.prod_sale_price = detail.sale_price;
            self.prod_min_stock = detail.minimum_stock;
            self.prod_unit = detail.unit;
            self.prod_image_path = detail.image_path.unwrap_or_default();
        }
    }

    pub fn save_product(&mut self) {
        let (Some(user), Ok(service)) = (self.session.as_ref(), &self.store) else {
            return;
        };
        let Some(category_id) = self.prod_category_id else {
            self.set_error("Selecciona una categoría");
            return;
        };
        let (Ok(purchase_price), Ok(sale_price), Ok(minimum_stock)) = (
            Money::parse(&self.prod_purchase_price),
            Money::parse(&self.prod_sale_price),
            Quantity::parse(&self.prod_min_stock),
        ) else {
            self.set_error("Precios o stock mínimo inválidos");
            return;
        };
        let cmd = ProductWrite {
            id: self.editing_product_id,
            code: self.prod_code.clone(),
            barcode: self.prod_barcode.clone(),
            name: self.prod_name.clone(),
            description: self.prod_description.clone(),
            category_id,
            subcategory_id: self.prod_subcategory_id,
            purchase_price,
            sale_price,
            minimum_stock,
            unit: self.prod_unit.clone(),
            image_path: (!self.prod_image_path.trim().is_empty())
                .then(|| self.prod_image_path.trim().to_owned()),
        };
        match service.save_product(user.id, &cmd) {
            Ok(_) => {
                self.clear_product_form();
                self.set_info("Producto guardado correctamente");
                self.refresh_products_admin();
                self.refresh_catalog();
                self.refresh_dashboard();
            }
            Err(error) => self.set_error(error),
        }
    }

    pub fn save_category(&mut self) {
        let (Some(user), Ok(service)) = (self.session.as_ref(), &self.store) else {
            return;
        };
        let cmd = ClassificationWrite {
            id: self.editing_category_id,
            category_id: None,
            name: self.category_name.clone(),
            description: self.category_description.clone(),
        };
        match service.save_category(user.id, &cmd) {
            Ok(id) => {
                self.editing_category_id = None;
                self.selected_category_id = Some(id);
                self.category_name.clear();
                self.category_description.clear();
                self.set_info("Categoría guardada");
                self.refresh_categories();
            }
            Err(error) => self.set_error(error),
        }
    }

    pub fn save_subcategory(&mut self) {
        let (Some(user), Ok(service)) = (self.session.as_ref(), &self.store) else {
            return;
        };
        let cmd = ClassificationWrite {
            id: self.editing_subcategory_id,
            category_id: self.selected_category_id,
            name: self.subcategory_name.clone(),
            description: self.subcategory_description.clone(),
        };
        match service.save_subcategory(user.id, &cmd) {
            Ok(_) => {
                self.editing_subcategory_id = None;
                self.subcategory_name.clear();
                self.subcategory_description.clear();
                self.set_info("Subcategoría guardada");
                self.refresh_categories();
            }
            Err(error) => self.set_error(error),
        }
    }

    pub fn save_inventory_movement(&mut self) {
        let (Some(user), Some(product_id), Ok(service)) =
            (self.session.as_ref(), self.inventory_product_id, &self.store)
        else {
            self.set_error("Selecciona un producto");
            return;
        };
        match service.record_inventory_movement(
            user.id,
            product_id,
            &self.inventory_type,
            &self.inventory_qty,
            &self.inventory_reason,
            &self.inventory_ref,
        ) {
            Ok(()) => {
                self.inventory_qty = "1".into();
                self.inventory_reason.clear();
                self.inventory_ref.clear();
                self.set_info("Movimiento de inventario registrado");
                self.refresh_products_admin();
                self.refresh_catalog();
                self.refresh_inventory();
                self.refresh_dashboard();
            }
            Err(error) => self.set_error(error),
        }
    }

    pub fn clear_user_form(&mut self) {
        self.editing_user_id = None;
        self.user_first_name.clear();
        self.user_last_name.clear();
        self.user_username.clear();
        self.user_role = "CAJERO".into();
        self.user_password.clear();
        self.user_password_confirm.clear();
        self.user_audit.clear();
    }

    pub fn save_managed_user(&mut self) {
        let (Some(user), Ok(service)) = (self.session.as_ref(), &self.store) else {
            return;
        };
        if let Some(id) = self.editing_user_id {
            match service.update_managed_user(
                user.id,
                id,
                &self.user_first_name,
                &self.user_last_name,
                &self.user_username,
                &self.user_role,
            ) {
                Ok(()) => {
                    self.set_info("Usuario actualizado correctamente");
                    self.refresh_users();
                }
                Err(error) => self.set_error(error),
            }
        } else {
            if self.user_password.len() < 8 {
                self.set_error("La contraseña debe tener al menos 8 caracteres");
                return;
            }
            if self.user_password != self.user_password_confirm {
                self.set_error("Las contraseñas no coinciden");
                return;
            }
            let hash = hash_password(&self.user_password);
            match service.create_managed_user(
                user.id,
                &self.user_first_name,
                &self.user_last_name,
                &self.user_username,
                &self.user_role,
                &hash,
            ) {
                Ok(_) => {
                    self.clear_user_form();
                    self.set_info("Usuario creado correctamente");
                    self.refresh_users();
                }
                Err(error) => self.set_error(error),
            }
        }
    }

    pub fn reset_user_password(&mut self) {
        let (Some(user), Some(id), Ok(service)) =
            (self.session.as_ref(), self.editing_user_id, &self.store)
        else {
            return;
        };
        if self.user_password.len() < 8 {
            self.set_error("La nueva contraseña debe tener al menos 8 caracteres");
            return;
        }
        if self.user_password != self.user_password_confirm {
            self.set_error("Las contraseñas no coinciden");
            return;
        }
        let hash = hash_password(&self.user_password);
        match service.reset_managed_password(user.id, id, &hash) {
            Ok(()) => {
                self.user_password.clear();
                self.user_password_confirm.clear();
                self.set_info("Contraseña restablecida correctamente");
                self.refresh_users();
            }
            Err(error) => self.set_error(error),
        }
    }
}

impl eframe::App for PosApp {
    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        if !self.theme_applied {
            apply_theme(ctx);
            self.theme_applied = true;
        }

        // 1. Login screen (full-screen, no top nav bar)
        if self.session.is_none() {
            login::show_login(self, ctx);
            return;
        }

        // 2. Apertura de Caja (mandatory for CAJERO/ENCARGADO when closed; optional for ADMIN when requested)
        let must_open_cash = !self.cash_open && (!self.is_admin() || self.admin_opening_cash);
        if must_open_cash {
            login::show_open_cash(self, ctx);
            return;
        }

        // 3. Full-screen POS (dedicated top bar, no module nav pills)
        if self.page == Page::Pos {
            pos::show_pos(self, ctx);
            modals::show_all_modals(self, ctx);
            return;
        }

        // 4. Secondary modules with sleek Bienestar white top bar (zero sidebars!)
        secondary::show_top_nav_bar(self, ctx);

        egui::CentralPanel::default()
            .frame(
                egui::Frame::none()
                    .fill(crate::view::theme::BG_CANVAS)
                    .inner_margin(egui::Margin::symmetric(22.0, 16.0)),
            )
            .show(ctx, |ui| {
                secondary::show_feedback_banner(self, ui);
                match self.page {
                    Page::Dashboard => dashboard::show_dashboard(self, ui),
                    Page::CashControl => secondary::show_cash_control(self, ui),
                    Page::Products => secondary::show_products(self, ui),
                    Page::Categories => secondary::show_categories(self, ui),
                    Page::Inventory => secondary::show_inventory(self, ui),
                    Page::Sales => secondary::show_sales(self, ui),
                    Page::Returns => secondary::show_returns(self, ui),
                    Page::Users => secondary::show_users(self, ui),
                    Page::Pos => {}
                }
            });

        modals::show_all_modals(self, ctx);
    }
}

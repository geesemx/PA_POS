use crate::dao::sqlite_store::{CashCountLine,CashMovementItem, CashSessionSummary, CashXHistoryItem, CashZHistoryItem, CategoryItem, ClassificationWrite, DailySalesSummaryItem, DashboardSummary, InventoryMovementItem, ManagedUser, Product, ProductDetail, ProductWrite, ReturnHistoryItem, ReturnLineWrite, ReturnableSaleLine, SaleHistoryItem, SalesPaymentSummaryItem, Store, SubcategoryItem, TopProductItem, User, UserAuditItem};
use bienestar_pos_engine::{Money, PaymentAllocation, ShoppingCart};

/// Application service boundary for authentication, catalog reads, cash sessions and checkout.
pub struct PosService {
    store: Store,
}

impl PosService {
    pub fn open() -> Result<Self, String> { Ok(Self { store: Store::open()? }) }
    pub fn authenticate(&self, username: &str, password: &str) -> Result<Option<User>, String> {
        self.store.authenticate(username, password)
    }
    pub fn list_active_users(&self) -> Result<Vec<User>, String> { self.store.list_active_users() }
    pub fn list_active_authorizers(&self, exclude_user_id: i64) -> Result<Vec<User>, String> { self.store.list_active_authorizers(exclude_user_id) }
    pub fn authorize_pos_override(&self, requester_id: i64, username: &str, password: &str, action: &str, details: &str) -> Result<User, String> {
        self.store.authorize_pos_override(requester_id, username, password, action, details)
    }
    pub fn current_cash_session_summary(&self) -> Result<Option<CashSessionSummary>, String> { self.store.current_cash_session_summary() }
    pub fn record_cash_movement(&self, user_id: i64, movement_type: &str, amount: Money, concept: &str, reference: &str) -> Result<(), String> {
        self.store.record_cash_movement(user_id, movement_type, amount, concept, reference)
    }
    pub fn list_session_movements(&self, session_id: i64, limit: i64) -> Result<Vec<CashMovementItem>, String> {
        self.store.list_session_movements(session_id, limit)
    }
    pub fn dashboard_top_products(&self, limit: i64) -> Result<Vec<TopProductItem>, String> { self.store.dashboard_top_products(limit) }
    pub fn dashboard_inventory_alerts(&self, limit: i64) -> Result<Vec<Product>, String> { self.store.dashboard_inventory_alerts(limit) }
    pub fn list_managed_users(&self,actor:i64,query:&str,include_inactive:bool)->Result<Vec<ManagedUser>,String>{self.store.list_managed_users(actor,query,include_inactive)}
    pub fn create_managed_user(&self,actor:i64,first:&str,last:&str,username:&str,role:&str,password_hash:&str)->Result<i64,String>{self.store.create_managed_user(actor,first,last,username,role,password_hash)}
    pub fn update_managed_user(&self,actor:i64,id:i64,first:&str,last:&str,username:&str,role:&str)->Result<(),String>{self.store.update_managed_user(actor,id,first,last,username,role)}
    pub fn set_managed_user_active(&self,actor:i64,id:i64,active:bool)->Result<(),String>{self.store.set_managed_user_active(actor,id,active)}
    pub fn reset_managed_password(&self,actor:i64,id:i64,password_hash:&str)->Result<(),String>{self.store.reset_managed_password(actor,id,password_hash)}
    pub fn user_audit(&self,actor:i64,id:i64)->Result<Vec<UserAuditItem>,String>{self.store.user_audit(actor,id)}
    pub fn has_open_cash_session(&self, user_id: i64) -> Result<bool, String> {
        self.store.has_open_cash_session(user_id)
    }
    pub fn open_cash_session(&self, user_id: i64, opening_fund: Money,counts:&[CashCountLine]) -> Result<(), String> {
        self.store.open_cash_session(user_id, opening_fund,counts)
    }
    pub fn close_cash_session(&self,user_id:i64,counts:&[CashCountLine],notes:&str)->Result<String,String>{
        self.store.close_cash_session(user_id,counts,notes)
    }
    pub fn search_products(&self, query: &str) -> Result<Vec<Product>, String> {
        self.store.search_products(query)
    }
    pub fn list_products_admin(&self,query:&str,include_inactive:bool)->Result<Vec<Product>,String>{self.store.list_products_admin(query,include_inactive)}
    pub fn dashboard_summary(&self)->Result<DashboardSummary,String>{self.store.dashboard_summary()}
    pub fn sales_period(&self,actor_id:i64,from:Option<&str>,to:Option<&str>,limit:i64)->Result<Vec<SaleHistoryItem>,String>{self.store.sales_period(actor_id,from,to,limit)}
    pub fn sales_by_payment(&self,actor_id:i64,from:Option<&str>,to:Option<&str>)->Result<Vec<SalesPaymentSummaryItem>,String>{self.store.sales_by_payment(actor_id,from,to)}
    pub fn sales_by_day(&self,actor_id:i64,from:Option<&str>,to:Option<&str>)->Result<Vec<DailySalesSummaryItem>,String>{self.store.sales_by_day(actor_id,from,to)}
    pub fn export_ticket_html(&self,sale_id:i64)->Result<std::path::PathBuf,String>{self.store.export_ticket_html(sale_id)}
    pub fn export_sales_csv(&self,actor_id:i64,from:Option<&str>,to:Option<&str>)->Result<std::path::PathBuf,String>{self.store.export_sales_csv(actor_id,from,to)}
    pub fn export_return_html(&self,actor_id:i64,return_id:i64)->Result<std::path::PathBuf,String>{self.store.export_return_html(actor_id,return_id)}
    pub fn returnable_sale_lines(&self,actor_id:i64,sale_id:i64)->Result<Vec<ReturnableSaleLine>,String>{self.store.returnable_sale_lines(actor_id,sale_id)}
    pub fn process_return(&self,actor_id:i64,sale_id:i64,reason:&str,method:&str,lines:&[ReturnLineWrite])->Result<String,String>{self.store.process_return(actor_id,sale_id,reason,method,lines)}
    pub fn list_returns(&self,user_id:Option<i64>,limit:i64)->Result<Vec<ReturnHistoryItem>,String>{self.store.list_returns(user_id,limit)}
    pub fn list_cash_movements(&self,user_id:i64,limit:i64)->Result<Vec<CashMovementItem>,String>{self.store.list_cash_movements(user_id,limit)}
    pub fn list_z_reports(&self,user_id:i64,is_cashier:bool,limit:i64)->Result<Vec<CashZHistoryItem>,String>{self.store.list_z_reports(user_id,is_cashier,limit)}
    pub fn list_x_reports(&self,user_id:i64,is_cashier:bool,limit:i64)->Result<Vec<CashXHistoryItem>,String>{self.store.list_x_reports(user_id,is_cashier,limit)}
    pub fn create_x_report(&self,user_id:i64)->Result<String,String>{self.store.create_x_report(user_id)}
    pub fn record_inventory_movement(&self,actor_id:i64,product_id:i64,movement_type:&str,quantity:&str,reason:&str,reference:&str)->Result<(),String>{self.store.record_inventory_movement(actor_id,product_id,movement_type,quantity,reason,reference)}
    pub fn list_inventory_movements(&self,limit:i64)->Result<Vec<InventoryMovementItem>,String>{self.store.list_inventory_movements(limit)}
    pub fn list_categories(&self,include_inactive:bool)->Result<Vec<CategoryItem>,String>{self.store.list_categories(include_inactive)}
    pub fn list_subcategories(&self,category_id:i64,include_inactive:bool)->Result<Vec<SubcategoryItem>,String>{self.store.list_subcategories(category_id,include_inactive)}
    pub fn save_category(&self,actor_id:i64,command:&ClassificationWrite)->Result<i64,String>{self.store.save_category(actor_id,command)}
    pub fn save_subcategory(&self,actor_id:i64,command:&ClassificationWrite)->Result<i64,String>{self.store.save_subcategory(actor_id,command)}
    pub fn set_classification_active(&self,actor_id:i64,kind:&str,id:i64,active:bool)->Result<(),String>{self.store.set_classification_active(actor_id,kind,id,active)}
    pub fn product_detail(&self,id:i64)->Result<Option<ProductDetail>,String>{self.store.product_detail(id)}
    pub fn save_product(&self,actor_id:i64,command:&ProductWrite)->Result<i64,String>{self.store.save_product(actor_id,command)}
    pub fn set_product_active(&self,actor_id:i64,id:i64,active:bool)->Result<(),String>{self.store.set_product_active(actor_id,id,active)}
    pub fn checkout(&self, cart: &ShoppingCart, user_id: i64, key: &str, payments:&[PaymentAllocation]) -> Result<String, String> {
        self.store.checkout(cart, user_id, key, payments)
    }
}

use rusqlite::{params, Connection, Error as SqlError, OptionalExtension, Result as SqlResult, TransactionBehavior};
use std::cell::RefCell;
use base64::{engine::general_purpose::STANDARD, Engine};
use pbkdf2::pbkdf2_hmac;
use sha2::Sha256;
use subtle::ConstantTimeEq;
use std::path::PathBuf;
use bienestar_pos_engine::{CashPaymentProcessor, Money, PaymentAllocation, PaymentMethod, Quantity, ShoppingCart};

#[derive(Clone)]
pub struct Product { pub id: i64, pub code: String, pub barcode: String, pub name: String, pub category_id: i64, pub price_cents: i64, pub stock: String, pub minimum_stock: String, pub unit: String, pub image_path: Option<String>, pub active: bool }
#[derive(Clone)]
pub struct CashSessionSummary {
    pub id: i64,
    pub folio: String,
    pub opened_by: i64,
    pub opened_by_name: String,
    pub opened_at: String,
    pub opening_fund_cents: i64,
    pub cash_in_cents: i64,
    pub cash_out_cents: i64,
    pub expenses_cash_cents: i64,
    pub sales_cash_cents: i64,
    pub sales_card_cents: i64,
    pub sales_transfer_cents: i64,
    pub refunds_cash_cents: i64,
    pub sales_count: i64,
    pub refunds_count: i64,
    pub expected_cash_cents: i64,
    pub movement_count: i64,
}
#[derive(Clone)]
pub struct TopProductItem { pub code: String, pub name: String, pub units: String, pub total_cents: i64 }
#[derive(Clone)]
pub struct User { pub id: i64, pub username: String, pub display_name: String, pub role: String }
#[derive(Clone)]
pub struct ManagedUser { pub id:i64,pub first_name:String,pub last_name:String,pub username:String,pub role:String,pub active:bool,pub created_at:String }
#[derive(Clone)]
pub struct UserAuditItem {pub actor:String,pub action:String,pub details:String,pub occurred_at:String}
#[derive(Clone,Default)]
pub struct DashboardSummary { pub daily_sales_cents:i64,pub daily_sales_count:i64,pub active_products:i64,pub low_stock:i64,pub out_of_stock:i64 }
#[derive(Clone)]
pub struct SaleHistoryItem { pub id:i64,pub folio:String,pub sold_at:String,pub cashier:String,pub total_cents:i64,pub payment_method:String,pub item_count:i64 }
#[derive(Clone)]
pub struct SalesPaymentSummaryItem {pub payment_method:String,pub sales_count:i64,pub total_cents:i64,pub units:String,pub average_cents:i64,pub share_basis_points:i64}
#[derive(Clone)]
pub struct DailySalesSummaryItem {pub date:String,pub sales_count:i64,pub total_cents:i64,pub units:String,pub average_cents:i64}
#[derive(Clone)]
pub struct ReturnableSaleLine {pub sale_line_id:i64,pub code:String,pub name:String,pub sold_quantity:String,pub returned_quantity:String,pub returnable_quantity:String,pub unit_price:String,pub discount_percent:String,pub remaining_refund_cents:i64}
#[derive(Clone)]
pub struct ReturnLineWrite {pub sale_line_id:i64,pub quantity:Quantity,pub restock:bool}
#[derive(Clone)]
pub struct ReturnHistoryItem {pub id:i64,pub folio:String,pub sale_folio:String,pub returned_at:String,pub cashier:String,pub reason:String,pub refund_method:String,pub total_cents:i64}
#[derive(Clone)]
pub struct CashMovementItem { pub occurred_at:String,pub movement_type:String,pub amount_cents:i64,pub concept:String,pub reference:String }
#[derive(Clone)]
pub struct CashZHistoryItem { pub folio:String,pub created_at:String,pub expected_cents:i64,pub counted_cents:i64,pub difference_cents:i64,pub notes:String }
#[derive(Clone)]
pub struct CashXHistoryItem { pub folio:String,pub created_at:String,pub snapshot_json:String }
#[derive(Clone,Copy)]
pub struct CashDenomination { pub code:&'static str,pub label:&'static str,pub value:Money }
#[derive(Clone)]
pub struct CashCountLine { pub code:String,pub label:String,pub value:Money,pub quantity:i64 }
pub fn cash_denominations()->[CashDenomination;12]{[
    CashDenomination{code:"B1000",label:"Billete $1,000",value:Money::from_cents(100000)},CashDenomination{code:"B500",label:"Billete $500",value:Money::from_cents(50000)},CashDenomination{code:"B200",label:"Billete $200",value:Money::from_cents(20000)},CashDenomination{code:"B100",label:"Billete $100",value:Money::from_cents(10000)},CashDenomination{code:"B50",label:"Billete $50",value:Money::from_cents(5000)},CashDenomination{code:"B20",label:"Billete $20",value:Money::from_cents(2000)},CashDenomination{code:"M20",label:"Moneda $20",value:Money::from_cents(2000)},CashDenomination{code:"M10",label:"Moneda $10",value:Money::from_cents(1000)},CashDenomination{code:"M5",label:"Moneda $5",value:Money::from_cents(500)},CashDenomination{code:"M2",label:"Moneda $2",value:Money::from_cents(200)},CashDenomination{code:"M1",label:"Moneda $1",value:Money::from_cents(100)},CashDenomination{code:"M050",label:"Moneda $0.50",value:Money::from_cents(50)}
]}
#[derive(Clone)]
pub struct InventoryMovementItem { pub occurred_at:String,pub product_code:String,pub product_name:String,pub movement_type:String,pub quantity:String,pub previous_stock:String,pub new_stock:String,pub actor:String,pub reason:String,pub reference:String }
#[derive(Clone)]
pub struct CategoryItem { pub id:i64,pub name:String,pub description:String,pub active:bool }
#[derive(Clone)]
pub struct SubcategoryItem { pub id:i64,pub category_id:i64,pub name:String,pub description:String,pub active:bool }
pub struct ClassificationWrite { pub id:Option<i64>,pub category_id:Option<i64>,pub name:String,pub description:String }
#[derive(Clone)]
pub struct ProductDetail { pub id:i64,pub code:String,pub barcode:String,pub name:String,pub description:String,pub category_id:i64,pub subcategory_id:Option<i64>,pub purchase_price:String,pub sale_price:String,pub minimum_stock:String,pub unit:String,pub image_path:Option<String> }
pub struct ProductWrite { pub id:Option<i64>,pub code:String,pub barcode:String,pub name:String,pub description:String,pub category_id:i64,pub subcategory_id:Option<i64>,pub purchase_price:Money,pub sale_price:Money,pub minimum_stock:Quantity,pub unit:String,pub image_path:Option<String> }

pub struct Store { connection: RefCell<Connection> }

impl Store {
    pub fn open() -> Result<Self, String> {
        let path = std::env::var_os("BIENESTARPOS_DB")
            .map(PathBuf::from)
            .unwrap_or_else(default_database_path);
        if let Some(parent) = path.parent() { std::fs::create_dir_all(parent).map_err(|e| e.to_string())?; }
        let connection = Connection::open(path).map_err(|e| e.to_string())?;
        connection.busy_timeout(std::time::Duration::from_secs(5)).map_err(|e| e.to_string())?;
        Ok(Self { connection: RefCell::new(connection) })
    }

    pub fn authenticate(&self, username: &str, password: &str) -> Result<Option<User>, String> {
        let record = self.connection.borrow().query_row(
            "SELECT id, username, display_name, role, password_hash FROM app_user WHERE username=?1 COLLATE NOCASE AND active=1",
            [username.trim()],
            |r| Ok((r.get::<_,i64>(0)?,r.get::<_,String>(1)?,r.get::<_,String>(2)?,r.get::<_,String>(3)?,r.get::<_,String>(4)?)),
        );
        let (id, username, display_name, role, encoded) = match record {
            Ok(user) => user,
            Err(SqlError::QueryReturnedNoRows) => return Ok(None),
            Err(error) => return Err(error.to_string()),
        };
        if verify_password(password, &encoded) { Ok(Some(User { id, username, display_name, role })) } else { Ok(None) }
    }

    pub fn list_active_users(&self) -> Result<Vec<User>, String> {
        let connection = self.connection.borrow();
        let mut stmt = connection.prepare(
            "SELECT id, username, display_name, role FROM app_user WHERE active=1 ORDER BY CASE role WHEN 'ADMIN' THEN 0 WHEN 'ENCARGADO' THEN 1 ELSE 2 END, display_name COLLATE NOCASE, id"
        ).map_err(|e| e.to_string())?;
        let rows = stmt.query_map([], |r| Ok(User { id: r.get(0)?, username: r.get(1)?, display_name: r.get(2)?, role: r.get(3)? })).map_err(|e| e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e| e.to_string())
    }

    pub fn list_active_authorizers(&self, exclude_user_id: i64) -> Result<Vec<User>, String> {
        let connection = self.connection.borrow();
        let mut stmt = connection.prepare(
            "SELECT id, username, display_name, role FROM app_user WHERE active=1 AND role IN ('ADMIN','ENCARGADO') AND id<>?1 ORDER BY CASE role WHEN 'ADMIN' THEN 0 ELSE 1 END, display_name COLLATE NOCASE, id"
        ).map_err(|e| e.to_string())?;
        let rows = stmt.query_map([exclude_user_id], |r| Ok(User { id: r.get(0)?, username: r.get(1)?, display_name: r.get(2)?, role: r.get(3)? })).map_err(|e| e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e| e.to_string())
    }

    pub fn authorize_pos_override(&self, requester_id: i64, username: &str, password: &str, action: &str, details: &str) -> Result<User, String> {
        let Some(authorizer) = self.authenticate(username, password)? else {
            return Err("Credenciales de supervisor inválidas".into());
        };
        if !["ADMIN", "ENCARGADO"].contains(&authorizer.role.as_str()) {
            return Err("Solo un Administrador o Encargado puede autorizar esta operación".into());
        }
        if authorizer.id == requester_id {
            return Err("La autorización debe otorgarla otro supervisor distinto al operador".into());
        }
        let clean_action = action.trim();
        let clean_details = details.trim();
        if clean_details.len() < 3 {
            return Err("Captura un motivo de al menos 3 caracteres".into());
        }
        let connection = self.connection.borrow();
        let open_session: Option<i64> = connection.query_row(
            "SELECT id FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN' LIMIT 1",
            [],
            |r| r.get(0),
        ).optional().map_err(|e| e.to_string())?;
        if let Some(session_id) = open_session {
            let now: String = connection.query_row("SELECT datetime('now','localtime')", [], |r| r.get(0)).map_err(|e| e.to_string())?;
            let audit_action = format!("POS_AUTH_{}", if clean_action.is_empty() { "OVERRIDE" } else { clean_action });
            let audit_details = format!("Autorizado por {} ({}) para usuario #{}: {}", authorizer.display_name, authorizer.role, requester_id, clean_details);
            connection.execute(
                "INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?1,?2,?3,'pos_override',?4,?5,?6)",
                params![session_id, authorizer.id, audit_action, requester_id, now, audit_details],
            ).map_err(|e| e.to_string())?;
        }
        Ok(authorizer)
    }

    pub fn current_cash_session_summary(&self) -> Result<Option<CashSessionSummary>, String> {
        let connection = self.connection.borrow();
        let header: Option<(i64, String, i64, String, String, i64)> = connection.query_row(
            "SELECT cs.id, cs.folio, cs.opened_by, COALESCE(u.display_name, u.username), COALESCE(cs.opened_at, ''), CAST(ROUND(COALESCE(cs.opening_fund,0)*100) AS INTEGER) FROM cash_session cs JOIN app_user u ON u.id=cs.opened_by WHERE cs.terminal_code='CAJA-1' AND cs.status='OPEN' LIMIT 1",
            [],
            |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?, r.get(4)?, r.get(5)?)),
        ).optional().map_err(|e| e.to_string())?;
        let Some((id, folio, opened_by, opened_by_name, opened_at, opening_fund_cents)) = header else {
            return Ok(None);
        };
        let (cash_in_cents, cash_out_cents, expenses_cash_cents, refunds_cash_cents, refunds_count, expected_cash_cents, movement_count): (i64, i64, i64, i64, i64, i64, i64) = connection.query_row(
            "SELECT
                CAST(ROUND(COALESCE(SUM(CASE WHEN movement_type='CASH_IN' THEN amount ELSE 0 END),0)*100) AS INTEGER),
                CAST(ROUND(COALESCE(SUM(CASE WHEN movement_type='CASH_OUT' THEN amount ELSE 0 END),0)*100) AS INTEGER),
                CAST(ROUND(COALESCE(SUM(CASE WHEN movement_type='EXPENSE' AND expense_paid_cash=1 THEN amount ELSE 0 END),0)*100) AS INTEGER),
                CAST(ROUND(COALESCE(SUM(CASE WHEN movement_type='REFUND' THEN amount ELSE 0 END),0)*100) AS INTEGER),
                SUM(CASE WHEN movement_type='REFUND' THEN 1 ELSE 0 END),
                CAST(ROUND(COALESCE(SUM(CASE WHEN movement_type IN ('OPENING','CASH_IN','SALE','CASH_ADJUSTMENT') THEN amount WHEN movement_type IN ('CASH_OUT','REFUND') OR (movement_type='EXPENSE' AND expense_paid_cash=1) THEN -amount ELSE 0 END),0)*100) AS INTEGER),
                COUNT(*)
             FROM cash_movement WHERE session_id=?1",
            [id],
            |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?, r.get::<_, Option<i64>>(4)?.unwrap_or(0), r.get(5)?, r.get(6)?)),
        ).map_err(|e| e.to_string())?;
        let (sales_count, sales_cash_cents, sales_card_cents, sales_transfer_cents): (i64, i64, i64, i64) = connection.query_row(
            "SELECT COUNT(s.id), CAST(ROUND(COALESCE(SUM(p.cash_amount),0)*100) AS INTEGER), CAST(ROUND(COALESCE(SUM(p.card_amount),0)*100) AS INTEGER), CAST(ROUND(COALESCE(SUM(p.transfer_amount),0)*100) AS INTEGER) FROM sale s LEFT JOIN sale_payment p ON p.sale_id=s.id WHERE s.cash_session_id=?1 AND s.status='COMPLETED'",
            [id],
            |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?)),
        ).map_err(|e| e.to_string())?;
        Ok(Some(CashSessionSummary {
            id, folio, opened_by, opened_by_name, opened_at, opening_fund_cents,
            cash_in_cents, cash_out_cents, expenses_cash_cents, sales_cash_cents,
            sales_card_cents, sales_transfer_cents, refunds_cash_cents, sales_count,
            refunds_count, expected_cash_cents, movement_count,
        }))
    }

    pub fn record_cash_movement(&self, user_id: i64, movement_type: &str, amount: Money, concept: &str, reference: &str) -> Result<(), String> {
        let kind = movement_type.trim();
        if !["CASH_IN", "CASH_OUT", "EXPENSE"].contains(&kind) {
            return Err("Tipo de movimiento de caja inválido".into());
        }
        if !amount.is_positive() {
            return Err("El importe debe ser mayor a $0.00".into());
        }
        let clean_concept = concept.trim();
        if clean_concept.len() < 3 || clean_concept.len() > 200 {
            return Err("El concepto debe tener entre 3 y 200 caracteres".into());
        }
        let clean_ref = reference.trim();
        if clean_ref.len() > 120 {
            return Err("La referencia no puede superar 120 caracteres".into());
        }
        let mut connection = self.connection.borrow_mut();
        let tx = connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e| e.to_string())?;
        let session_id: i64 = tx.query_row(
            "SELECT id FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN' LIMIT 1",
            [],
            |r| r.get(0),
        ).map_err(|_| "No hay un turno de caja abierto".to_owned())?;
        if kind == "CASH_OUT" || kind == "EXPENSE" {
            let expected_text: String = tx.query_row(
                "SELECT CAST(COALESCE(SUM(CASE WHEN movement_type IN ('OPENING','CASH_IN','SALE','CASH_ADJUSTMENT') THEN amount WHEN movement_type IN ('CASH_OUT','REFUND') OR (movement_type='EXPENSE' AND expense_paid_cash=1) THEN -amount ELSE 0 END),0) AS TEXT) FROM cash_movement WHERE session_id=?1",
                [session_id],
                |r| r.get(0),
            ).map_err(|e| e.to_string())?;
            let available = Money::parse(&expected_text).map_err(|e| e.to_string())?;
            if amount.cents() > available.cents() {
                return Err("El monto supera el efectivo disponible en caja".into());
            }
        }
        let now: String = tx.query_row("SELECT datetime('now','localtime')", [], |r| r.get(0)).map_err(|e| e.to_string())?;
        tx.execute(
            "INSERT INTO cash_movement(session_id,movement_type,amount,user_id,occurred_at,concept,reference,expense_paid_cash) VALUES(?1,?2,?3,?4,?5,?6,?7,1)",
            params![session_id, kind, money_db(amount), user_id, now, clean_concept, clean_ref],
        ).map_err(|e| e.to_string())?;
        let movement_id = tx.last_insert_rowid();
        tx.execute(
            "INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?1,?2,?3,'cash_movement',?4,?5,?6)",
            params![session_id, user_id, kind, movement_id, now, format!("{clean_concept}; importe={}", money_db(amount))],
        ).map_err(|e| e.to_string())?;
        tx.commit().map_err(|e| e.to_string())
    }

    pub fn list_session_movements(&self, session_id: i64, limit: i64) -> Result<Vec<CashMovementItem>, String> {
        let connection = self.connection.borrow();
        let mut stmt = connection.prepare(
            "SELECT occurred_at, movement_type, CAST(ROUND(amount*100) AS INTEGER), concept, COALESCE(reference,'') FROM cash_movement WHERE session_id=?1 ORDER BY id DESC LIMIT ?2"
        ).map_err(|e| e.to_string())?;
        let rows = stmt.query_map(params![session_id, limit.clamp(1, 300)], |r| Ok(CashMovementItem {
            occurred_at: r.get(0)?, movement_type: r.get(1)?, amount_cents: r.get(2)?, concept: r.get(3)?, reference: r.get(4)?,
        })).map_err(|e| e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e| e.to_string())
    }

    pub fn dashboard_top_products(&self, limit: i64) -> Result<Vec<TopProductItem>, String> {
        let connection = self.connection.borrow();
        let mut stmt = connection.prepare(
            "SELECT l.product_code, l.product_name, CAST(COALESCE(SUM(l.quantity),0) AS TEXT), CAST(ROUND(COALESCE(SUM(l.total),0)*100) AS INTEGER) FROM sale_line l JOIN sale s ON s.id=l.sale_id WHERE s.status='COMPLETED' GROUP BY l.product_id, l.product_code, l.product_name ORDER BY SUM(l.total) DESC LIMIT ?1"
        ).map_err(|e| e.to_string())?;
        let rows = stmt.query_map([limit.clamp(1, 20)], |r| Ok(TopProductItem {
            code: r.get(0)?, name: r.get(1)?, units: r.get(2)?, total_cents: r.get(3)?,
        })).map_err(|e| e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e| e.to_string())
    }

    pub fn dashboard_inventory_alerts(&self, limit: i64) -> Result<Vec<Product>, String> {
        let connection = self.connection.borrow();
        let mut stmt = connection.prepare(
            "SELECT id, internal_code, COALESCE(barcode,''), name, category_id, CAST(ROUND(sale_price*100) AS INTEGER), CAST(stock AS TEXT), CAST(minimum_stock AS TEXT), COALESCE(unit,'pieza'), image_path FROM product WHERE active=1 AND stock<=minimum_stock ORDER BY stock ASC, name ASC LIMIT ?1"
        ).map_err(|e| e.to_string())?;
        let rows = stmt.query_map([limit.clamp(1, 50)], |r| Ok(Product {
            id: r.get(0)?, code: r.get(1)?, barcode: r.get(2)?, name: r.get(3)?, category_id: r.get(4)?,
            price_cents: r.get(5)?, stock: r.get(6)?, minimum_stock: r.get(7)?, unit: r.get(8)?,
            image_path: r.get(9)?, active: true,
        })).map_err(|e| e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e| e.to_string())
    }

    pub fn list_managed_users(&self,actor_id:i64,query:&str,include_inactive:bool)->Result<Vec<ManagedUser>,String>{
        self.require_admin(actor_id)?;let connection=self.connection.borrow();let pattern=format!("%{}%",query.trim());
        let mut statement=connection.prepare("SELECT id,first_name,last_name,username,role,active,created_at FROM app_user WHERE (?1=1 OR active=1) AND (?2='' OR first_name LIKE ?3 ESCAPE '\\' OR last_name LIKE ?3 ESCAPE '\\' OR username LIKE ?3 ESCAPE '\\' OR display_name LIKE ?3 ESCAPE '\\') ORDER BY active DESC,display_name COLLATE NOCASE,id").map_err(|e|e.to_string())?;
        let rows=statement.query_map(params![include_inactive,query.trim(),pattern],|r|Ok(ManagedUser{id:r.get(0)?,first_name:r.get(1)?,last_name:r.get(2)?,username:r.get(3)?,role:r.get(4)?,active:r.get::<_,i64>(5)?==1,created_at:r.get(6)?})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn create_managed_user(&self,actor_id:i64,first:&str,last:&str,username:&str,role:&str,password_hash:&str)->Result<i64,String>{
        validate_managed_user(first,last,username,role)?;let mut connection=self.connection.borrow_mut();let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;require_admin_tx(&tx,actor_id)?;
        tx.execute("INSERT INTO app_user(username,password_hash,display_name,first_name,last_name,role) VALUES(?1,?2,?3,?4,?5,?6)",params![username,password_hash,format!("{} {}",first.trim(),last.trim()).trim(),first.trim(),last.trim(),role]).map_err(map_user_sql_error)?;
        let id=tx.last_insert_rowid();audit_user_change(&tx,actor_id,id,username,"CREATE",&format!("Alta de cuenta con rol {role}"))?;tx.commit().map_err(|e|e.to_string())?;Ok(id)
    }

    pub fn update_managed_user(&self,actor_id:i64,id:i64,first:&str,last:&str,username:&str,role:&str)->Result<(),String>{
        validate_managed_user(first,last,username,role)?;let mut connection=self.connection.borrow_mut();let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;require_admin_tx(&tx,actor_id)?;
        let (old_role,active):(String,i64)=tx.query_row("SELECT role,active FROM app_user WHERE id=?1",[id],|r|Ok((r.get(0)?,r.get(1)?))).map_err(|_|"El usuario seleccionado no existe".to_owned())?;
        if actor_id==id&&role!="ADMIN"{return Err("No puedes cambiar tu propio rol durante una sesión administrativa".into());}
        let admins:i64=tx.query_row("SELECT COUNT(*) FROM app_user WHERE role='ADMIN' AND active=1",[],|r|r.get(0)).map_err(|e|e.to_string())?;
        if active==1&&old_role=="ADMIN"&&role!="ADMIN"&&admins<=1{return Err("No se puede cambiar el rol del único administrador activo".into());}
        tx.execute("UPDATE app_user SET first_name=?1,last_name=?2,display_name=?3,username=?4,role=?5 WHERE id=?6",params![first.trim(),last.trim(),format!("{} {}",first.trim(),last.trim()).trim(),username,role,id]).map_err(map_user_sql_error)?;
        audit_user_change(&tx,actor_id,id,username,if old_role==role{"UPDATE"}else{"ROLE_CHANGE"},&format!("Datos actualizados; rol {old_role} → {role}"))?;tx.commit().map_err(|e|e.to_string())
    }

    pub fn set_managed_user_active(&self,actor_id:i64,id:i64,active:bool)->Result<(),String>{
        let mut connection=self.connection.borrow_mut();let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;require_admin_tx(&tx,actor_id)?;
        let(username,role,current):(String,String,i64)=tx.query_row("SELECT username,role,active FROM app_user WHERE id=?1",[id],|r|Ok((r.get(0)?,r.get(1)?,r.get(2)?))).map_err(|_|"El usuario seleccionado no existe".to_owned())?;
        if (current==1)==active{return Err("El usuario ya tiene ese estado".into());}
        if !active&&actor_id==id{return Err("No puedes desactivar tu propia cuenta durante la sesión".into());}
        if !active&&role=="ADMIN"{let count:i64=tx.query_row("SELECT COUNT(*) FROM app_user WHERE role='ADMIN' AND active=1",[],|r|r.get(0)).map_err(|e|e.to_string())?;if count<=1{return Err("No se puede desactivar el único administrador activo".into());}}
        tx.execute("UPDATE app_user SET active=?1 WHERE id=?2",params![active as i64,id]).map_err(|e|e.to_string())?;
        audit_user_change(&tx,actor_id,id,&username,if active{"REACTIVATE"}else{"DEACTIVATE"},if active{"Cuenta reactivada"}else{"Cuenta desactivada"})?;tx.commit().map_err(|e|e.to_string())
    }

    pub fn reset_managed_password(&self,actor_id:i64,id:i64,password_hash:&str)->Result<(),String>{
        let mut connection=self.connection.borrow_mut();let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;require_admin_tx(&tx,actor_id)?;
        let username:String=tx.query_row("SELECT username FROM app_user WHERE id=?1",[id],|r|r.get(0)).map_err(|_|"El usuario seleccionado no existe".to_owned())?;
        tx.execute("UPDATE app_user SET password_hash=?1 WHERE id=?2",params![password_hash,id]).map_err(|e|e.to_string())?;
        audit_user_change(&tx,actor_id,id,&username,"PASSWORD_RESET","Contraseña restablecida; no se registra su valor ni hash")?;tx.commit().map_err(|e|e.to_string())
    }

    pub fn user_audit(&self,actor_id:i64,id:i64)->Result<Vec<UserAuditItem>,String>{
        self.require_admin(actor_id)?;let connection=self.connection.borrow();let mut stmt=connection.prepare("SELECT actor_username,action,details,occurred_at FROM user_admin_audit WHERE affected_user_id=?1 ORDER BY occurred_at DESC,id DESC LIMIT 100").map_err(|e|e.to_string())?;
        let rows=stmt.query_map([id],|r|Ok(UserAuditItem{actor:r.get(0)?,action:r.get(1)?,details:r.get(2)?,occurred_at:r.get(3)?})).map_err(|e|e.to_string())?;rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn open_cash_session(&self, user_id: i64, opening_fund: Money,opening_counts:&[CashCountLine]) -> Result<(), String> {
        if opening_fund.is_negative() { return Err("El fondo inicial no puede ser negativo".into()); }
        if !opening_counts.is_empty(){if opening_counts.len()!=12{return Err("El desglose de apertura debe incluir las 12 denominaciones".into());}let denominations=cash_denominations();let mut seen=std::collections::HashSet::new();let mut total=Money::ZERO;for line in opening_counts{let Some(canonical)=denominations.iter().find(|d|d.code==line.code)else{return Err("El desglose de apertura contiene una denominación inválida".into());};if !seen.insert(line.code.as_str())||line.label!=canonical.label||line.value!=canonical.value||!(0..=100000).contains(&line.quantity){return Err("El desglose de apertura contiene una denominación o cantidad inválida".into());}total=total+Money::from_cents(canonical.value.cents()*line.quantity as i128);}if total!=opening_fund{return Err("El fondo inicial debe coincidir exactamente con el desglose de billetes y monedas".into());}}
        let mut connection=self.connection.borrow_mut();
        let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;
        let user_exists: bool=tx.query_row("SELECT EXISTS(SELECT 1 FROM app_user WHERE id=?1 AND active=1)",[user_id],|r|r.get(0)).map_err(|e|e.to_string())?;
        if !user_exists { return Err("La cuenta no existe o está inactiva".into()); }
        let already_open: bool=tx.query_row("SELECT EXISTS(SELECT 1 FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN')",[],|r|r.get(0)).map_err(|e|e.to_string())?;
        if already_open { return Err("La caja ya tiene un turno abierto".into()); }
        let opened_at:String=tx.query_row("SELECT datetime('now','localtime')",[],|r|r.get(0)).map_err(|e|e.to_string())?;
        let folio=format!("RUST-OPEN-{}",uuid::Uuid::new_v4().simple());
        tx.execute("INSERT INTO cash_session(folio,terminal_code,opened_by,opened_at,opening_fund,opening_notes,status) VALUES(?1,'CAJA-1',?2,?3,?4,'Apertura desde BienestarPOS Rust','OPEN')",params![folio,user_id,opened_at,money_db(opening_fund)]).map_err(|e|e.to_string())?;
        let session_id=tx.last_insert_rowid();
        tx.execute("INSERT INTO cash_movement(session_id,movement_type,amount,user_id,occurred_at,concept,reference) VALUES(?1,'OPENING',?2,?3,?4,'Fondo inicial',?5)",params![session_id,money_db(opening_fund),user_id,opened_at,folio]).map_err(|e|e.to_string())?;
        let movement_id=tx.last_insert_rowid();
        tx.execute("INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?1,?2,'OPEN','cash_movement',?3,?4,?5)",params![session_id,user_id,movement_id,opened_at,format!("Apertura de caja; fondo={}",money_db(opening_fund))]).map_err(|e|e.to_string())?;
        for line in opening_counts{tx.execute("INSERT INTO cash_opening_count_detail(session_id,denomination_code,denomination_label,denomination_value,quantity,subtotal) VALUES(?1,?2,?3,?4,?5,?6)",params![session_id,line.code,line.label,money_db(line.value),line.quantity,money_db(Money::from_cents(line.value.cents()*line.quantity as i128))]).map_err(|e|e.to_string())?;}
        tx.commit().map_err(|e|e.to_string())
    }

    pub fn has_open_cash_session(&self,user_id:i64)->Result<bool,String>{
        self.connection.borrow().query_row("SELECT EXISTS(SELECT 1 FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN' AND opened_by=?1)",[user_id],|r|r.get(0)).map_err(|e|e.to_string())
    }

    pub fn close_cash_session(&self,user_id:i64,counts:&[CashCountLine],notes:&str)->Result<String,String>{
        if counts.len()!=12{return Err("Captura el arqueo completo por denominación".into());}
        let denominations=cash_denominations();let mut seen=std::collections::HashSet::new();let mut counted_cash=Money::ZERO;
        for line in counts{let Some(canonical)=denominations.iter().find(|d|d.code==line.code)else{return Err("El arqueo contiene una denominación inválida".into());};if !seen.insert(line.code.as_str())||line.label!=canonical.label||line.value!=canonical.value||!(0..=100000).contains(&line.quantity){return Err("El arqueo contiene una denominación o cantidad inválida".into());}counted_cash=counted_cash+Money::from_cents(canonical.value.cents()*line.quantity as i128);}
        let mut connection=self.connection.borrow_mut();
        let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;
        let (session_id,session_folio,opening_fund):(i64,String,String)=tx.query_row("SELECT id,folio,CAST(opening_fund AS TEXT) FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN' AND opened_by=?1",[user_id],|r|Ok((r.get(0)?,r.get(1)?,r.get(2)?))).map_err(|_|"No tienes un turno abierto que puedas cerrar".to_owned())?;
        let movement_count:i64=tx.query_row("SELECT COUNT(*) FROM cash_movement WHERE session_id=?1",[session_id],|r|r.get(0)).map_err(|e|e.to_string())?;
        let expected_text:String=tx.query_row("SELECT CAST(COALESCE(SUM(CASE WHEN movement_type IN ('OPENING','CASH_IN','SALE','CASH_ADJUSTMENT') THEN amount WHEN movement_type IN ('CASH_OUT','REFUND') OR (movement_type='EXPENSE' AND expense_paid_cash=1) THEN -amount ELSE 0 END),0) AS TEXT) FROM cash_movement WHERE session_id=?1",[session_id],|r|r.get(0)).map_err(|e|e.to_string())?;
        let expected=Money::parse(&expected_text).map_err(|e|e.to_string())?;
        let difference=Money::from_cents(counted_cash.cents()-expected.cents());
        let clean_notes=notes.trim();
        if difference.cents()!=0 && clean_notes.len()<3 { return Err("Describe el motivo de la diferencia antes de cerrar".into()); }
        if clean_notes.len()>500 { return Err("Las observaciones no pueden superar 500 caracteres".into()); }
        let closed_at:String=tx.query_row("SELECT datetime('now','localtime')",[],|r|r.get(0)).map_err(|e|e.to_string())?;
        let report_folio=format!("RUST-Z-{}",uuid::Uuid::new_v4().simple());
        let counts_json=counts.iter().map(|line|format!("{{\"codigo\":\"{}\",\"denominacion\":\"{}\",\"valor\":{},\"cantidad\":{},\"subtotal\":{}}}",json_escape(&line.code),json_escape(&line.label),money_db(line.value),line.quantity,money_db(Money::from_cents(line.value.cents()*line.quantity as i128)))).collect::<Vec<_>>().join(",");
        let snapshot=format!("{{\"turno\":\"{}\",\"fondoInicial\":{},\"efectivoEsperado\":{},\"efectivoContado\":{},\"diferencia\":{},\"movimientos\":{},\"denominaciones\":[{}]}}",json_escape(&session_folio),money_db(Money::parse(&opening_fund).map_err(|e|e.to_string())?),money_db(expected),money_db(counted_cash),money_db(difference),movement_count,counts_json);
        tx.execute("INSERT INTO cash_z_report(folio,session_id,user_id,created_at,expected_cash,counted_cash,difference,snapshot_json,closing_notes) VALUES(?1,?2,?3,?4,?5,?6,?7,?8,?9)",params![report_folio,session_id,user_id,closed_at,money_db(expected),money_db(counted_cash),money_db(difference),snapshot,clean_notes]).map_err(|e|e.to_string())?;
        let report_id=tx.last_insert_rowid();
        for line in counts{tx.execute("INSERT INTO cash_count_detail(z_report_id,denomination_code,denomination_label,denomination_value,quantity,subtotal) VALUES(?1,?2,?3,?4,?5,?6)",params![report_id,line.code,line.label,money_db(line.value),line.quantity,money_db(Money::from_cents(line.value.cents()*line.quantity as i128))]).map_err(|e|e.to_string())?;}
        let changed=tx.execute("UPDATE cash_session SET status='CLOSED',closed_by=?1,closed_at=?2,expected_cash=?3,counted_cash=?4,difference=?5,closing_notes=?6 WHERE id=?7 AND status='OPEN'",params![user_id,closed_at,money_db(expected),money_db(counted_cash),money_db(difference),clean_notes,session_id]).map_err(|e|e.to_string())?;
        if changed!=1 { return Err("El turno cambió durante el cierre".into()); }
        tx.execute("INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?1,?2,'CLOSE','cash_z_report',?3,?4,?5)",params![session_id,user_id,report_id,closed_at,format!("Corte Z {report_folio}; esperado={}; contado={}",money_db(expected),money_db(counted_cash))]).map_err(|e|e.to_string())?;
        tx.commit().map_err(|e|e.to_string())?;
        Ok(report_folio)
    }

    pub fn search_products(&self, query: &str) -> Result<Vec<Product>, String> {
        let pattern = format!("%{}%", query.trim());
        let connection = self.connection.borrow();
        let mut stmt = connection.prepare("SELECT id, internal_code, COALESCE(barcode,''), name, category_id, CAST(ROUND(sale_price * 100) AS INTEGER), CAST(stock AS TEXT), CAST(minimum_stock AS TEXT), COALESCE(unit,'pieza'), image_path FROM product WHERE active=1 AND (?1='' OR internal_code LIKE ?2 OR barcode LIKE ?2 OR name LIKE ?2) ORDER BY name LIMIT 450").map_err(|e| e.to_string())?;
        let rows = stmt.query_map(params![query.trim(), pattern], |r| Ok(Product { id:r.get(0)?, code:r.get(1)?, barcode:r.get(2)?, name:r.get(3)?, category_id:r.get(4)?, price_cents:r.get(5)?, stock:r.get(6)?, minimum_stock:r.get(7)?, unit:r.get(8)?, image_path:r.get(9)?, active:true })).map_err(|e| e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e| e.to_string())
    }

    pub fn list_products_admin(&self,query:&str,include_inactive:bool)->Result<Vec<Product>,String>{
        let connection=self.connection.borrow();
        let pattern=format!("%{}%",query.trim());
        let mut statement=connection.prepare("SELECT id,internal_code,COALESCE(barcode,''),name,category_id,CAST(ROUND(sale_price*100) AS INTEGER),CAST(stock AS TEXT),CAST(minimum_stock AS TEXT),COALESCE(unit,'pieza'),image_path,active FROM product WHERE (?1=1 OR active=1) AND (?2='' OR internal_code LIKE ?3 OR barcode LIKE ?3 OR name LIKE ?3) ORDER BY name LIMIT 500").map_err(|e|e.to_string())?;
        let rows=statement.query_map(params![include_inactive,query.trim(),pattern],|r|Ok(Product{id:r.get(0)?,code:r.get(1)?,barcode:r.get(2)?,name:r.get(3)?,category_id:r.get(4)?,price_cents:r.get(5)?,stock:r.get(6)?,minimum_stock:r.get(7)?,unit:r.get(8)?,image_path:r.get(9)?,active:r.get::<_,i64>(10)?==1})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn list_categories(&self,include_inactive:bool)->Result<Vec<CategoryItem>,String>{
        let connection=self.connection.borrow();
        let mut stmt=connection.prepare("SELECT id,name,active FROM category WHERE (?1=1 OR active=1) ORDER BY name").map_err(|e|e.to_string())?;
        let rows=stmt.query_map([include_inactive],|r|Ok(CategoryItem{id:r.get(0)?,name:r.get(1)?,description:String::new(),active:r.get::<_,i64>(2)?==1})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn list_subcategories(&self,category_id:i64,include_inactive:bool)->Result<Vec<SubcategoryItem>,String>{
        let connection=self.connection.borrow();
        let mut stmt=connection.prepare("SELECT id,category_id,name,active FROM subcategory WHERE category_id=?1 AND (?2=1 OR active=1) ORDER BY name").map_err(|e|e.to_string())?;
        let rows=stmt.query_map(params![category_id,include_inactive],|r|Ok(SubcategoryItem{id:r.get(0)?,category_id:r.get(1)?,name:r.get(2)?,description:String::new(),active:r.get::<_,i64>(3)?==1})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn save_category(&self,actor_id:i64,command:&ClassificationWrite)->Result<i64,String>{
        self.require_admin(actor_id)?;
        let name=command.name.trim(); let description=command.description.trim();
        if name.is_empty()||name.len()>100||description.len()>500{return Err("El nombre debe tener entre 1 y 100 caracteres y la descripción hasta 500".into());}
        let connection=self.connection.borrow();
        if let Some(id)=command.id { let changed=connection.execute("UPDATE category SET name=?1,description=?2,updated_at=CURRENT_TIMESTAMP WHERE id=?3 AND active=1",params![name,description,id]).map_err(|e|e.to_string())?; if changed!=1{return Err("La categoría ya no existe o está inactiva".into());} Ok(id) }
        else { connection.execute("INSERT INTO category(name,description,active) VALUES(?1,?2,1)",params![name,description]).map_err(|e|e.to_string())?; Ok(connection.last_insert_rowid()) }
    }

    pub fn save_subcategory(&self,actor_id:i64,command:&ClassificationWrite)->Result<i64,String>{
        self.require_admin(actor_id)?;
        let id=command.category_id.ok_or_else(||"Selecciona la categoría de la subcategoría".to_owned())?;
        let name=command.name.trim(); let description=command.description.trim();
        if name.is_empty()||name.len()>100||description.len()>500{return Err("El nombre debe tener entre 1 y 100 caracteres y la descripción hasta 500".into());}
        let connection=self.connection.borrow();
        let parent_active:bool=connection.query_row("SELECT EXISTS(SELECT 1 FROM category WHERE id=?1 AND active=1)",[id],|r|r.get(0)).map_err(|e|e.to_string())?;
        if !parent_active{return Err("La categoría no existe o está inactiva".into());}
        if let Some(subcategory_id)=command.id { let changed=connection.execute("UPDATE subcategory SET category_id=?1,name=?2,description=?3,updated_at=CURRENT_TIMESTAMP WHERE id=?4 AND active=1",params![id,name,description,subcategory_id]).map_err(|e|e.to_string())?; if changed!=1{return Err("La subcategoría ya no existe o está inactiva".into());} Ok(subcategory_id) }
        else { connection.execute("INSERT INTO subcategory(category_id,name,description,active) VALUES(?1,?2,?3,1)",params![id,name,description]).map_err(|e|e.to_string())?; Ok(connection.last_insert_rowid()) }
    }

    pub fn set_classification_active(&self,actor_id:i64,kind:&str,id:i64,active:bool)->Result<(),String>{
        self.require_admin(actor_id)?;
        if kind=="category" && !active {
            let mut connection=self.connection.borrow_mut();
            let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;
            let changed=tx.execute("UPDATE category SET active=0,updated_at=CURRENT_TIMESTAMP WHERE id=?1 AND active=1",[id]).map_err(|e|e.to_string())?;
            if changed!=1{return Err("La categoría ya no existe o está inactiva".into());}
            tx.execute("UPDATE subcategory SET active=0,updated_at=CURRENT_TIMESTAMP WHERE category_id=?1",[id]).map_err(|e|e.to_string())?;
            tx.execute("UPDATE product SET active=0,updated_at=CURRENT_TIMESTAMP WHERE category_id=?1",[id]).map_err(|e|e.to_string())?;
            tx.commit().map_err(|e|e.to_string())?; return Ok(());
        }
        if !["category","subcategory"].contains(&kind){return Err("Tipo de clasificación inválido".into());}
        let changed=self.connection.borrow().execute(&format!("UPDATE {kind} SET active=?1,updated_at=CURRENT_TIMESTAMP WHERE id=?2 AND active=?3"),params![active as i64,id,(!active) as i64]).map_err(|e|e.to_string())?;
        if changed!=1{return Err("El registro ya no existe o ya tiene ese estado".into());} Ok(())
    }

    fn require_admin(&self,actor_id:i64)->Result<(),String>{
        let role:String=self.connection.borrow().query_row("SELECT role FROM app_user WHERE id=?1 AND active=1",[actor_id],|r|r.get(0)).map_err(|_|"La cuenta no existe o está inactiva".to_owned())?;
        if role!="ADMIN"{return Err("Solo ADMIN puede administrar categorías y subcategorías".into());} Ok(())
    }

    pub fn product_detail(&self,product_id:i64)->Result<Option<ProductDetail>,String>{
        self.connection.borrow().query_row("SELECT id,internal_code,COALESCE(barcode,''),name,description,category_id,subcategory_id,CAST(purchase_price AS TEXT),CAST(sale_price AS TEXT),CAST(minimum_stock AS TEXT),unit,image_path FROM product WHERE id=?1",[product_id],|r|Ok(ProductDetail{id:r.get(0)?,code:r.get(1)?,barcode:r.get(2)?,name:r.get(3)?,description:r.get(4)?,category_id:r.get(5)?,subcategory_id:r.get(6)?,purchase_price:r.get(7)?,sale_price:r.get(8)?,minimum_stock:r.get(9)?,unit:r.get(10)?,image_path:r.get(11)?})).optional().map_err(|e|e.to_string())
    }

    pub fn save_product(&self,actor_id:i64,command:&ProductWrite)->Result<i64,String>{
        let code=command.code.trim();let name=command.name.trim();let unit=command.unit.trim();let barcode=command.barcode.trim();let description=command.description.trim();
        if code.is_empty()||code.len()>50{return Err("El código debe tener entre 1 y 50 caracteres".into());}
        if name.is_empty()||name.len()>160{return Err("El nombre debe tener entre 1 y 160 caracteres".into());}
        if unit.is_empty()||unit.len()>30{return Err("La unidad debe tener entre 1 y 30 caracteres".into());}
        if barcode.len()>80||description.len()>1000{return Err("El código de barras o la descripción superan su longitud permitida".into());}
        if command.purchase_price.is_negative()||!command.sale_price.is_positive()||command.minimum_stock.units()<0{return Err("Los precios o el mínimo de stock no son válidos".into());}
        let connection=self.connection.borrow();
        let role:String=connection.query_row("SELECT role FROM app_user WHERE id=?1 AND active=1",[actor_id],|r|r.get(0)).map_err(|_|"La cuenta no existe o está inactiva".to_owned())?;
        if role!="ADMIN"{return Err("Solo ADMIN puede administrar el catálogo".into());}
        let category_active:bool=connection.query_row("SELECT EXISTS(SELECT 1 FROM category WHERE id=?1 AND active=1)",[command.category_id],|r|r.get(0)).map_err(|e|e.to_string())?;
        if !category_active{return Err("La categoría seleccionada no existe o está inactiva".into());}
        if let Some(subcategory_id)=command.subcategory_id{
            let valid:bool=connection.query_row("SELECT EXISTS(SELECT 1 FROM subcategory WHERE id=?1 AND category_id=?2 AND active=1)",params![subcategory_id,command.category_id],|r|r.get(0)).map_err(|e|e.to_string())?;
            if !valid{return Err("La subcategoría no pertenece a la categoría seleccionada".into());}
        }
        let barcode:Option<&str>=if barcode.is_empty(){None}else{Some(barcode)};
        match command.id {
            Some(id)=>{
                let changed=connection.execute("UPDATE product SET internal_code=?1,barcode=?2,name=?3,description=?4,category_id=?5,subcategory_id=?6,purchase_price=?7,sale_price=?8,minimum_stock=?9,unit=?10,image_path=?11,updated_at=CURRENT_TIMESTAMP WHERE id=?12 AND active=1",params![code,barcode,name,description,command.category_id,command.subcategory_id,money_db(command.purchase_price),money_db(command.sale_price),quantity_db(command.minimum_stock),unit,command.image_path,id]).map_err(|e|format!("No se pudo actualizar el producto: {e}"))?;
                if changed!=1{return Err("El producto no existe o está inactivo".into());}Ok(id)
            }
            None=>{
                connection.execute("INSERT INTO product(internal_code,barcode,name,description,category_id,subcategory_id,purchase_price,sale_price,stock,minimum_stock,unit,image_path,active) VALUES(?1,?2,?3,?4,?5,?6,?7,?8,0,?9,?10,?11,1)",params![code,barcode,name,description,command.category_id,command.subcategory_id,money_db(command.purchase_price),money_db(command.sale_price),quantity_db(command.minimum_stock),unit,command.image_path]).map_err(|e|format!("No se pudo crear el producto: {e}"))?;
                Ok(connection.last_insert_rowid())
            }
        }
    }

    pub fn set_product_active(&self,actor_id:i64,product_id:i64,active:bool)->Result<(),String>{
        let connection=self.connection.borrow();
        let role:String=connection.query_row("SELECT role FROM app_user WHERE id=?1 AND active=1",[actor_id],|r|r.get(0)).map_err(|_|"La cuenta no existe o está inactiva".to_owned())?;
        if role!="ADMIN"{return Err("Solo ADMIN puede administrar el catálogo".into());}
        let changed=connection.execute("UPDATE product SET active=?1,updated_at=CURRENT_TIMESTAMP WHERE id=?2 AND active<>?1",params![active,product_id]).map_err(|e|e.to_string())?;
        if changed==1{Ok(())}else{Err("No se encontró el producto o ya tiene ese estado".into())}
    }

    pub fn dashboard_summary(&self)->Result<DashboardSummary,String>{
        let connection=self.connection.borrow();
        let (sales,count):(i64,i64)=connection.query_row("SELECT CAST(ROUND(COALESCE(SUM(total),0)*100) AS INTEGER),COUNT(*) FROM sale WHERE status='COMPLETED' AND date(sold_at)=date('now','localtime')",[],|r|Ok((r.get(0)?,r.get(1)?))).map_err(|e|e.to_string())?;
        let (active,low,out):(i64,i64,i64)=connection.query_row("SELECT SUM(CASE WHEN active=1 THEN 1 ELSE 0 END),SUM(CASE WHEN active=1 AND stock>0 AND stock<=minimum_stock THEN 1 ELSE 0 END),SUM(CASE WHEN active=1 AND stock=0 THEN 1 ELSE 0 END) FROM product",[],|r|Ok((r.get::<_,Option<i64>>(0)?.unwrap_or(0),r.get::<_,Option<i64>>(1)?.unwrap_or(0),r.get::<_,Option<i64>>(2)?.unwrap_or(0)))).map_err(|e|e.to_string())?;
        Ok(DashboardSummary{daily_sales_cents:sales,daily_sales_count:count,active_products:active,low_stock:low,out_of_stock:out})
    }

    fn list_sales_filtered(&self,user_id:Option<i64>,from:Option<&str>,to:Option<&str>,limit:i64)->Result<Vec<SaleHistoryItem>,String>{
        let connection=self.connection.borrow();
        let mut statement=connection.prepare("SELECT s.id,s.folio,s.sold_at,s.cashier_name_snapshot,CAST(ROUND(s.total*100) AS INTEGER),COALESCE(p.payment_method,'UNKNOWN'),COUNT(l.id) FROM sale s LEFT JOIN sale_payment p ON p.sale_id=s.id LEFT JOIN sale_line l ON l.sale_id=s.id WHERE s.status='COMPLETED' AND (?1 IS NULL OR s.cashier_user_id=?1) AND (?2 IS NULL OR date(s.sold_at)>=date(?2)) AND (?3 IS NULL OR date(s.sold_at)<=date(?3)) GROUP BY s.id ORDER BY s.id DESC LIMIT ?4").map_err(|e|e.to_string())?;
        let rows=statement.query_map(params![user_id,from,to,limit.clamp(1,500)],|r|Ok(SaleHistoryItem{id:r.get(0)?,folio:r.get(1)?,sold_at:r.get(2)?,cashier:r.get(3)?,total_cents:r.get(4)?,payment_method:r.get(5)?,item_count:r.get(6)?})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn sales_period(&self,actor_id:i64,from:Option<&str>,to:Option<&str>,limit:i64)->Result<Vec<SaleHistoryItem>,String>{
        let role=self.require_returns_user(actor_id)?;let(from,to)=validated_period(from,to)?;
        self.list_sales_filtered(if role=="CAJERO"{Some(actor_id)}else{None},from.as_deref(),to.as_deref(),limit)
    }

    pub fn sales_by_payment(&self,actor_id:i64,from:Option<&str>,to:Option<&str>)->Result<Vec<SalesPaymentSummaryItem>,String>{
        let role=self.require_returns_user(actor_id)?;let(from,to)=validated_period(from,to)?;let connection=self.connection.borrow();
        let sql="WITH filtered AS (SELECT s.id,s.total,p.payment_method FROM sale s JOIN sale_payment p ON p.sale_id=s.id WHERE s.status='COMPLETED' AND (?1 IS NULL OR s.cashier_user_id=?1) AND (?2 IS NULL OR date(s.sold_at)>=date(?2)) AND (?3 IS NULL OR date(s.sold_at)<=date(?3))) SELECT f.payment_method,COUNT(*),CAST(ROUND(SUM(f.total)*100) AS INTEGER),CAST(COALESCE((SELECT SUM(l.quantity) FROM sale_line l WHERE l.sale_id IN (SELECT f2.id FROM filtered f2 WHERE f2.payment_method=f.payment_method)),0) AS TEXT) FROM filtered f GROUP BY f.payment_method ORDER BY SUM(f.total) DESC,f.payment_method";
        let mut stmt=connection.prepare(sql).map_err(|e|e.to_string())?;let rows=stmt.query_map(params![if role=="CAJERO"{Some(actor_id)}else{None},from,to],|r|Ok((r.get::<_,String>(0)?,r.get::<_,i64>(1)?,r.get::<_,i64>(2)?,r.get::<_,String>(3)?))).map_err(|e|e.to_string())?;let raw=rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())?;let grand:i64=raw.iter().map(|r|r.2).sum();
        Ok(raw.into_iter().map(|(payment_method,sales_count,total_cents,units)|SalesPaymentSummaryItem{payment_method,sales_count,total_cents,units,average_cents:(total_cents+sales_count/2)/sales_count,share_basis_points:if grand==0{0}else{((total_cents as i128*10_000+grand as i128/2)/grand as i128) as i64}}).collect())
    }

    pub fn sales_by_day(&self,actor_id:i64,from:Option<&str>,to:Option<&str>)->Result<Vec<DailySalesSummaryItem>,String>{
        let role=self.require_returns_user(actor_id)?;let(from,to)=validated_period(from,to)?;let connection=self.connection.borrow();
        let sql="WITH filtered AS (SELECT s.id,date(s.sold_at) AS day,s.total FROM sale s JOIN sale_payment p ON p.sale_id=s.id WHERE s.status='COMPLETED' AND (?1 IS NULL OR s.cashier_user_id=?1) AND (?2 IS NULL OR date(s.sold_at)>=date(?2)) AND (?3 IS NULL OR date(s.sold_at)<=date(?3))) SELECT f.day,COUNT(*),CAST(ROUND(SUM(f.total)*100) AS INTEGER),CAST(COALESCE((SELECT SUM(l.quantity) FROM sale_line l WHERE l.sale_id IN (SELECT f2.id FROM filtered f2 WHERE f2.day=f.day)),0) AS TEXT) FROM filtered f GROUP BY f.day ORDER BY f.day";
        let mut stmt=connection.prepare(sql).map_err(|e|e.to_string())?;let rows=stmt.query_map(params![if role=="CAJERO"{Some(actor_id)}else{None},from,to],|r|Ok((r.get::<_,String>(0)?,r.get::<_,i64>(1)?,r.get::<_,i64>(2)?,r.get::<_,String>(3)?))).map_err(|e|e.to_string())?;
        rows.map(|r|{let(date,sales_count,total_cents,units)=r?;Ok(DailySalesSummaryItem{date,sales_count,total_cents,units,average_cents:(total_cents+sales_count/2)/sales_count})}).collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn export_ticket_html(&self,sale_id:i64)->Result<PathBuf,String>{
        let connection=self.connection.borrow();
        let (folio,sold_at,cashier,subtotal,discount,total,method,received,change,cash,card,transfer,reference):(String,String,String,String,String,String,String,String,String,String,String,String,String)=connection.query_row(
            "SELECT s.folio,s.sold_at,s.cashier_name_snapshot,CAST(s.subtotal AS TEXT),CAST(s.discount_total AS TEXT),CAST(s.total AS TEXT),p.payment_method,CAST(p.amount_received AS TEXT),CAST(p.change_amount AS TEXT),CAST(p.cash_amount AS TEXT),CAST(p.card_amount AS TEXT),CAST(p.transfer_amount AS TEXT),COALESCE(p.card_reference,'') FROM sale s JOIN sale_payment p ON p.sale_id=s.id WHERE s.id=?1 AND s.status='COMPLETED'",[sale_id],|r|Ok((r.get(0)?,r.get(1)?,r.get(2)?,r.get(3)?,r.get(4)?,r.get(5)?,r.get(6)?,r.get(7)?,r.get(8)?,r.get(9)?,r.get(10)?,r.get(11)?,r.get(12)?))).map_err(|e|e.to_string())?;
        let mut stmt=connection.prepare("SELECT product_code,product_name,CAST(quantity AS TEXT),CAST(unit_price AS TEXT),CAST(discount_percent AS TEXT),CAST(discount_amount AS TEXT),CAST(total AS TEXT) FROM sale_line WHERE sale_id=?1 ORDER BY id").map_err(|e|e.to_string())?;
        let lines=stmt.query_map([sale_id],|r|Ok((r.get::<_,String>(0)?,r.get::<_,String>(1)?,r.get::<_,String>(2)?,r.get::<_,String>(3)?,r.get::<_,String>(4)?,r.get::<_,String>(5)?,r.get::<_,String>(6)?))).map_err(|e|e.to_string())?.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())?;
        drop(stmt);
        let settings={let mut values=std::collections::HashMap::new();let mut q=connection.prepare("SELECT setting_key,setting_value FROM app_setting WHERE setting_key LIKE 'business_%' OR setting_key LIKE 'ticket_%'").map_err(|e|e.to_string())?;let rows=q.query_map([],|r|Ok((r.get::<_,String>(0)?,r.get::<_,String>(1)?))).map_err(|e|e.to_string())?;for row in rows{let(key,value)=row.map_err(|e|e.to_string())?;values.insert(key,value);}values};
        drop(connection);
        let esc=|s:&str|s.replace('&',"&amp;").replace('<',"&lt;").replace('>',"&gt;").replace('"',"&quot;").replace('\'',"&#39;");
        let setting=|key:&str,default:&'static str|settings.get(key).map(String::as_str).unwrap_or(default);
        let enabled=|key:&str|setting(key,"true")!="false";
        let money=|s:&str|{let cents=Money::parse(s).map(|m|m.cents()).unwrap_or(0);format!("${}.{:02}",cents/100,(cents%100).abs())};
        let show_products=enabled("ticket_show_products");let show_discounts=enabled("ticket_show_discounts");
        let mut rows=String::new();for(code,name,qty,price,discount_pct,discount_amount,line_total)in lines{let mut detail=if show_products{format!("{} × {}",esc(&qty),money(&esc(&price)))}else{String::new()};if show_discounts&&Money::parse(&discount_amount).is_ok_and(|m|m.cents()>0){if !detail.is_empty(){detail.push_str(" · ");}detail.push_str(&format!("descuento {}% ({})",esc(&discount_pct),money(&esc(&discount_amount))));}rows.push_str(&format!("<tr><td><b>{}</b> · {}{}</td><td>{}</td></tr>",esc(&code),esc(&name),if detail.is_empty(){String::new()}else{format!("<small>{detail}</small>")},money(&esc(&line_total))));}
        let pay_label=match method.as_str(){"CASH"=>"Efectivo","CARD"=>"Tarjeta","TRANSFER"=>"Transferencia","MIXED"=>"Mixto",_=>"Pago"};
        let paper=setting("ticket_paper_format","80mm");let (page,width)=match paper{"58mm"=>("58mm auto","50mm"),"Letter"=>("letter","190mm"),_ =>("80mm auto","72mm")};
        let mut meta=String::new();if enabled("ticket_show_folio"){meta.push_str(&format!("<div>Folio: {}</div>",esc(&folio)));}if enabled("ticket_show_date_time"){meta.push_str(&format!("<div>{}</div>",esc(&sold_at)));}if enabled("ticket_show_cashier"){meta.push_str(&format!("<div>Cajero: {}</div>",esc(&cashier)));}
        let mut branding=String::new();for (key,label) in [("business_address",""),("business_phone","Tel. "),("business_email",""),("business_tax_id","RFC: ")]{let value=setting(key,"");if !value.is_empty(){branding.push_str(&format!("<div>{}{}</div>",label,esc(value)));}}
        let data_root=std::env::var_os("BIENESTARPOS_DATA").map(PathBuf::from).unwrap_or_else(||PathBuf::from("data"));
        let logo=business_logo_data_uri(setting("business_logo_path",""),&data_root);
        let logo_html=if logo.is_empty(){"<span class=\"logo\">B</span>".to_owned()}else{format!("<img class=\"logo-image\" src=\"{logo}\" alt=\"Logotipo\">")};
        let discount_row=if show_discounts{format!("<div class=\"row\"><span>Descuentos</span><span>−{}</span></div>",money(&esc(&discount)))}else{String::new()};
        let thank=setting("ticket_message","¡Gracias por tu compra!");
        let html=format!("<!doctype html><html lang=\"es\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>Ticket {}</title><style>@page{{size:{};margin:5mm}}body{{font:13px/1.4 Arial,sans-serif;color:#17243a;width:{};margin:0 auto}}header,footer{{text-align:center}}header{{border-bottom:1px dashed #888;padding-bottom:8px}}.logo{{display:inline-grid;place-items:center;width:36px;height:36px;border-radius:10px;background:#2563eb;color:white;font-weight:bold;font-size:22px}}.logo-image{{width:48px;height:48px;object-fit:contain}}table{{width:100%;border-collapse:collapse}}td{{padding:6px 0;border-bottom:1px dotted #bbb;vertical-align:top}}td:last-child{{text-align:right;white-space:nowrap}}small{{display:block;color:#64748b}}.total{{font-size:18px;font-weight:bold;border-top:1px dashed #888;padding-top:8px}}.row{{display:flex;justify-content:space-between}}@media screen{{body{{padding:16px}}button{{margin-bottom:12px}}}}@media print{{button{{display:none}}}}</style></head><body><button onclick=\"window.print()\">Imprimir</button><header>{}<h2>{}</h2>{}<b>Ticket</b>{}</header><table>{}</table><section><div class=\"row\"><span>Subtotal</span><span>{}</span></div>{}<div class=\"row total\"><span>TOTAL</span><span>{}</span></div><h3>Pago · {}</h3><div class=\"row\"><span>Efectivo</span><span>{}</span></div><div class=\"row\"><span>Tarjeta</span><span>{}</span></div><div class=\"row\"><span>Transferencia</span><span>{}</span></div><div class=\"row\"><span>Recibido</span><span>{}</span></div><div class=\"row\"><span>Cambio</span><span>{}</span></div>{}</section><footer><p>{}</p></footer></body></html>",esc(&folio),page,width,logo_html,esc(setting("business_name","BIENESTARPOS")),branding,meta,rows,money(&esc(&subtotal)),discount_row,money(&esc(&total)),pay_label,money(&esc(&cash)),money(&esc(&card)),money(&esc(&transfer)),money(&esc(&received)),money(&esc(&change)),if reference.is_empty(){String::new()}else{format!("<div>Referencia: {}</div>",esc(&reference))},esc(thank));
        let safe=folio.chars().map(|c|if c.is_ascii_alphanumeric()||c=='-'||c=='_'{c}else{'_'}).collect::<String>();let dir=PathBuf::from("data/tickets");std::fs::create_dir_all(&dir).map_err(|e|e.to_string())?;let path=dir.join(format!("{safe}.html"));std::fs::write(&path,html).map_err(|e|e.to_string())?;Ok(path)
    }

    pub fn export_sales_csv(&self,actor_id:i64,from:Option<&str>,to:Option<&str>)->Result<PathBuf,String>{
        let sales=self.sales_period(actor_id,from,to,500)?;
        let mut csv=String::from("\u{feff}Folio,Fecha,Cajero,Artículos,Método de pago,Total (MXN)\r\n");
        for sale in sales{let method=match sale.payment_method.as_str(){"CASH"=>"Efectivo","CARD"=>"Tarjeta","TRANSFER"=>"Transferencia","MIXED"=>"Mixto",_=>sale.payment_method.as_str()};csv.push_str(&format!("{},{},{},{},{},{}\r\n",csv_cell(&sale.folio),csv_cell(&sale.sold_at),csv_cell(&sale.cashier),sale.item_count,csv_cell(method),format!("{}.{:02}",sale.total_cents/100,(sale.total_cents%100).abs())));}
        let dir=PathBuf::from("data/reports");std::fs::create_dir_all(&dir).map_err(|e|e.to_string())?;let stamp=std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map_err(|e|e.to_string())?.as_nanos();let path=dir.join(format!("ventas_{stamp}.csv"));std::fs::write(&path,csv.as_bytes()).map_err(|e|e.to_string())?;Ok(path)
    }

    pub fn returnable_sale_lines(&self,actor_id:i64,sale_id:i64)->Result<Vec<ReturnableSaleLine>,String>{
        let role=self.require_returns_user(actor_id)?;let connection=self.connection.borrow();
        if role=="CAJERO"{let owner:i64=connection.query_row("SELECT cashier_user_id FROM sale WHERE id=?1 AND status='COMPLETED'",[sale_id],|r|r.get(0)).map_err(|_|"La venta no existe o no está completada".to_owned())?;if owner!=actor_id{return Err("El cajero solo puede consultar devoluciones de sus propias ventas".into());}}
        let mut stmt=connection.prepare("SELECT l.id,l.product_id,l.product_code,l.product_name,CAST(l.quantity AS TEXT),CAST(COALESCE(SUM(rl.quantity),0) AS TEXT),CAST(l.unit_price AS TEXT),CAST(l.discount_percent AS TEXT),CAST(l.total-COALESCE(SUM(rl.refund_amount),0) AS TEXT) FROM sale_line l JOIN sale s ON s.id=l.sale_id LEFT JOIN sale_return_line rl ON rl.sale_line_id=l.id WHERE l.sale_id=?1 AND s.status='COMPLETED' GROUP BY l.id ORDER BY l.id").map_err(|e|e.to_string())?;
        let rows=stmt.query_map([sale_id],|r|{let sold:String=r.get(4)?;let returned:String=r.get(5)?;let returnable=(Quantity::parse(&sold).map_err(|e|rusqlite::Error::FromSqlConversionFailure(4,rusqlite::types::Type::Text,Box::new(e)))?.units()-Quantity::parse(&returned).map_err(|e|rusqlite::Error::FromSqlConversionFailure(5,rusqlite::types::Type::Text,Box::new(e)))?.units()).max(0);let remaining:String=r.get(8)?;let cents=Money::parse(&remaining).map(|v|v.cents() as i64).map_err(|e|rusqlite::Error::FromSqlConversionFailure(8,rusqlite::types::Type::Text,Box::new(e)))?;Ok(ReturnableSaleLine{sale_line_id:r.get(0)?,code:r.get(2)?,name:r.get(3)?,sold_quantity:sold,returned_quantity:returned,returnable_quantity:Quantity::from_ten_thousandths(returnable).to_string(),unit_price:r.get(6)?,discount_percent:r.get(7)?,remaining_refund_cents:cents})}).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn export_return_html(&self,actor_id:i64,return_id:i64)->Result<PathBuf,String>{
        let role=self.require_returns_user(actor_id)?;let connection=self.connection.borrow();
        let (folio,sale_folio,returned_at,cashier,reason,total,method,sale_owner,return_user):(String,String,String,String,String,String,String,i64,i64)=connection.query_row("SELECT r.folio,s.folio,r.returned_at,u.display_name,r.reason,CAST(r.total_refund AS TEXT),COALESCE(r.refund_method,'UNKNOWN'),s.cashier_user_id,r.user_id FROM sale_return r JOIN sale s ON s.id=r.sale_id JOIN app_user u ON u.id=r.user_id WHERE r.id=?1",[return_id],|r|Ok((r.get(0)?,r.get(1)?,r.get(2)?,r.get(3)?,r.get(4)?,r.get(5)?,r.get(6)?,r.get(7)?,r.get(8)?))).map_err(|_|"La devolución no existe".to_owned())?;
        if role=="CAJERO"&&sale_owner!=actor_id&&return_user!=actor_id{return Err("El cajero solo puede exportar comprobantes de sus propias ventas o devoluciones".into());}
        let mut stmt=connection.prepare("SELECT l.product_code,l.product_name,CAST(rl.quantity AS TEXT),rl.disposition,CAST(rl.refund_amount AS TEXT) FROM sale_return_line rl JOIN sale_line l ON l.id=rl.sale_line_id WHERE rl.return_id=?1 ORDER BY rl.id").map_err(|e|e.to_string())?;
        let lines=stmt.query_map([return_id],|r|Ok((r.get::<_,String>(0)?,r.get::<_,String>(1)?,r.get::<_,String>(2)?,r.get::<_,String>(3)?,r.get::<_,String>(4)?))).map_err(|e|e.to_string())?.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())?;drop(stmt);
        let mut settings=std::collections::HashMap::new();let mut q=connection.prepare("SELECT setting_key,setting_value FROM app_setting WHERE setting_key LIKE 'business_%'").map_err(|e|e.to_string())?;let settings_rows=q.query_map([],|r|Ok((r.get::<_,String>(0)?,r.get::<_,String>(1)?))).map_err(|e|e.to_string())?;for row in settings_rows{let(k,v)=row.map_err(|e|e.to_string())?;settings.insert(k,v);}drop(q);drop(connection);
        let get=|k:&str,d:&'static str|settings.get(k).map(String::as_str).unwrap_or(d);let esc=|s:&str|s.replace('&',"&amp;").replace('<',"&lt;").replace('>',"&gt;").replace('"',"&quot;").replace('\'',"&#39;");let money=|s:&str|{let cents=Money::parse(s).map(|m|m.cents()).unwrap_or(0);format!("${}.{:02}",cents/100,(cents%100).abs())};
        let mut rows=String::new();for(code,name,quantity,disposition,refund)in lines{let disposition=if disposition=="RESTOCK"{"Reintegrado a inventario"}else{"No reintegrado"};rows.push_str(&format!("<tr><td><b>{}</b> · {}<small>Cantidad: {} · {}</small></td><td>{}</td></tr>",esc(&code),esc(&name),esc(&quantity),disposition,money(&esc(&refund))));}
        let method=match method.as_str(){"CASH"=>"Efectivo","CARD"=>"Tarjeta","TRANSFER"=>"Transferencia",_=>"No especificado"};let logo_root=std::env::var_os("BIENESTARPOS_DATA").map(PathBuf::from).unwrap_or_else(||PathBuf::from("data"));let logo=business_logo_data_uri(get("business_logo_path",""),&logo_root);let logo_html=if logo.is_empty(){"<span class=\"logo\">B</span>".to_owned()}else{format!("<img class=\"logo-image\" src=\"{logo}\" alt=\"Logotipo\">")};
        let mut brand=String::new();for(k,label)in[("business_address",""),("business_phone","Tel. "),("business_email",""),("business_tax_id","RFC: ")]{let value=get(k,"");if !value.is_empty(){brand.push_str(&format!("<div>{}{}</div>",label,esc(value)));}}
        let html=format!("<!doctype html><html lang=\"es\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>Devolución {}</title><style>@page{{size:80mm auto;margin:5mm}}body{{font:13px/1.4 Arial,sans-serif;color:#17243a;width:72mm;margin:0 auto}}header,footer{{text-align:center}}header{{border-bottom:1px dashed #888;padding-bottom:8px}}.logo{{display:inline-grid;place-items:center;width:36px;height:36px;border-radius:10px;background:#2563eb;color:white;font-weight:bold;font-size:22px}}.logo-image{{width:48px;height:48px;object-fit:contain}}table{{width:100%;border-collapse:collapse}}td{{padding:6px 0;border-bottom:1px dotted #bbb;vertical-align:top}}td:last-child{{text-align:right;white-space:nowrap}}small{{display:block;color:#64748b}}.total{{font-size:18px;font-weight:bold;border-top:1px dashed #888;padding-top:8px}}@media screen{{body{{padding:16px}}button{{margin-bottom:12px}}}}@media print{{button{{display:none}}}}</style></head><body><button onclick=\"window.print()\">Imprimir</button><header>{}<h2>{}</h2>{}<b>Comprobante de devolución</b><div>Folio: {}</div><div>{}</div><div>Atendió: {}</div></header><p>Venta original: {}</p><p>Motivo: {}</p><table>{}</table><div class=\"total\">Reembolso · {} · {}</div><footer><p>{}</p></footer></body></html>",esc(&folio),logo_html,esc(get("business_name","BIENESTARPOS")),brand,esc(&folio),esc(&returned_at),esc(&cashier),esc(&sale_folio),esc(&reason),rows,money(&esc(&total)),method,esc(get("ticket_message","Conserva este comprobante para tus registros.")));
        let safe=folio.chars().map(|c|if c.is_ascii_alphanumeric()||c=='-'||c=='_'{c}else{'_'}).collect::<String>();let dir=PathBuf::from("data/tickets/returns");std::fs::create_dir_all(&dir).map_err(|e|e.to_string())?;let path=dir.join(format!("{safe}.html"));std::fs::write(&path,html).map_err(|e|e.to_string())?;Ok(path)
    }

    pub fn process_return(&self,actor_id:i64,sale_id:i64,reason:&str,refund_method:&str,lines:&[ReturnLineWrite])->Result<String,String>{
        let reason=reason.trim();if reason.len()<3||reason.len()>500{return Err("El motivo debe tener entre 3 y 500 caracteres".into());}if lines.is_empty(){return Err("Agrega al menos un producto a la devolución".into());}if !["CASH","CARD","TRANSFER"].contains(&refund_method){return Err("Selecciona un método de reembolso válido".into());}
        let mut connection=self.connection.borrow_mut();let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;
        let role:String=tx.query_row("SELECT role FROM app_user WHERE id=?1 AND active=1",[actor_id],|r|r.get(0)).map_err(|_|"La cuenta no existe o está inactiva".to_owned())?;if !["ADMIN","ENCARGADO","CAJERO"].contains(&role.as_str()){return Err("El rol no puede registrar devoluciones".into());}
        let owner:i64=tx.query_row("SELECT cashier_user_id FROM sale WHERE id=?1 AND status='COMPLETED'",[sale_id],|r|r.get(0)).map_err(|_|"La venta no existe o no está completada".to_owned())?;if role=="CAJERO"&&owner!=actor_id{return Err("El cajero solo puede devolver sus propias ventas".into());}
        let mut prepared=Vec::new();let mut seen=std::collections::HashSet::new();let mut total=Money::ZERO;
        for line in lines{
            if line.sale_line_id<=0||!line.quantity.is_positive()||!seen.insert(line.sale_line_id){return Err("Hay productos repetidos o cantidades inválidas".into());}
            let(code,name,product_id,sold,price,discount,line_total,returned,refund_so_far):(String,String,i64,String,String,String,String,String,String)=tx.query_row("SELECT product_code,product_name,product_id,CAST(quantity AS TEXT),CAST(unit_price AS TEXT),CAST(discount_percent AS TEXT),CAST(total AS TEXT),CAST(COALESCE((SELECT SUM(quantity) FROM sale_return_line WHERE sale_line_id=sale_line.id),0) AS TEXT),CAST(COALESCE((SELECT SUM(refund_amount) FROM sale_return_line WHERE sale_line_id=sale_line.id),0) AS TEXT) FROM sale_line WHERE id=?1 AND sale_id=?2",params![line.sale_line_id,sale_id],|r|Ok((r.get(0)?,r.get(1)?,r.get(2)?,r.get(3)?,r.get(4)?,r.get(5)?,r.get(6)?,r.get(7)?,r.get(8)?))).map_err(|_|"Uno de los productos no pertenece a la venta".to_owned())?;
            let sold=Quantity::parse(&sold).map_err(|e|e.to_string())?;let returned=Quantity::parse(&returned).map_err(|e|e.to_string())?;let remaining=Quantity::from_ten_thousandths(sold.units()-returned.units());if line.quantity.units()>remaining.units(){return Err(format!("La cantidad supera el saldo por devolver de {name}"));}
            let price=Money::parse(&price).map_err(|e|e.to_string())?;let discount=bienestar_pos_engine::DiscountPercent::parse(&discount).map_err(|e|e.to_string())?;let line_total=Money::parse(&line_total).map_err(|e|e.to_string())?;let refund_so_far=Money::parse(&refund_so_far).map_err(|e|e.to_string())?;let remaining_refund=line_total-refund_so_far;
            let refund=if line.quantity.units()==remaining.units(){remaining_refund}else{let numerator=price.cents()*line.quantity.units()*(10_000-discount.bps());let raw=round_half_up_nonnegative(numerator,100_000_000);Money::from_cents(raw.min(remaining_refund.cents()))};
            total=total+refund;prepared.push((line.clone(),product_id,code,name,price,discount,refund));
        }
        if refund_method=="CASH"&&total.is_positive(){
            let session_id:i64=tx.query_row("SELECT id FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN'",[],|r|r.get(0)).map_err(|_|"Abre la caja antes de reembolsar en efectivo".to_owned())?;
            let available_text:String=tx.query_row("SELECT CAST(COALESCE(SUM(CASE WHEN movement_type IN ('OPENING','CASH_IN','SALE','CASH_ADJUSTMENT') THEN amount WHEN movement_type IN ('CASH_OUT','REFUND') OR (movement_type='EXPENSE' AND expense_paid_cash=1) THEN -amount ELSE 0 END),0) AS TEXT) FROM cash_movement WHERE session_id=?1",[session_id],|r|r.get(0)).map_err(|e|e.to_string())?;
            if total.cents()>Money::parse(&available_text).map_err(|e|e.to_string())?.cents(){return Err("El reembolso supera el efectivo disponible en caja".into());}
        }
        let at:String=tx.query_row("SELECT datetime('now','localtime')",[],|r|r.get(0)).map_err(|e|e.to_string())?;let folio=format!("RUST-DEV-{}",uuid::Uuid::new_v4().simple());
        tx.execute("INSERT INTO sale_return(folio,sale_id,returned_at,user_id,reason,total_refund,refund_method) VALUES(?1,?2,?3,?4,?5,?6,?7)",params![folio,sale_id,at,actor_id,reason,money_db(total),refund_method]).map_err(|e|e.to_string())?;let return_id=tx.last_insert_rowid();
        for(line,product_id,code,name,price,discount,refund) in prepared{
            tx.execute("INSERT INTO sale_return_line(return_id,sale_line_id,quantity,disposition,refund_amount) VALUES(?1,?2,?3,?4,?5)",params![return_id,line.sale_line_id,quantity_db(line.quantity),if line.restock{"RESTOCK"}else{"DISCARD"},money_db(refund)]).map_err(|e|e.to_string())?;
            if line.restock{let stock_text:String=tx.query_row("SELECT CAST(stock AS TEXT) FROM product WHERE id=?1",[product_id],|r|r.get(0)).map_err(|e|e.to_string())?;let before=Quantity::parse(&stock_text).map_err(|e|e.to_string())?;let after=Quantity::from_ten_thousandths(before.units()+line.quantity.units());tx.execute("UPDATE product SET stock=?1,updated_at=CURRENT_TIMESTAMP WHERE id=?2 AND stock=?3",params![quantity_db(after),product_id,stock_text]).map_err(|e|e.to_string())?;tx.execute("INSERT INTO inventory_movement(product_id,movement_type,quantity,previous_stock,new_stock,user_id,reason,reference) VALUES(?1,'RETURN',?2,?3,?4,?5,?6,?7)",params![product_id,quantity_db(line.quantity),quantity_db(before),quantity_db(after),actor_id,format!("Devolución reintegrada: {reason}"),folio]).map_err(|e|e.to_string())?;}
            let _=(code,name,price,discount);
        }
        if refund_method=="CASH"&&total.is_positive(){let session_id:i64=tx.query_row("SELECT id FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN'",[],|r|r.get(0)).map_err(|e|e.to_string())?;tx.execute("INSERT INTO cash_movement(session_id,movement_type,amount,user_id,occurred_at,concept,reference,return_id) VALUES(?1,'REFUND',?2,?3,?4,'Reembolso en efectivo',?5,?6)",params![session_id,money_db(total),actor_id,at,folio,return_id]).map_err(|e|e.to_string())?;let movement_id=tx.last_insert_rowid();tx.execute("INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?1,?2,'REFUND','cash_movement',?3,?4,?5)",params![session_id,actor_id,movement_id,at,format!("Salida por devolución {folio}; importe={}",money_db(total))]).map_err(|e|e.to_string())?;}
        tx.commit().map_err(|e|e.to_string())?;Ok(folio)
    }

    pub fn list_returns(&self,user_id:Option<i64>,limit:i64)->Result<Vec<ReturnHistoryItem>,String>{let connection=self.connection.borrow();let mut stmt=connection.prepare("SELECT r.id,r.folio,s.folio,r.returned_at,u.display_name,r.reason,COALESCE(r.refund_method,'UNKNOWN'),CAST(ROUND(r.total_refund*100) AS INTEGER) FROM sale_return r JOIN sale s ON s.id=r.sale_id JOIN app_user u ON u.id=r.user_id WHERE (?1 IS NULL OR r.user_id=?1 OR s.cashier_user_id=?1) ORDER BY r.id DESC LIMIT ?2").map_err(|e|e.to_string())?;let rows=stmt.query_map(params![user_id,limit.clamp(1,200)],|r|Ok(ReturnHistoryItem{id:r.get(0)?,folio:r.get(1)?,sale_folio:r.get(2)?,returned_at:r.get(3)?,cashier:r.get(4)?,reason:r.get(5)?,refund_method:r.get(6)?,total_cents:r.get(7)?})).map_err(|e|e.to_string())?;rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())}

    fn require_returns_user(&self,actor_id:i64)->Result<String,String>{let role:String=self.connection.borrow().query_row("SELECT role FROM app_user WHERE id=?1 AND active=1",[actor_id],|r|r.get(0)).map_err(|_|"La cuenta no existe o está inactiva".to_owned())?;if ["ADMIN","ENCARGADO","CAJERO"].contains(&role.as_str()){Ok(role)}else{Err("El rol no puede consultar devoluciones".into())}}

    pub fn list_cash_movements(&self,user_id:i64,limit:i64)->Result<Vec<CashMovementItem>,String>{
        let connection=self.connection.borrow();
        let mut statement=connection.prepare("SELECT m.occurred_at,m.movement_type,CAST(ROUND(m.amount*100) AS INTEGER),m.concept,m.reference FROM cash_movement m JOIN cash_session cs ON cs.id=m.session_id WHERE cs.opened_by=?1 ORDER BY m.id DESC LIMIT ?2").map_err(|e|e.to_string())?;
        let rows=statement.query_map(params![user_id,limit.clamp(1,500)],|r|Ok(CashMovementItem{occurred_at:r.get(0)?,movement_type:r.get(1)?,amount_cents:r.get(2)?,concept:r.get(3)?,reference:r.get(4)?})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn list_z_reports(&self,user_id:i64,is_cashier:bool,limit:i64)->Result<Vec<CashZHistoryItem>,String>{
        let connection=self.connection.borrow();
        let mut statement=connection.prepare("SELECT folio,created_at,CAST(ROUND(expected_cash*100) AS INTEGER),CAST(ROUND(counted_cash*100) AS INTEGER),CAST(ROUND(difference*100) AS INTEGER),closing_notes FROM cash_z_report WHERE (?1=0 OR user_id=?2) ORDER BY id DESC LIMIT ?3").map_err(|e|e.to_string())?;
        let rows=statement.query_map(params![i64::from(is_cashier),user_id,limit.clamp(1,500)],|r|Ok(CashZHistoryItem{folio:r.get(0)?,created_at:r.get(1)?,expected_cents:r.get(2)?,counted_cents:r.get(3)?,difference_cents:r.get(4)?,notes:r.get(5)?})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn list_x_reports(&self,user_id:i64,is_cashier:bool,limit:i64)->Result<Vec<CashXHistoryItem>,String>{
        let connection=self.connection.borrow();
        let mut statement=connection.prepare("SELECT folio,created_at,snapshot_json FROM cash_x_report WHERE (?1=0 OR user_id=?2) ORDER BY id DESC LIMIT ?3").map_err(|e|e.to_string())?;
        let rows=statement.query_map(params![if is_cashier {1_i64}else{0_i64},user_id,limit.clamp(1,500)],|r|Ok(CashXHistoryItem{folio:r.get(0)?,created_at:r.get(1)?,snapshot_json:r.get(2)?})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn record_inventory_movement(&self,actor_id:i64,product_id:i64,movement_type:&str,quantity:&str,reason:&str,reference:&str)->Result<(),String>{
        let qty=Quantity::parse(quantity).map_err(|e|e.to_string())?;
        if !qty.is_positive(){return Err("La cantidad debe ser mayor que cero".into());}
        let kind=movement_type.trim();
        if !["ENTRY","EXIT","ADJUSTMENT_INCREASE","ADJUSTMENT_DECREASE"].contains(&kind){return Err("Tipo de movimiento inválido".into());}
        let reason=reason.trim();
        if reason.len()<3||reason.len()>500{return Err("El motivo debe tener entre 3 y 500 caracteres".into());}
        if reference.trim().len()>120{return Err("La referencia no puede superar 120 caracteres".into());}
        let mut connection=self.connection.borrow_mut();
        let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;
        let role:String=tx.query_row("SELECT role FROM app_user WHERE id=?1 AND active=1",[actor_id],|r|r.get(0)).map_err(|_|"La cuenta no existe o está inactiva".to_owned())?;
        if !["ADMIN","ENCARGADO"].contains(&role.as_str()){return Err("No tienes permiso para modificar existencias".into());}
        let (stock,name):(String,String)=tx.query_row("SELECT CAST(stock AS TEXT),name FROM product WHERE id=?1 AND active=1",[product_id],|r|Ok((r.get(0)?,r.get(1)?))).map_err(|_|"El producto no existe o está inactivo".to_owned())?;
        let before=Quantity::parse(&stock).map_err(|e|e.to_string())?;
        let signed=if kind=="ENTRY"||kind=="ADJUSTMENT_INCREASE" {qty.units()} else {-qty.units()};
        let after=Quantity::from_ten_thousandths(before.units()+signed);
        if after.units()<0{return Err(format!("La salida supera la existencia disponible de {name}"));}
        let changed=tx.execute("UPDATE product SET stock=?1,updated_at=CURRENT_TIMESTAMP WHERE id=?2 AND active=1 AND stock=?3",params![quantity_db(after),product_id,stock]).map_err(|e|e.to_string())?;
        if changed!=1{return Err("La existencia cambió durante la operación; vuelve a consultar".into());}
        tx.execute("INSERT INTO inventory_movement(product_id,movement_type,quantity,previous_stock,new_stock,user_id,reason,reference) VALUES(?1,?2,?3,?4,?5,?6,?7,?8)",params![product_id,kind,quantity_db(qty),quantity_db(before),quantity_db(after),actor_id,reason,reference.trim()]).map_err(|e|e.to_string())?;
        tx.commit().map_err(|e|e.to_string())
    }

    pub fn list_inventory_movements(&self,limit:i64)->Result<Vec<InventoryMovementItem>,String>{
        let connection=self.connection.borrow();
        let mut statement=connection.prepare("SELECT m.occurred_at,p.internal_code,p.name,m.movement_type,CAST(m.quantity AS TEXT),CAST(m.previous_stock AS TEXT),CAST(m.new_stock AS TEXT),COALESCE(u.display_name,u.username),m.reason,m.reference FROM inventory_movement m JOIN product p ON p.id=m.product_id JOIN app_user u ON u.id=m.user_id ORDER BY m.id DESC LIMIT ?1").map_err(|e|e.to_string())?;
        let rows=statement.query_map([limit.clamp(1,500)],|r|Ok(InventoryMovementItem{occurred_at:r.get(0)?,product_code:r.get(1)?,product_name:r.get(2)?,movement_type:r.get(3)?,quantity:r.get(4)?,previous_stock:r.get(5)?,new_stock:r.get(6)?,actor:r.get(7)?,reason:r.get(8)?,reference:r.get(9)?})).map_err(|e|e.to_string())?;
        rows.collect::<SqlResult<Vec<_>>>().map_err(|e|e.to_string())
    }

    pub fn create_x_report(&self,user_id:i64)->Result<String,String>{
        let mut connection=self.connection.borrow_mut();
        let tx=connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e|e.to_string())?;
        let session_id:i64=tx.query_row("SELECT id FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN' AND opened_by=?1",[user_id],|r|r.get(0)).map_err(|_|"No tienes un turno abierto para generar el corte X".to_owned())?;
        let (expected,movement_count):(String,i64)=tx.query_row("SELECT CAST(COALESCE(SUM(CASE WHEN movement_type IN ('OPENING','CASH_IN','SALE','CASH_ADJUSTMENT') THEN amount WHEN movement_type IN ('CASH_OUT','REFUND') OR (movement_type='EXPENSE' AND expense_paid_cash=1) THEN -amount ELSE 0 END),0) AS TEXT),COUNT(*) FROM cash_movement WHERE session_id=?1",[session_id],|r|Ok((r.get(0)?,r.get(1)?))).map_err(|e|e.to_string())?;
        let expected=Money::parse(&expected).map_err(|e|e.to_string())?;
        let (sales_count,sales_total,cash,card,transfer):(i64,String,String,String,String)=tx.query_row("SELECT COUNT(s.id),CAST(COALESCE(SUM(s.total),0) AS TEXT),CAST(COALESCE(SUM(p.cash_amount),0) AS TEXT),CAST(COALESCE(SUM(p.card_amount),0) AS TEXT),CAST(COALESCE(SUM(p.transfer_amount),0) AS TEXT) FROM sale s LEFT JOIN sale_payment p ON p.sale_id=s.id WHERE s.cash_session_id=?1",[session_id],|r|Ok((r.get(0)?,r.get(1)?,r.get(2)?,r.get(3)?,r.get(4)?))).map_err(|e|e.to_string())?;
        let folio=format!("RUST-X-{}",uuid::Uuid::new_v4().simple());
        let created_at:String=tx.query_row("SELECT datetime('now','localtime')",[],|r|r.get(0)).map_err(|e|e.to_string())?;
        let snapshot=format!("{{\"efectivoEsperado\":{},\"movimientos\":{},\"ventas\":{},\"totalVentas\":{},\"efectivo\":{},\"tarjeta\":{},\"transferencia\":{}}}",money_db(expected),movement_count,sales_count,sales_total,cash,card,transfer);
        tx.execute("INSERT INTO cash_x_report(folio,session_id,user_id,created_at,snapshot_json) VALUES(?1,?2,?3,?4,?5)",params![folio,session_id,user_id,created_at,snapshot]).map_err(|e|e.to_string())?;
        let report_id=tx.last_insert_rowid();
        tx.execute("INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?1,?2,'REPORT_X','cash_x_report',?3,?4,?5)",params![session_id,user_id,report_id,created_at,format!("Corte X {folio}; efectivo esperado={}",money_db(expected))]).map_err(|e|e.to_string())?;
        tx.commit().map_err(|e|e.to_string())?;
        Ok(folio)
    }

    pub fn checkout(&self, cart: &ShoppingCart, cashier_id: i64, idempotency_key: &str, allocations:&[PaymentAllocation]) -> Result<String, String> {
        if cart.is_empty() { return Err("El carrito está vacío".into()); }
        let payment = CashPaymentProcessor::consolidate(cart.total(), allocations).map_err(|e| e.to_string())?;
        if allocations.iter().any(|p|p.reference.trim().len()>120){return Err("La referencia de tarjeta no puede superar 120 caracteres".into());}
        let mut connection = self.connection.borrow_mut();
        let tx = connection.transaction_with_behavior(TransactionBehavior::Immediate).map_err(|e| e.to_string())?;
        let (username, display_name, role): (String, String, String) = tx.query_row(
            "SELECT username,display_name,role FROM app_user WHERE id=?1 AND active=1", [cashier_id],
            |r| Ok((r.get(0)?,r.get(1)?,r.get(2)?)),
        ).map_err(|_| "La cuenta no existe o está inactiva".to_owned())?;
        if !["ADMIN", "ENCARGADO", "CAJERO"].contains(&role.as_str()) { return Err("El rol no puede operar el punto de venta".into()); }
        let session_id: i64 = tx.query_row(
            "SELECT id FROM cash_session WHERE terminal_code='CAJA-1' AND status='OPEN' AND opened_by=?1", [cashier_id], |r| r.get(0),
        ).map_err(|_| "Abre tu turno de caja antes de registrar una venta".to_owned())?;
        let existing_sale: Option<String> = tx.query_row("SELECT folio FROM sale WHERE idempotency_key=?1", [idempotency_key], |r| r.get(0)).optional().map_err(|e| e.to_string())?;
        if let Some(folio) = existing_sale { tx.commit().map_err(|e|e.to_string())?; return Ok(folio); }
        let sale_folio = format!("RUST-{}", uuid::Uuid::new_v4().simple().to_string().to_uppercase());
        let sold_at: String = tx.query_row("SELECT datetime('now','localtime')", [], |r| r.get(0)).map_err(|e| e.to_string())?;
        let subtotal = cart.subtotal();
        let discount = cart.discount_total();
        let total = cart.total();
        tx.execute("INSERT INTO sale(folio,idempotency_key,sold_at,cashier_user_id,cashier_username_snapshot,cashier_name_snapshot,subtotal,discount_total,total,status,cash_session_id) VALUES(?1,?2,?3,?4,?5,?6,?7,?8,?9,'COMPLETED',?10)",
            params![sale_folio,idempotency_key,sold_at,cashier_id,username,display_name,money_db(subtotal),money_db(discount),money_db(total),session_id]).map_err(|e| e.to_string())?;
        let sale_id = tx.last_insert_rowid();
        for line in cart.lines() {
            let (stock, current_price): (String, String) = tx.query_row(
                "SELECT CAST(stock AS TEXT),CAST(sale_price AS TEXT) FROM product WHERE id=?1 AND active=1", [line.product.id],
                |r| Ok((r.get(0)?,r.get(1)?)),
            ).map_err(|_| format!("El producto {} ya no está activo", line.product.name))?;
            if Money::parse(&current_price).map_err(|e|e.to_string())? != line.product.sale_price {
                return Err(format!("El precio de {} cambió; actualiza el carrito", line.product.name));
            }
            let before = bienestar_pos_engine::Quantity::parse(&stock).map_err(|e|e.to_string())?;
            let after = bienestar_pos_engine::Quantity::from_ten_thousandths(before.units()-line.quantity.units());
            if after.units() < 0 { return Err(format!("Existencia insuficiente: {}", line.product.name)); }
            let stock_changed = tx.execute("UPDATE product SET stock=?1,updated_at=CURRENT_TIMESTAMP WHERE id=?2 AND active=1 AND stock=?3", params![quantity_db(after),line.product.id,stock]).map_err(|e|e.to_string())?;
            if stock_changed != 1 { return Err(format!("Las existencias de {} cambiaron durante el cobro",line.product.name)); }
            let priced = bienestar_pos_engine::SaleCalculator::price(&line.product,bienestar_pos_engine::SaleLineRequest { product_id:line.product.id,quantity:line.quantity,discount_percent:line.discount_percent }).map_err(|e|e.to_string())?;
            tx.execute("INSERT INTO sale_line(sale_id,product_id,product_code,product_name,quantity,unit_price,discount_percent,subtotal,discount_amount,total) VALUES(?1,?2,?3,?4,?5,?6,?7,?8,?9,?10)",
                params![sale_id,line.product.id,line.product.internal_code,line.product.name,quantity_db(line.quantity),money_db(line.product.sale_price),percent_db(line.discount_percent),money_db(priced.subtotal),money_db(priced.discount_amount),money_db(priced.total)]).map_err(|e|e.to_string())?;
            tx.execute("INSERT INTO inventory_movement(product_id,movement_type,quantity,previous_stock,new_stock,user_id,reason,reference) VALUES(?1,'SALE',?2,?3,?4,?5,'Venta POS Rust',?6)",
                params![line.product.id,quantity_db(line.quantity),stock,quantity_db(after),cashier_id,sale_folio]).map_err(|e|e.to_string())?;
        }
        let card_reference=allocations.iter().filter(|p|p.method==PaymentMethod::Card).map(|p|p.reference.trim()).filter(|s|!s.is_empty()).collect::<Vec<_>>().join(", ");
        tx.execute("INSERT INTO sale_payment(sale_id,payment_method,amount_received,change_amount,cash_amount,card_amount,transfer_amount,cash_received,card_reference) VALUES(?1,?2,?3,?4,?5,?6,?7,?8,?9)",
            params![sale_id,payment_method_db(payment.classification),money_db(payment.cash_received+payment.card_amount+payment.transfer_amount),money_db(payment.cash_change),money_db(payment.net_cash_for_drawer),money_db(payment.card_amount),money_db(payment.transfer_amount),money_db(payment.cash_received),card_reference]).map_err(|e|e.to_string())?;
        if payment.net_cash_for_drawer.is_positive(){tx.execute("INSERT INTO cash_movement(session_id,movement_type,amount,user_id,occurred_at,concept,reference,sale_id) VALUES(?1,'SALE',?2,?3,?4,'Efectivo neto de venta',?5,?6)",
            params![session_id,money_db(payment.net_cash_for_drawer),cashier_id,sold_at,sale_folio,sale_id]).map_err(|e|e.to_string())?;
        let movement_id = tx.last_insert_rowid();
        tx.execute("INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?1,?2,'SALE','cash_movement',?3,?4,?5)",
            params![session_id,cashier_id,movement_id,sold_at,format!("Efectivo neto de venta {sale_folio}; importe={}",money_db(payment.net_cash_for_drawer))]).map_err(|e|e.to_string())?;
        }else{
            tx.execute("INSERT INTO cash_audit(session_id,user_id,action,record_type,record_id,occurred_at,details) VALUES(?1,?2,'SALE','sale',?3,?4,?5)",
                params![session_id,cashier_id,sale_id,sold_at,format!("Venta sin efectivo {sale_folio}; tarjeta={}, transferencia={}",money_db(payment.card_amount),money_db(payment.transfer_amount))]).map_err(|e|e.to_string())?;
        }
        tx.commit().map_err(|e|e.to_string())?;
        Ok(sale_folio)
    }

}

fn default_database_path()->PathBuf{PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../..").join("data/bienestarpos.db")}

fn money_db(value: Money) -> String { let cents=value.cents();format!("{}{}.{:02}",if cents<0{"-"}else{""},cents.abs()/100,cents.abs()%100) }
fn validate_iso_date(value:&str)->Result<String,String>{
    let bytes=value.as_bytes();if bytes.len()!=10||bytes[4]!=b'-'||bytes[7]!=b'-'||!bytes.iter().enumerate().all(|(i,b)|i==4||i==7||b.is_ascii_digit()){return Err(format!("Fecha inválida '{value}': usa AAAA-MM-DD"));}
    let year=value[0..4].parse::<u32>().map_err(|_|"Año inválido".to_owned())?;let month=value[5..7].parse::<u32>().map_err(|_|"Mes inválido".to_owned())?;let day=value[8..10].parse::<u32>().map_err(|_|"Día inválido".to_owned())?;
    let leap=year%4==0&&(year%100!=0||year%400==0);let max=match month{1|3|5|7|8|10|12=>31,4|6|9|11=>30,2 if leap=>29,2=>28,_=>0};if year==0||day==0||day>max{return Err(format!("Fecha inválida '{value}'"));}Ok(value.to_owned())
}
fn validated_period(from:Option<&str>,to:Option<&str>)->Result<(Option<String>,Option<String>),String>{let from=from.map(validate_iso_date).transpose()?;let to=to.map(validate_iso_date).transpose()?;if let(Some(start),Some(end))=(&from,&to){if start>end{return Err("La fecha inicial debe ser anterior o igual a la fecha final".into());}}Ok((from,to))}
fn csv_cell(value:&str)->String{let safe=if value.trim_start().starts_with(['=','+','-','@','\t','\r']){format!("'{value}")}else{value.to_owned()};if safe.contains([',','"','\r','\n']){format!("\"{}\"",safe.replace('"',"\"\""))}else{safe}}
fn business_logo_data_uri(relative:&str,data_root:&std::path::Path)->String{
    if relative.is_empty()||!relative.starts_with("images/business/"){return String::new();}
    let root=match data_root.canonicalize(){Ok(path)=>path,Err(_)=>return String::new()};
    let candidate=std::path::Path::new(relative);if candidate.is_absolute(){return String::new();}
    let path=match root.join(candidate).canonicalize(){Ok(path)if path.starts_with(&root)=>path,_=>return String::new()};
    let ext=path.extension().and_then(|v|v.to_str()).unwrap_or("").to_ascii_lowercase();let mime=match ext.as_str(){"png"=>"image/png","jpg"|"jpeg"=>"image/jpeg",_=>return String::new()};
    let Ok(metadata)=std::fs::metadata(&path)else{return String::new();};if !metadata.is_file()||metadata.len()==0||metadata.len()>8*1024*1024{return String::new();}
    let Ok(bytes)=std::fs::read(path)else{return String::new();};
    let valid=if mime=="image/png"{bytes.starts_with(&[0x89,b'P',b'N',b'G',0x0d,0x0a,0x1a,0x0a])}else{bytes.starts_with(&[0xff,0xd8,0xff])};
    if !valid{return String::new();}format!("data:{mime};base64,{}",STANDARD.encode(bytes))
}
fn round_half_up_nonnegative(numerator:i128,denominator:i128)->i128{(numerator+denominator/2)/denominator}
fn payment_method_db(method:PaymentMethod)->&'static str{match method{PaymentMethod::Cash=>"CASH",PaymentMethod::Card=>"CARD",PaymentMethod::Transfer=>"TRANSFER",PaymentMethod::Mixed=>"MIXED"}}
#[cfg(test)]
fn cash_allocation(received:Money,applied:Money)->PaymentAllocation{PaymentAllocation{method:PaymentMethod::Cash,applied_amount:applied,received_amount:received,reference:String::new()}}
#[cfg(test)]
fn cash_counts(cents:i128)->Vec<CashCountLine>{let mut remaining=cents;cash_denominations().iter().map(|d|{let count=(remaining/d.value.cents()) as i64;remaining-=d.value.cents()*count as i128;CashCountLine{code:d.code.into(),label:d.label.into(),value:d.value,quantity:count}}).collect()}
fn quantity_db(value: bienestar_pos_engine::Quantity) -> String { format!("{}.{:04}", value.units()/10_000, value.units()%10_000) }
fn percent_db(value: bienestar_pos_engine::DiscountPercent) -> String { format!("{}.{:02}", value.bps()/100, value.bps()%100) }
fn json_escape(value:&str)->String{value.replace('\\',"\\\\").replace('"',"\\\"").replace('\n',"\\n").replace('\r',"\\r")}

fn validate_managed_user(first:&str,last:&str,username:&str,role:&str)->Result<(),String>{
    if first.trim().is_empty()||first.trim().len()>60{return Err("El nombre es obligatorio y debe tener hasta 60 caracteres".into());}
    if last.trim().is_empty()||last.trim().len()>60{return Err("Los apellidos son obligatorios y deben tener hasta 60 caracteres".into());}
    if !username.trim().bytes().all(|b|b.is_ascii_alphanumeric()||b"._-".contains(&b))||!(3..=40).contains(&username.trim().len()){return Err("El usuario debe tener de 3 a 40 caracteres: letras, números, punto, guion o guion bajo".into());}
    if !["ADMIN","ENCARGADO","CAJERO"].contains(&role){return Err("Selecciona un rol válido".into());}Ok(())
}
fn map_user_sql_error(error:rusqlite::Error)->String{let message=error.to_string();if message.to_ascii_lowercase().contains("unique constraint"){"El nombre de usuario ya está registrado".into()}else{message}}
fn require_admin_connection(connection:&Connection,actor_id:i64)->Result<(),String>{let authorized:bool=connection.query_row("SELECT EXISTS(SELECT 1 FROM app_user WHERE id=?1 AND active=1 AND role='ADMIN')",[actor_id],|r|r.get(0)).map_err(|e|e.to_string())?;if authorized{Ok(())}else{Err("La sesión administrativa ya no está activa o no tiene permiso".into())}}
fn require_admin_tx(tx:&rusqlite::Transaction<'_>,actor_id:i64)->Result<(),String>{require_admin_connection(tx,actor_id)}
fn audit_user_change(connection:&Connection,actor_id:i64,target_id:i64,target_username:&str,action:&str,details:&str)->Result<(),String>{let actor_username:String=connection.query_row("SELECT username FROM app_user WHERE id=?1",[actor_id],|r|r.get(0)).map_err(|e|e.to_string())?;connection.execute("INSERT INTO user_admin_audit(actor_user_id,affected_user_id,actor_username,affected_username,action,details) VALUES(?1,?2,?3,?4,?5,?6)",params![actor_id,target_id,actor_username,target_username,action,details]).map_err(|e|e.to_string())?;Ok(())}

pub fn hash_password(password:&str)->String{let salt=uuid::Uuid::new_v4();let mut derived=[0u8;32];pbkdf2_hmac::<Sha256>(password.as_bytes(),salt.as_bytes(),210_000,&mut derived);let salt_encoded=STANDARD.encode(salt.as_bytes());let hash_encoded=STANDARD.encode(derived);format!("pbkdf2-sha256$210000${salt_encoded}${hash_encoded}")}

fn verify_password(password: &str, encoded: &str) -> bool {
    let parts: Vec<&str> = encoded.split('$').collect();
    if parts.len() != 4 || parts[0] != "pbkdf2-sha256" { return false; }
    let Ok(iterations) = parts[1].parse::<u32>() else { return false };
    if !(10_000..=2_000_000).contains(&iterations) { return false; }
    let (Ok(salt), Ok(expected)) = (STANDARD.decode(parts[2]), STANDARD.decode(parts[3])) else { return false };
    if expected.len() != 32 || salt.len() < 16 { return false; }
    let mut derived = [0u8; 32];
    pbkdf2_hmac::<Sha256>(password.as_bytes(), &salt, iterations, &mut derived);
    bool::from(derived.ct_eq(expected.as_slice()))
}

#[cfg(test)]
mod tests {
    use super::*;
    use bienestar_pos_engine::{Product as SaleProduct, Quantity};
    use rusqlite::Connection;

    fn fixture() -> (Store, ShoppingCart) {
        let connection = Connection::open_in_memory().unwrap();
        connection.execute_batch("PRAGMA foreign_keys=ON;
          CREATE TABLE app_user(id INTEGER PRIMARY KEY,username TEXT UNIQUE COLLATE NOCASE,display_name TEXT,role TEXT,active INTEGER NOT NULL DEFAULT 1,password_hash TEXT,first_name TEXT NOT NULL DEFAULT '',last_name TEXT NOT NULL DEFAULT '',created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);
          CREATE TABLE app_setting(setting_key TEXT PRIMARY KEY,setting_value TEXT,updated_at TEXT DEFAULT CURRENT_TIMESTAMP);
          CREATE TABLE user_admin_audit(id INTEGER PRIMARY KEY,actor_user_id INTEGER,affected_user_id INTEGER,actor_username TEXT,affected_username TEXT,action TEXT,details TEXT,occurred_at TEXT DEFAULT CURRENT_TIMESTAMP);
          CREATE TABLE cash_session(id INTEGER PRIMARY KEY,terminal_code TEXT,status TEXT,opened_by INTEGER,folio TEXT UNIQUE,opened_at TEXT,opening_fund NUMERIC,opening_notes TEXT,closed_by INTEGER,closed_at TEXT,expected_cash NUMERIC,counted_cash NUMERIC,difference NUMERIC,closing_notes TEXT);
          CREATE TABLE category(id INTEGER PRIMARY KEY,name TEXT,description TEXT,active INTEGER,updated_at TEXT);
          CREATE TABLE subcategory(id INTEGER PRIMARY KEY,category_id INTEGER,name TEXT,description TEXT,active INTEGER,updated_at TEXT);
          CREATE TABLE product(id INTEGER PRIMARY KEY,internal_code TEXT,barcode TEXT,name TEXT,description TEXT,category_id INTEGER,subcategory_id INTEGER,purchase_price NUMERIC,sale_price NUMERIC,stock NUMERIC,active INTEGER,minimum_stock NUMERIC DEFAULT 0,unit TEXT,image_path TEXT,updated_at TEXT);
          CREATE TABLE sale(id INTEGER PRIMARY KEY,folio TEXT UNIQUE,idempotency_key TEXT UNIQUE,sold_at TEXT,cashier_user_id INTEGER,cashier_username_snapshot TEXT,cashier_name_snapshot TEXT,subtotal NUMERIC,discount_total NUMERIC,total NUMERIC,status TEXT,cash_session_id INTEGER);
          CREATE TABLE sale_line(id INTEGER PRIMARY KEY,sale_id INTEGER,product_id INTEGER,product_code TEXT,product_name TEXT,quantity NUMERIC,unit_price NUMERIC,discount_percent NUMERIC,subtotal NUMERIC,discount_amount NUMERIC,total NUMERIC);
          CREATE TABLE sale_return(id INTEGER PRIMARY KEY,folio TEXT UNIQUE,sale_id INTEGER,returned_at TEXT,user_id INTEGER,reason TEXT,total_refund NUMERIC,refund_method TEXT);
          CREATE TABLE sale_return_line(id INTEGER PRIMARY KEY,return_id INTEGER,sale_line_id INTEGER,quantity NUMERIC,disposition TEXT,refund_amount NUMERIC,UNIQUE(return_id,sale_line_id));
          CREATE TABLE inventory_movement(id INTEGER PRIMARY KEY,product_id INTEGER,movement_type TEXT,quantity NUMERIC,previous_stock NUMERIC,new_stock NUMERIC,user_id INTEGER,reason TEXT,reference TEXT);
          CREATE TABLE sale_payment(id INTEGER PRIMARY KEY,sale_id INTEGER,payment_method TEXT,amount_received NUMERIC,change_amount NUMERIC,cash_amount NUMERIC,card_amount NUMERIC,transfer_amount NUMERIC,cash_received NUMERIC,card_reference TEXT);
          CREATE TABLE cash_movement(id INTEGER PRIMARY KEY,session_id INTEGER,movement_type TEXT,amount NUMERIC,user_id INTEGER,occurred_at TEXT,concept TEXT,reference TEXT,sale_id INTEGER,return_id INTEGER,expense_paid_cash INTEGER DEFAULT 1);
          CREATE TABLE cash_audit(id INTEGER PRIMARY KEY,session_id INTEGER,user_id INTEGER,action TEXT,record_type TEXT,record_id INTEGER,occurred_at TEXT,details TEXT);
          CREATE TABLE cash_z_report(id INTEGER PRIMARY KEY,folio TEXT,session_id INTEGER,user_id INTEGER,created_at TEXT,expected_cash NUMERIC,counted_cash NUMERIC,difference NUMERIC,snapshot_json TEXT,closing_notes TEXT);
          CREATE TABLE cash_count_detail(id INTEGER PRIMARY KEY,z_report_id INTEGER,denomination_code TEXT,denomination_label TEXT,denomination_value NUMERIC,quantity INTEGER,subtotal NUMERIC,UNIQUE(z_report_id,denomination_code));
          CREATE TABLE cash_opening_count_detail(id INTEGER PRIMARY KEY,session_id INTEGER,denomination_code TEXT,denomination_label TEXT,denomination_value NUMERIC,quantity INTEGER,subtotal NUMERIC,UNIQUE(session_id,denomination_code));
          CREATE TABLE cash_x_report(id INTEGER PRIMARY KEY,folio TEXT,session_id INTEGER,user_id INTEGER,created_at TEXT,snapshot_json TEXT);
          INSERT INTO app_user(id,username,display_name,role,active,password_hash,first_name,last_name) VALUES(1,'caja','Cajero Uno','CAJERO',1,'','Cajero','Uno');
          INSERT INTO category VALUES(1,'Abarrotes','',1,'');
          INSERT INTO subcategory VALUES(1,1,'Bebidas','',1,'');
          INSERT INTO cash_session(id,terminal_code,status,opened_by,folio,opening_fund) VALUES(1,'CAJA-1','OPEN',1,'TURNO-1',0);
          INSERT INTO product(id,internal_code,barcode,name,description,category_id,subcategory_id,purchase_price,sale_price,stock,active,minimum_stock,unit,image_path,updated_at) VALUES(1,'A-1','7500000000001','Agua','',1,1,1.00,2.50,4,1,5,'PZA',NULL,'');").unwrap();
        let store = Store { connection: RefCell::new(connection) };
        let mut cart = ShoppingCart::new();
        cart.add(SaleProduct { id:1, internal_code:"A-1".into(), name:"Agua".into(), sale_price:Money::from_cents(250), stock:Quantity::parse("4").unwrap(), active:true }).unwrap();
        (store, cart)
    }

    #[test]
    fn verifies_java_compatible_pbkdf2_hash() {
        let encoded = "pbkdf2-sha256$210000$YmllbmVzdGFyLXBvcy10ZXN0LXNhbHQ=$flkP2bUc6ltDXdGisE6v9j7Jgp3y5M3+e2bL1c3V330=";
        assert!(verify_password("correct horse battery staple", &encoded));
        assert!(!verify_password("wrong password", &encoded));
    }

    #[test]
    fn default_database_location_is_workspace_data_independent_of_launch_directory(){
        let resolved=default_database_path().canonicalize().unwrap();assert!(resolved.is_absolute());assert!(resolved.ends_with("data/bienestarpos.db"));
    }

    #[test]
    fn rejects_malformed_or_unbounded_password_hashes() {
        assert!(!verify_password("secret", "not-a-hash"));
        assert!(!verify_password("secret", "pbkdf2-sha256$999999999$YWJj$YWJj"));
    }

    #[test]
    fn checkout_commits_sale_inventory_cash_and_audit_atomically() {
        let (store, cart) = fixture();
        let folio = store.checkout(&cart,1,"attempt-1",&[cash_allocation(Money::from_cents(500),Money::from_cents(250))]).unwrap();
        let connection=store.connection.borrow();
        assert!(folio.starts_with("RUST-"));
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM sale",[],|r|r.get::<_,i64>(0)).unwrap(),1);
        assert_eq!(connection.query_row("SELECT CAST(stock AS TEXT) FROM product WHERE id=1",[],|r|r.get::<_,String>(0)).unwrap(),"3");
        assert_eq!(connection.query_row("SELECT CAST(cash_amount AS TEXT) FROM sale_payment",[],|r|r.get::<_,String>(0)).unwrap(),"2.5");
        assert_eq!(connection.query_row("SELECT CAST(amount AS TEXT) FROM cash_movement",[],|r|r.get::<_,String>(0)).unwrap(),"2.5");
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM inventory_movement",[],|r|r.get::<_,i64>(0)).unwrap(),1);
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_audit",[],|r|r.get::<_,i64>(0)).unwrap(),1);
    }

    #[test]
    fn card_and_mixed_checkout_record_only_net_cash_in_drawer(){
        let (store,cart)=fixture();
        let card=PaymentAllocation{method:PaymentMethod::Card,applied_amount:Money::from_cents(250),received_amount:Money::from_cents(250),reference:"AUTH-123".into()};
        store.checkout(&cart,1,"card-sale",&[card]).unwrap();
        let (method,cash,card_amount,reference):(String,String,String,String)=store.connection.borrow().query_row("SELECT payment_method,CAST(cash_amount AS TEXT),CAST(card_amount AS TEXT),card_reference FROM sale_payment",[],|r|Ok((r.get(0)?,r.get(1)?,r.get(2)?,r.get(3)?))).unwrap();
        assert_eq!((method.as_str(),cash.as_str(),card_amount.as_str(),reference.as_str()),("CARD","0","2.5","AUTH-123"));
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM cash_movement WHERE movement_type='SALE'",[],|r|r.get::<_,i64>(0)).unwrap(),0);
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM cash_audit WHERE record_type='sale'",[],|r|r.get::<_,i64>(0)).unwrap(),1);

        let (store,cart)=fixture();
        let allocations=[cash_allocation(Money::from_cents(150),Money::from_cents(100)),PaymentAllocation{method:PaymentMethod::Card,applied_amount:Money::from_cents(150),received_amount:Money::from_cents(150),reference:"AUTH-MIX".into()}];
        store.checkout(&cart,1,"mixed-sale",&allocations).unwrap();
        let (method,cash,card):(String,String,String)=store.connection.borrow().query_row("SELECT payment_method,CAST(cash_amount AS TEXT),CAST(card_amount AS TEXT) FROM sale_payment",[],|r|Ok((r.get(0)?,r.get(1)?,r.get(2)?))).unwrap();
        assert_eq!((method.as_str(),cash.as_str(),card.as_str()),("MIXED","1","1.5"));
        assert_eq!(store.connection.borrow().query_row("SELECT CAST(amount AS TEXT) FROM cash_movement WHERE movement_type='SALE'",[],|r|r.get::<_,String>(0)).unwrap(),"1");
    }

    #[test]
    fn mixed_payment_requires_exact_total_unique_methods_and_cash_change(){
        let (store,cart)=fixture();
        let invalid=[cash_allocation(Money::from_cents(100),Money::from_cents(100))];
        assert!(store.checkout(&cart,1,"bad-total",&invalid).is_err());
        let duplicate=[cash_allocation(Money::from_cents(100),Money::from_cents(100)),cash_allocation(Money::from_cents(150),Money::from_cents(150))];
        assert!(store.checkout(&cart,1,"duplicate",&duplicate).is_err());
        let under_received=[cash_allocation(Money::from_cents(50),Money::from_cents(100)),PaymentAllocation{method:PaymentMethod::Card,applied_amount:Money::from_cents(150),received_amount:Money::from_cents(150),reference:String::new()}];
        assert!(store.checkout(&cart,1,"under-cash",&under_received).is_err());
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM sale",[],|r|r.get::<_,i64>(0)).unwrap(),0);
    }

    #[test]
    fn partial_returns_restore_only_restocked_units_and_refund_card_without_cash_movement(){
        let(store,cart)=fixture();let allocations=[PaymentAllocation{method:PaymentMethod::Card,applied_amount:Money::from_cents(250),received_amount:Money::from_cents(250),reference:"AUTH-1".into()}];
        store.checkout(&cart,1,"return-card-sale",&allocations).unwrap();let sale_id=store.list_sales_filtered(Some(1),None,None,10).unwrap()[0].id;let line=store.returnable_sale_lines(1,sale_id).unwrap()[0].clone();assert_eq!(line.returnable_quantity,"1");
        store.connection.borrow().execute("INSERT INTO app_user(id,username,display_name,role,active,password_hash,first_name,last_name) VALUES(2,'caja2','Cajero Dos','CAJERO',1,'','Cajero','Dos')",[]).unwrap();
        assert!(store.returnable_sale_lines(2,sale_id).is_err());assert!(store.process_return(2,sale_id,"No propio","CARD",&[ReturnLineWrite{sale_line_id:line.sale_line_id,quantity:Quantity::ONE,restock:true}]).is_err());
        let first=ReturnLineWrite{sale_line_id:line.sale_line_id,quantity:Quantity::parse("0.5").unwrap(),restock:true};
        store.process_return(1,sale_id,"Empaque dañado","CARD",&[first]).unwrap();
        let available=store.returnable_sale_lines(1,sale_id).unwrap();assert_eq!(available[0].returnable_quantity,"0.5");assert_eq!(available[0].remaining_refund_cents,125);
        let second=ReturnLineWrite{sale_line_id:line.sale_line_id,quantity:Quantity::parse("0.5").unwrap(),restock:false};
        store.process_return(1,sale_id,"Producto no requerido","TRANSFER",&[second]).unwrap();
        assert!(store.process_return(1,sale_id,"Exceso","CARD",&[ReturnLineWrite{sale_line_id:line.sale_line_id,quantity:Quantity::ONE,restock:true}]).is_err());
        let returns=store.list_returns(Some(1),10).unwrap();let receipt=store.export_return_html(1,returns[0].id).unwrap();let html=std::fs::read_to_string(&receipt).unwrap();assert!(html.contains("Comprobante de devolución"));assert!(html.contains("Producto no requerido"));assert!(html.contains("No reintegrado"));assert!(html.contains("$1.25"));assert!(store.export_return_html(2,returns[0].id).is_err());std::fs::remove_dir_all(receipt.parent().unwrap()).unwrap();
        let connection=store.connection.borrow();assert_eq!(connection.query_row("SELECT CAST(stock AS TEXT) FROM product WHERE id=1",[],|r|r.get::<_,String>(0)).unwrap(),"3.5");assert_eq!(connection.query_row("SELECT COUNT(*) FROM inventory_movement WHERE movement_type='RETURN'",[],|r|r.get::<_,i64>(0)).unwrap(),1);assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_movement WHERE movement_type='REFUND'",[],|r|r.get::<_,i64>(0)).unwrap(),0);assert_eq!(connection.query_row("SELECT COUNT(*) FROM sale_return",[],|r|r.get::<_,i64>(0)).unwrap(),2);
    }

    #[test]
    fn cash_refunds_require_open_drawer_balance_and_rollback_on_failure(){
        let(store,cart)=fixture();store.checkout(&cart,1,"return-cash-sale",&[cash_allocation(Money::from_cents(250),Money::from_cents(250))]).unwrap();let sale_id=store.list_sales_filtered(Some(1),None,None,10).unwrap()[0].id;let line=store.returnable_sale_lines(1,sale_id).unwrap()[0].clone();
        store.connection.borrow().execute_batch("CREATE TRIGGER reject_return_movement BEFORE INSERT ON inventory_movement WHEN NEW.movement_type='RETURN' BEGIN SELECT RAISE(ABORT,'test failure'); END;").unwrap();
        let request=ReturnLineWrite{sale_line_id:line.sale_line_id,quantity:Quantity::ONE,restock:true};
        assert!(store.process_return(1,sale_id,"Daño","CASH",&[request.clone()]).is_err());
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM sale_return",[],|r|r.get::<_,i64>(0)).unwrap(),0);
        assert_eq!(store.connection.borrow().query_row("SELECT CAST(stock AS TEXT) FROM product WHERE id=1",[],|r|r.get::<_,String>(0)).unwrap(),"3");
        store.connection.borrow().execute_batch("DROP TRIGGER reject_return_movement;").unwrap();
        store.process_return(1,sale_id,"Daño","CASH",&[request]).unwrap();
        let connection=store.connection.borrow();assert_eq!(connection.query_row("SELECT CAST(amount AS TEXT) FROM cash_movement WHERE movement_type='REFUND'",[],|r|r.get::<_,String>(0)).unwrap(),"2.5");assert_eq!(connection.query_row("SELECT CAST(stock AS TEXT) FROM product WHERE id=1",[],|r|r.get::<_,String>(0)).unwrap(),"4");assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_audit WHERE action='REFUND'",[],|r|r.get::<_,i64>(0)).unwrap(),1);
    }

    #[test]
    fn checkout_rollback_leaves_no_partial_sale_when_stock_changed() {
        let (store, cart) = fixture();
        store.connection.borrow().execute("UPDATE product SET stock=0 WHERE id=1",[]).unwrap();
        assert!(store.checkout(&cart,1,"attempt-rollback",&[cash_allocation(Money::from_cents(250),Money::from_cents(250))]).is_err());
        let connection=store.connection.borrow();
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM sale",[],|r|r.get::<_,i64>(0)).unwrap(),0);
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM inventory_movement",[],|r|r.get::<_,i64>(0)).unwrap(),0);
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_movement",[],|r|r.get::<_,i64>(0)).unwrap(),0);
    }

    #[test]
    fn repeated_idempotency_key_does_not_charge_stock_twice() {
        let (store, cart) = fixture();
        let allocations=[cash_allocation(Money::from_cents(250),Money::from_cents(250))];
        let first=store.checkout(&cart,1,"same-attempt",&allocations).unwrap();
        let second=store.checkout(&cart,1,"same-attempt",&allocations).unwrap();
        let connection=store.connection.borrow();
        assert_eq!(first,second);
        assert_eq!(connection.query_row("SELECT CAST(stock AS TEXT) FROM product WHERE id=1",[],|r|r.get::<_,String>(0)).unwrap(),"3");
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM sale",[],|r|r.get::<_,i64>(0)).unwrap(),1);
    }

    #[test]
    fn opening_cash_register_is_owned_by_user_and_audited() {
        let (store, _) = fixture();
        store.connection.borrow().execute("DELETE FROM cash_session",[]).unwrap();
        store.open_cash_session(1,Money::from_cents(100_000),&[]).unwrap();
        assert!(store.has_open_cash_session(1).unwrap());
        let connection=store.connection.borrow();
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_movement WHERE movement_type='OPENING'",[],|r|r.get::<_,i64>(0)).unwrap(),1);
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_audit WHERE action='OPEN'",[],|r|r.get::<_,i64>(0)).unwrap(),1);
        drop(connection);
        assert!(store.open_cash_session(1,Money::ZERO,&[]).is_err());
    }

    #[test]
    fn opening_denominations_must_match_and_roll_back_with_session(){
        let (store,_)=fixture();store.connection.borrow().execute("DELETE FROM cash_session",[]).unwrap();
        let counts=cash_counts(100_000);
        assert!(store.open_cash_session(1,Money::from_cents(99_999),&counts).is_err());
        store.connection.borrow().execute_batch("CREATE TRIGGER reject_opening_count BEFORE INSERT ON cash_opening_count_detail BEGIN SELECT RAISE(ABORT,'test failure'); END;").unwrap();
        assert!(store.open_cash_session(1,Money::from_cents(100_000),&counts).is_err());
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM cash_session",[],|r|r.get::<_,i64>(0)).unwrap(),0);
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM cash_movement",[],|r|r.get::<_,i64>(0)).unwrap(),0);
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM cash_audit",[],|r|r.get::<_,i64>(0)).unwrap(),0);
        store.connection.borrow().execute_batch("DROP TRIGGER reject_opening_count;").unwrap();
        store.open_cash_session(1,Money::from_cents(100_000),&counts).unwrap();
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM cash_opening_count_detail",[],|r|r.get::<_,i64>(0)).unwrap(),12);
    }

    #[test]
    fn z_close_persists_snapshot_and_requires_reason_for_difference(){
        let (store,_)=fixture();
        let mut count=cash_counts(100);
        count[0].label="Billete alterado".into();
        assert!(store.close_cash_session(1,&count,"").is_err());
        count=cash_counts(100);
        assert!(store.close_cash_session(1,&count,"").is_err());
        assert!(store.has_open_cash_session(1).unwrap());
        let folio=store.close_cash_session(1,&count,"Conteo de validación").unwrap();
        assert!(folio.starts_with("RUST-Z-"));
        assert!(!store.has_open_cash_session(1).unwrap());
        let connection=store.connection.borrow();
        assert_eq!(connection.query_row("SELECT status FROM cash_session WHERE id=1",[],|r|r.get::<_,String>(0)).unwrap(),"CLOSED");
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_z_report",[],|r|r.get::<_,i64>(0)).unwrap(),1);
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_audit WHERE action='CLOSE'",[],|r|r.get::<_,i64>(0)).unwrap(),1);
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_count_detail",[],|r|r.get::<_,i64>(0)).unwrap(),12);
        assert!(connection.query_row::<String,_,_>("SELECT snapshot_json FROM cash_z_report",[],|r|r.get(0)).unwrap().contains("denominaciones"));
    }

    #[test]
    fn dashboard_reads_real_counts_from_sqlite(){
        let (store,_)=fixture();
        let summary=store.dashboard_summary().unwrap();
        assert_eq!(summary.daily_sales_cents,0);
        assert_eq!(summary.daily_sales_count,0);
        assert_eq!(summary.active_products,1);
        assert_eq!(summary.low_stock,1);
        assert_eq!(summary.out_of_stock,0);
    }

    #[test]
    fn inventory_entry_and_exit_are_atomic_and_role_protected(){
        let (store,_)=fixture();
        assert!(store.record_inventory_movement(1,1,"ENTRY","1","Compra proveedor","").is_err());
        store.connection.borrow().execute("UPDATE app_user SET role='ADMIN' WHERE id=1",[]).unwrap();
        store.record_inventory_movement(1,1,"ENTRY","2","Recepción de mercancía","OC-1").unwrap();
        assert!(store.record_inventory_movement(1,1,"EXIT","9","Merma","ACTA-1").is_err());
        let connection=store.connection.borrow();
        assert_eq!(connection.query_row("SELECT CAST(stock AS TEXT) FROM product WHERE id=1",[],|r|r.get::<_,String>(0)).unwrap(),"6");
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM inventory_movement",[],|r|r.get::<_,i64>(0)).unwrap(),1);
    }

    #[test]
    fn product_create_update_and_deactivate_preserve_zero_stock_history(){
        let (store,_)=fixture();
        let command=ProductWrite{id:None,code:"NEW-1".into(),barcode:"7501111111111".into(),name:"Arroz prueba".into(),description:"Bolsa".into(),category_id:1,subcategory_id:Some(1),purchase_price:Money::from_cents(1_500),sale_price:Money::from_cents(2_500),minimum_stock:Quantity::parse("3").unwrap(),unit:"PZA".into(),image_path:Some("images/products/arroz.png".into())};
        assert!(store.save_product(1,&command).is_err());
        store.connection.borrow().execute("UPDATE app_user SET role='ADMIN' WHERE id=1",[]).unwrap();
        let id=store.save_product(1,&command).unwrap();
        let detail=store.product_detail(id).unwrap().unwrap();
        assert_eq!(detail.name,"Arroz prueba");
        assert_eq!(detail.subcategory_id,Some(1));
        assert_eq!(detail.purchase_price,"15");
        assert_eq!(detail.image_path.as_deref(),Some("images/products/arroz.png"));
        assert_eq!(store.search_products("NEW-1").unwrap().len(),1);
        let update=ProductWrite{id:Some(id),name:"Arroz integral".into(),..command};
        store.save_product(1,&update).unwrap();
        assert_eq!(store.product_detail(id).unwrap().unwrap().name,"Arroz integral");
        store.set_product_active(1,id,false).unwrap();
        assert!(store.search_products("NEW-1").unwrap().is_empty());
        assert_eq!(store.product_detail(id).unwrap().unwrap().id,id);
    }

    #[test]
    fn classifications_require_admin_and_category_deactivation_cascades_atomically(){
        let (store,_)=fixture();
        let category=ClassificationWrite{id:None,category_id:None,name:"Bebidas de prueba".into(),description:"Descripción".into()};
        assert!(store.save_category(1,&category).is_err());
        store.connection.borrow().execute("UPDATE app_user SET role='ADMIN' WHERE id=1",[]).unwrap();
        let category_id=store.save_category(1,&category).unwrap();
        let subcategory=ClassificationWrite{id:None,category_id:Some(category_id),name:"Agua".into(),description:"".into()};
        let subcategory_id=store.save_subcategory(1,&subcategory).unwrap();
        assert_eq!(store.list_categories(true).unwrap().iter().find(|c|c.id==category_id).unwrap().name,"Bebidas de prueba");
        assert_eq!(store.list_subcategories(category_id,true).unwrap()[0].id,subcategory_id);
        store.set_classification_active(1,"category",category_id,false).unwrap();
        assert!(!store.list_categories(true).unwrap().iter().find(|c|c.id==category_id).unwrap().active);
        assert!(!store.list_subcategories(category_id,true).unwrap()[0].active);
        assert!(store.list_subcategories(category_id,false).unwrap().is_empty());
        store.set_classification_active(1,"category",category_id,true).unwrap();
        assert!(store.list_categories(false).unwrap().iter().any(|c|c.id==category_id));
        assert!(!store.list_subcategories(category_id,false).unwrap().iter().any(|s|s.id==subcategory_id));
        store.set_classification_active(1,"subcategory",subcategory_id,true).unwrap();
        assert!(store.list_subcategories(category_id,false).unwrap().iter().any(|s|s.id==subcategory_id));
    }

    #[test]
    fn user_administration_hashes_passwords_audits_changes_and_protects_last_admin(){
        let(store,_)=fixture();store.connection.borrow().execute("UPDATE app_user SET role='ADMIN' WHERE id=1",[]).unwrap();
        let hash=hash_password("CorrectHorseBattery12!");assert!(verify_password("CorrectHorseBattery12!",&hash));
        let id=store.create_managed_user(1,"Ana","Pérez","ana.perez","CAJERO",&hash).unwrap();
        let backup_admin=store.create_managed_user(1,"Luis","Soto","luis.admin","ADMIN",&hash).unwrap();
        assert_eq!(store.list_managed_users(1,"ana",false).unwrap().len(),1);
        assert!(store.create_managed_user(1,"Ana","Dos","ANA.PEREZ","CAJERO",&hash).is_err());
        store.update_managed_user(1,id,"Ana María","Pérez","ana.perez","ENCARGADO").unwrap();
        store.set_managed_user_active(1,id,false).unwrap();
        assert!(store.list_managed_users(1,"",false).unwrap().iter().all(|u|u.id!=id));
        store.set_managed_user_active(1,id,true).unwrap();
        let reset=hash_password("NewCorrectHorseBattery34!");store.reset_managed_password(1,id,&reset).unwrap();
        assert!(store.authenticate("ana.perez","NewCorrectHorseBattery34!").unwrap().is_some());
        assert!(store.authenticate("ana.perez","CorrectHorseBattery12!").unwrap().is_none());
        let events=store.user_audit(1,id).unwrap();assert!(events.iter().any(|e|e.action=="PASSWORD_RESET"));assert!(events.iter().any(|e|e.action=="ROLE_CHANGE"));assert!(events.iter().all(|e|!e.details.contains(&reset)));
        assert!(store.set_managed_user_active(1,1,false).is_err());
        store.set_managed_user_active(1,backup_admin,false).unwrap();
        assert_eq!(store.connection.borrow().query_row("SELECT COUNT(*) FROM app_user WHERE role='ADMIN' AND active=1",[],|r|r.get::<_,i64>(0)).unwrap(),1);
        assert!(store.update_managed_user(1,1,"Cajero","Uno","caja","CAJERO").is_err());
    }

    #[test]
    fn x_report_is_persisted_without_closing_turn(){
        let (store,_)=fixture();
        let folio=store.create_x_report(1).unwrap();
        assert!(folio.starts_with("RUST-X-"));
        assert!(store.has_open_cash_session(1).unwrap());
        let connection=store.connection.borrow();
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_x_report",[],|r|r.get::<_,i64>(0)).unwrap(),1);
        assert_eq!(connection.query_row("SELECT COUNT(*) FROM cash_audit WHERE action='REPORT_X'",[],|r|r.get::<_,i64>(0)).unwrap(),1);
    }

    #[test]
    fn histories_return_sales_movements_and_z_reports(){
        let (store,cart)=fixture();
        store.checkout(&cart,1,"history-sale",&[cash_allocation(Money::from_cents(250),Money::from_cents(250))]).unwrap();
        let sales=store.list_sales_filtered(Some(1),None,None,20).unwrap();
        assert_eq!(sales.len(),1);
        assert_eq!(sales[0].item_count,1);
        store.connection.borrow().execute_batch("INSERT INTO app_setting(setting_key,setting_value) VALUES('business_name','Tienda <Central>'),('ticket_message','Gracias & vuelve'),('ticket_paper_format','58mm'),('ticket_show_cashier','false'),('ticket_show_folio','false'),('ticket_show_date_time','false'),('ticket_show_discounts','false');").unwrap();
        let ticket=store.export_ticket_html(sales[0].id).unwrap();
        let html=std::fs::read_to_string(&ticket).unwrap();
        assert!(html.contains("Tienda &lt;Central&gt;"));
        assert!(html.contains("Gracias &amp; vuelve"));
        assert!(html.contains("size:58mm auto"));
        assert!(!html.contains("Cajero: Cajero Uno"));
        assert!(!html.contains("Folio: RUST-"));
        assert!(html.contains("Agua"));
        assert!(html.contains("$2.50"));
        std::fs::remove_dir_all(ticket.parent().unwrap()).unwrap();
        assert_eq!(store.list_cash_movements(1,20).unwrap().len(),1);
        store.create_x_report(1).unwrap();
        assert_eq!(store.list_x_reports(1,true,20).unwrap().len(),1);
        store.close_cash_session(1,&cash_counts(250),"").unwrap();
        assert_eq!(store.list_z_reports(1,true,20).unwrap().len(),1);
        assert_eq!(store.list_z_reports(1,false,20).unwrap().len(),1);
    }

    #[test]
    fn sales_csv_has_bom_escaped_cells_and_cashier_scope(){
        let(store,cart)=fixture();store.checkout(&cart,1,"csv-report-sale",&[cash_allocation(Money::from_cents(250),Money::from_cents(250))]).unwrap();
        store.connection.borrow().execute("UPDATE sale SET sold_at='2026-04-02 12:00:00',cashier_name_snapshot='=formula,\"test\"'",[]).unwrap();
        let admin_path=store.export_sales_csv(1,Some("2026-04-02"),Some("2026-04-02")).unwrap();let admin_csv=std::fs::read(&admin_path).unwrap();assert!(admin_csv.starts_with(&[0xef,0xbb,0xbf]));let admin_csv=String::from_utf8(admin_csv).unwrap();assert!(admin_csv.contains("=formula"));assert!(admin_csv.contains("\"'=formula,\"\"test\"\"\""));assert!(admin_csv.contains("2.50"));
        store.connection.borrow().execute("INSERT INTO app_user(id,username,display_name,role,active,password_hash) VALUES(2,'otra','Otra','CAJERO',1,'')",[]).unwrap();let cashier_path=store.export_sales_csv(2,None,None).unwrap();let cashier_csv=std::fs::read_to_string(&cashier_path).unwrap();assert!(!cashier_csv.contains("RUST-"));
        std::fs::remove_file(admin_path).unwrap();std::fs::remove_file(cashier_path).unwrap();std::fs::remove_dir_all("data/reports").unwrap();
    }

    #[test]
    fn csv_cells_quote_delimiters_and_escape_spreadsheet_formulas(){
        assert_eq!(csv_cell("a,\"b\""),"\"a,\"\"b\"\"\"");assert_eq!(csv_cell("=1+1"),"'=1+1");assert_eq!(csv_cell(" -2"),"' -2");
    }

    #[test]
    fn period_sales_filters_dates_inclusively_and_checks_range_and_role(){
        let(store,cart)=fixture();for key in ["date-one","date-two"]{store.checkout(&cart,1,key,&[cash_allocation(Money::from_cents(250),Money::from_cents(250))]).unwrap();}
        store.checkout(&cart,1,"date-card",&[PaymentAllocation{method:PaymentMethod::Card,applied_amount:Money::from_cents(250),received_amount:Money::from_cents(250),reference:"CARD-1".into()}]).unwrap();
        store.connection.borrow().execute("UPDATE sale SET sold_at=CASE WHEN id=(SELECT MIN(id) FROM sale) THEN '2026-03-01 09:00:00' WHEN id=(SELECT MAX(id) FROM sale) THEN '2026-03-03 12:00:00' ELSE '2026-03-02 17:30:00' END",[]).unwrap();
        assert_eq!(store.sales_period(1,Some("2026-03-02"),Some("2026-03-02"),100).unwrap().len(),1);
        assert_eq!(store.sales_period(1,Some("2026-03-04"),None,100).unwrap().len(),0);
        assert!(store.sales_period(1,Some("2026-02-29"),None,100).is_err());
        assert!(store.sales_period(1,Some("2026-03-03"),Some("2026-03-02"),100).is_err());
        let daily_payment=store.sales_by_payment(1,Some("2026-03-02"),Some("2026-03-02")).unwrap();assert_eq!(daily_payment.len(),1);assert_eq!(daily_payment[0].payment_method,"CASH");assert_eq!(daily_payment[0].share_basis_points,10_000);
        let daily=store.sales_by_day(1,Some("2026-03-02"),Some("2026-03-02")).unwrap();assert_eq!(daily.len(),1);assert_eq!(daily[0].sales_count,1);assert_eq!(daily[0].units,"1");assert_eq!(daily[0].average_cents,250);
        store.connection.borrow().execute("UPDATE app_user SET role='ADMIN' WHERE id=1",[]).unwrap();assert_eq!(store.sales_period(1,None,None,100).unwrap().len(),3);let all=store.sales_by_payment(1,None,None).unwrap();assert_eq!(all.len(),2);assert_eq!(all.iter().map(|r|r.share_basis_points).sum::<i64>(),10_000);assert_eq!(all.iter().find(|r|r.payment_method=="CARD").unwrap().sales_count,1);assert_eq!(store.sales_by_day(1,None,None).unwrap().len(),3);
        store.connection.borrow().execute("UPDATE app_user SET role='CAJERO' WHERE id=1",[]).unwrap();store.connection.borrow().execute("INSERT INTO app_user(id,username,display_name,role,active,password_hash) VALUES(2,'otro','Otro','CAJERO',1,'')",[]).unwrap();assert!(store.sales_period(2,None,None,100).unwrap().is_empty());assert!(store.sales_by_payment(2,None,None).unwrap().is_empty());assert!(store.sales_by_day(2,None,None).unwrap().is_empty());
    }

    #[test]
    fn business_logo_is_embedded_only_from_managed_local_images(){
        let root=std::env::temp_dir().join(format!("bienestar-logo-{}",uuid::Uuid::new_v4()));
        let logo_dir=root.join("images/business");std::fs::create_dir_all(&logo_dir).unwrap();
        let bytes=STANDARD.decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADUlEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC").unwrap();
        std::fs::write(logo_dir.join("logo.png"),bytes).unwrap();
        assert!(business_logo_data_uri("images/business/logo.png",&root).starts_with("data:image/png;base64,"));
        assert!(business_logo_data_uri("../outside.png",&root).is_empty());
        assert!(business_logo_data_uri("images/business/missing.png",&root).is_empty());
        std::fs::remove_dir_all(root).unwrap();
    }

    #[test]
    fn active_users_and_supervisor_override_enforce_roles_and_audit() {
        let (store, _) = fixture();
        let hash = hash_password("Secret123!");
        store.connection.borrow().execute("UPDATE app_user SET password_hash=?1 WHERE id=1", [&hash]).unwrap();
        store.connection.borrow().execute("INSERT INTO app_user(id,username,display_name,role,active,password_hash,first_name,last_name) VALUES(2,'encargado','Encargado Uno','ENCARGADO',1,?1,'Encargado','Uno')", [&hash]).unwrap();
        store.connection.borrow().execute("INSERT INTO app_user(id,username,display_name,role,active,password_hash,first_name,last_name) VALUES(3,'admin','Admin Uno','ADMIN',1,?1,'Admin','Uno')", [&hash]).unwrap();
        let users = store.list_active_users().unwrap();
        assert_eq!(users.len(), 3);
        assert_eq!(users[0].role, "ADMIN");
        assert_eq!(users[1].role, "ENCARGADO");
        assert_eq!(users[2].role, "CAJERO");

        let auths = store.list_active_authorizers(1).unwrap();
        assert_eq!(auths.len(), 2);
        assert!(store.authorize_pos_override(1, "caja", "Secret123!", "CANCEL", "Motivo valido").is_err());
        assert!(store.authorize_pos_override(2, "encargado", "Secret123!", "CANCEL", "Auto").is_err());
        let approved = store.authorize_pos_override(1, "encargado", "Secret123!", "CANCEL", "Cliente canceló").unwrap();
        assert_eq!(approved.role, "ENCARGADO");
        let audit_count: i64 = store.connection.borrow().query_row("SELECT COUNT(*) FROM cash_audit WHERE action='POS_AUTH_CANCEL'", [], |r| r.get(0)).unwrap();
        assert_eq!(audit_count, 1);
    }

    #[test]
    fn cash_session_summary_and_movements_update_expected_cash() {
        let (store, _) = fixture();
        store.record_cash_movement(1, "CASH_IN", Money::from_cents(50000), "Fondo adicional", "REF-1").unwrap();
        store.record_cash_movement(1, "CASH_OUT", Money::from_cents(10000), "Retiro parcial", "REF-2").unwrap();
        store.record_cash_movement(1, "EXPENSE", Money::from_cents(5000), "Compra bolsas", "Insumos").unwrap();
        assert!(store.record_cash_movement(1, "CASH_OUT", Money::from_cents(999900), "Excede", "").is_err());
        let summary = store.current_cash_session_summary().unwrap().unwrap();
        assert_eq!(summary.cash_in_cents, 50000);
        assert_eq!(summary.cash_out_cents, 10000);
        assert_eq!(summary.expenses_cash_cents, 5000);
        assert_eq!(summary.expected_cash_cents, 35000);
        assert_eq!(store.list_session_movements(summary.id, 20).unwrap().len(), 3);
    }
}

package mx.com.bienestarpos.service;

import mx.com.bienestarpos.dao.impl.SqliteCashDao;
import mx.com.bienestarpos.interfaces.CashDao;
import mx.com.bienestarpos.model.CashMovement;
import mx.com.bienestarpos.model.CashMovementType;
import mx.com.bienestarpos.model.CashSession;
import mx.com.bienestarpos.model.CashSnapshot;
import mx.com.bienestarpos.model.CashXReport;
import mx.com.bienestarpos.model.CashCountLine;
import mx.com.bienestarpos.model.CashZReport;
import mx.com.bienestarpos.model.CashHistory;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.util.CurrentSession;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class CashService {
    private static final String DEFAULT_TERMINAL = "CAJA-1";
    private static final List<CashCountLine> DENOMINATIONS = List.of(
            new CashCountLine("B1000","Billete $1,000",new BigDecimal("1000.00"),0),
            new CashCountLine("B500","Billete $500",new BigDecimal("500.00"),0),
            new CashCountLine("B200","Billete $200",new BigDecimal("200.00"),0),
            new CashCountLine("B100","Billete $100",new BigDecimal("100.00"),0),
            new CashCountLine("B50","Billete $50",new BigDecimal("50.00"),0),
            new CashCountLine("B20","Billete $20",new BigDecimal("20.00"),0),
            new CashCountLine("M20","Moneda $20",new BigDecimal("20.00"),0),
            new CashCountLine("M10","Moneda $10",new BigDecimal("10.00"),0),
            new CashCountLine("M5","Moneda $5",new BigDecimal("5.00"),0),
            new CashCountLine("M2","Moneda $2",new BigDecimal("2.00"),0),
            new CashCountLine("M1","Moneda $1",new BigDecimal("1.00"),0),
            new CashCountLine("M050","Moneda $0.50",new BigDecimal("0.50"),0));
    private final CashDao cash;
    public CashService() { this(new SqliteCashDao()); }
    public CashService(CashDao cash) { this.cash = Objects.requireNonNull(cash); }

    public CashSession open(BigDecimal openingFund, String notes) {
        return open(openingFund,notes,List.of());
    }
    public CashSession open(BigDecimal openingFund, String notes,List<CashCountLine> openingCountLines) {
        AccessControlService.require(Permission.CASH_OPEN);
        BigDecimal amount = money(openingFund, true);
        List<CashCountLine> counts=validateOpeningCounts(openingFund,openingCountLines);
        return cash.openSession(CurrentSession.requireUser().id(), DEFAULT_TERMINAL, amount, text(notes, 500), LocalDateTime.now(),counts);
    }
    public String terminalCode(){return DEFAULT_TERMINAL;}
    public Optional<CashSession> current() { AccessControlService.require(Permission.CASH_X_READ); return cash.findOpenSession(DEFAULT_TERMINAL); }
    public Optional<CashSession> currentForCurrentUser() {
        var user=CurrentSession.requireUser();
        return current().map(session->{
            if(session.openedBy()!=user.id()) throw new IllegalStateException(
                    "La caja "+session.terminalCode()+" ya está abierta por "+session.cashierName()+" ("+session.folio()+").");
            return session;
        });
    }
    public Optional<CashSnapshot> snapshot() {
        AccessControlService.require(Permission.CASH_X_READ);
        Optional<CashSession> current = cash.findOpenSession(DEFAULT_TERMINAL);
        if (current.isEmpty()) return Optional.empty();
        List<CashMovement> movements = cash.findMovements(current.get().id());
        BigDecimal sales = sum(movements,CashMovementType.SALE), in=sum(movements,CashMovementType.CASH_IN),
                out=sum(movements,CashMovementType.CASH_OUT), expenses=movements.stream().filter(m->m.type()==CashMovementType.EXPENSE&&m.expensePaidCash()).map(CashMovement::amount).reduce(BigDecimal.ZERO,BigDecimal::add),
                refunds=sum(movements,CashMovementType.REFUND);
        BigDecimal expected=current.get().openingFund().add(sales).add(in).subtract(out).subtract(expenses).subtract(refunds).setScale(2,RoundingMode.HALF_UP);
        return Optional.of(new CashSnapshot(current.get(),sales,in,out,expenses,refunds,expected,
                movements.stream().filter(m->m.type()==CashMovementType.SALE).count(),
                movements.stream().filter(m->m.type()==CashMovementType.CASH_IN).count(),
                movements.stream().filter(m->m.type()==CashMovementType.CASH_OUT).count(),
                movements.stream().filter(m->m.type()==CashMovementType.EXPENSE).count(),
                movements.stream().filter(m->m.type()==CashMovementType.REFUND).count(),movements));
    }
    public List<CashCountLine> denominations(){return DENOMINATIONS;}

    private List<CashCountLine> validateOpeningCounts(BigDecimal openingFund,List<CashCountLine> lines){
        if(lines==null||lines.isEmpty())return List.of();
        var allowed=DENOMINATIONS.stream().collect(java.util.stream.Collectors.toMap(CashCountLine::denominationCode,line->line));
        var seen=new java.util.HashSet<String>();var normalized=new java.util.ArrayList<CashCountLine>();BigDecimal total=BigDecimal.ZERO.setScale(2);
        for(CashCountLine line:lines){
            if(line==null||line.denominationCode()==null||!seen.add(line.denominationCode()))throw new IllegalArgumentException("El desglose contiene denominaciones duplicadas o inválidas.");
            CashCountLine canonical=allowed.get(line.denominationCode());
            if(canonical==null||line.value()==null||line.value().compareTo(canonical.value())!=0||line.quantity()<0)throw new IllegalArgumentException("El desglose contiene una denominación o cantidad inválida.");
            CashCountLine valid=new CashCountLine(canonical.denominationCode(),canonical.label(),canonical.value(),line.quantity());normalized.add(valid);total=total.add(valid.subtotal());
        }
        if(total.compareTo(money(openingFund,true))!=0)throw new IllegalArgumentException("El fondo inicial debe coincidir con el desglose de denominaciones.");
        return List.copyOf(normalized);
    }
    public CashMovement cashIn(BigDecimal amount,String concept,String notes){return movement(CashMovementType.CASH_IN,amount,concept,"","",notes,true);}
    public CashMovement cashOut(BigDecimal amount,String concept,String notes){return movement(CashMovementType.CASH_OUT,amount,concept,"","",notes,true);}
    public CashMovement expense(BigDecimal amount,String concept,String notes,boolean paidCash){return expense(amount,concept,"Otros","",notes,paidCash);}
    public CashMovement expense(BigDecimal amount,String concept,String category,String reference,String notes,boolean paidCash){return movement(CashMovementType.EXPENSE,amount,concept,textRequired(category,80),text(reference,120),notes,paidCash);}
    public List<CashMovement> movements(long sessionId){AccessControlService.require(Permission.CASH_X_READ);requireSessionScope(sessionId);return cash.findMovements(sessionId);}
    public CashXReport cutX(){
        AccessControlService.require(Permission.CASH_X_READ);
        var user=CurrentSession.requireUser();var state=snapshot().orElseThrow(()->new IllegalStateException("No hay una caja abierta para generar corte X."));
        var sales=cash.findSalesSummary(state.session().id());LocalDateTime at=LocalDateTime.now();
        return cash.createXReport(state.session().id(),user.id(),at,xSnapshotJson(state,sales,at));
    }
    public List<CashXReport> xReports(long sessionId){AccessControlService.require(Permission.CASH_X_READ);requireSessionScope(sessionId);return cash.findXReports(sessionId);}
    public CashZReport closeZ(List<CashCountLine> counts,String notes){
        AccessControlService.require(Permission.CASH_Z_CLOSE);var user=CurrentSession.requireUser();var state=snapshot().orElseThrow(()->new IllegalStateException("No hay una caja abierta para cerrar."));
        if(counts==null||counts.isEmpty())throw new IllegalArgumentException("Captura el conteo de efectivo por denominación.");
        java.util.HashSet<String> codes=new java.util.HashSet<>();BigDecimal counted=BigDecimal.ZERO.setScale(2);
        for(CashCountLine line:counts){if(line==null||line.denominationCode()==null||line.denominationCode().isBlank()||!codes.add(line.denominationCode())||line.label()==null||line.label().isBlank()||line.value()==null||line.value().signum()<=0||line.value().scale()>2||line.quantity()<0||line.quantity()>100000)throw new IllegalArgumentException("El arqueo contiene una denominación o cantidad inválida.");counted=counted.add(line.subtotal());}
        counted=counted.setScale(2,RoundingMode.UNNECESSARY);String closingNotes=text(notes,1000);
        if(state.expectedCash().compareTo(counted)!=0&&closingNotes.isBlank())throw new IllegalArgumentException("Describe la diferencia de efectivo antes de cerrar el turno.");
        var sales=cash.findSalesSummary(state.session().id());LocalDateTime at=LocalDateTime.now();
        return cash.closeZ(state.session().id(),user.id(),at,state.expectedCash(),state.movements().size(),counted,closingNotes,counts,zSnapshotJson(state,sales,at,counted,closingNotes,counts));
    }
    public CashHistory history(){Long userId=null;if(!AccessControlService.allows(Permission.CASH_HISTORY_ALL)){AccessControlService.require(Permission.CASH_HISTORY_OWN);userId=CurrentSession.requireUser().id();}return new CashHistory(cash.findXReportsForUser(userId),cash.findZReports(userId));}
    private CashMovement movement(CashMovementType type,BigDecimal amount,String concept,String category,String reference,String notes,boolean paidCash){
        AccessControlService.require(Permission.CASH_MOVEMENT);var session=CurrentSession.requireUser();
        return cash.recordMovement(currentSessionId(),session.id(),type,money(amount,false),textRequired(concept,200),category,reference,text(notes,500),paidCash,LocalDateTime.now());
    }
    private long currentSessionId(){return cash.findOpenSession(DEFAULT_TERMINAL).orElseThrow(()->new IllegalStateException("No hay una caja abierta.")).id();}
    private void requireSessionScope(long sessionId){if(sessionId<=0)throw new IllegalArgumentException("Turno inválido.");var session=cash.findSession(sessionId).orElseThrow(()->new IllegalArgumentException("El turno solicitado no existe."));if(!AccessControlService.allows(Permission.CASH_HISTORY_ALL)&&session.openedBy()!=CurrentSession.requireUser().id())throw new SecurityException("No tienes permiso para consultar turnos de otros usuarios.");}
    private BigDecimal sum(List<CashMovement> values,CashMovementType type){return values.stream().filter(m->m.type()==type).map(CashMovement::amount).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,RoundingMode.HALF_UP);}
    private String xSnapshotJson(CashSnapshot c,mx.com.bienestarpos.model.CashSalesSummary s,LocalDateTime at){
        StringBuilder out=new StringBuilder("{\"folioTurno\":\"").append(json(c.session().folio())).append("\",\"cajero\":\"").append(json(c.session().cashierName())).append("\",\"apertura\":\"").append(c.session().openedAt()).append("\",\"corteAt\":\"").append(at).append("\",\"duracionSegundos\":").append(java.time.Duration.between(c.session().openedAt(),at).getSeconds()).append(",\"fondoInicial\":").append(c.session().openingFund().toPlainString()).append(",\"totalVentas\":").append(s.totalSales().toPlainString()).append(",\"numeroVentas\":").append(s.saleCount()).append(",\"ventasEfectivo\":").append(s.cashSales().toPlainString()).append(",\"ventasTarjeta\":").append(s.cardSales().toPlainString()).append(",\"ventasTransferencia\":").append(s.transferSales().toPlainString()).append(",\"descuentos\":").append(s.discounts().toPlainString()).append(",\"entradas\":").append(c.cashIn().toPlainString()).append(",\"numeroEntradas\":").append(c.cashInCount()).append(",\"retiros\":").append(c.cashOut().toPlainString()).append(",\"numeroRetiros\":").append(c.cashOutCount()).append(",\"gastosEfectivo\":").append(c.cashExpenses().toPlainString()).append(",\"numeroGastos\":").append(c.expenseCount()).append(",\"devolucionesEfectivo\":").append(c.cashRefunds().toPlainString()).append(",\"numeroDevoluciones\":").append(c.refundCount()).append(",\"efectivoEsperado\":").append(c.expectedCash().toPlainString()).append(",\"movimientos\":[");
        for(int i=0;i<c.movements().size();i++){var m=c.movements().get(i);if(i>0)out.append(',');out.append("{\"tipo\":\"").append(m.type()).append("\",\"importe\":").append(m.amount().toPlainString()).append(",\"fecha\":\"").append(m.occurredAt()).append("\",\"concepto\":\"").append(json(m.concept())).append("\",\"categoria\":\"").append(json(m.expenseCategory())).append("\",\"referencia\":\"").append(json(m.reference())).append("\"}");}
        return out.append("]}").toString();
    }
    private String json(String value){return value.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r");}
    private String zSnapshotJson(CashSnapshot state,mx.com.bienestarpos.model.CashSalesSummary sales,LocalDateTime at,BigDecimal counted,String notes,List<CashCountLine> lines){
        String base=xSnapshotJson(state,sales,at);StringBuilder out=new StringBuilder(base.substring(0,base.length()-1)).append(",\"efectivoContado\":").append(counted.toPlainString()).append(",\"diferencia\":").append(counted.subtract(state.expectedCash()).toPlainString()).append(",\"observaciones\":\"").append(json(notes)).append("\",\"arqueo\":[");
        for(int i=0;i<lines.size();i++){var line=lines.get(i);if(i>0)out.append(',');out.append("{\"denominacion\":\"").append(json(line.label())).append("\",\"valor\":").append(line.value().toPlainString()).append(",\"cantidad\":").append(line.quantity()).append(",\"subtotal\":").append(line.subtotal().toPlainString()).append('}');}
        return out.append("]}").toString();
    }
    private BigDecimal money(BigDecimal amount,boolean allowZero){if(amount==null||amount.scale()>2||amount.precision()>14||(allowZero?amount.signum()<0:amount.signum()<=0))throw new IllegalArgumentException(allowZero?"El fondo inicial debe ser igual o mayor que cero.":"El importe debe ser mayor que cero.");return amount.setScale(2,RoundingMode.UNNECESSARY);}
    private String textRequired(String value,int max){String normalized=text(value,max);if(normalized.length()<3)throw new IllegalArgumentException("Escribe un concepto de al menos 3 caracteres.");return normalized;}
    private String text(String value,int max){String result=value==null?"":value.trim();if(result.length()>max)throw new IllegalArgumentException("El texto excede el máximo permitido de "+max+" caracteres.");return result;}
}

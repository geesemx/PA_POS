package mx.com.bienestarpos.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.layout.Priority;
import javafx.stage.FileChooser;
import javafx.print.PrinterJob;
import mx.com.bienestarpos.model.CashMovement;
import mx.com.bienestarpos.model.CashMovementType;
import mx.com.bienestarpos.model.CashCountLine;
import mx.com.bienestarpos.service.CashService;
import mx.com.bienestarpos.util.CurrentSession;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class CashController {
    @FXML private Label statusLabel, cashierLabel, openedLabel, openingFundLabel, salesLabel, cashInLabel,
            cashOutLabel, expensesLabel, refundsLabel, expectedLabel, feedbackLabel;
    @FXML private Button openButton, cashInButton, cashOutButton, expenseButton, cutXButton, cutZButton;
    @FXML private ListView<String> movementsList;
    private final CashService service = new CashService();
    private final NumberFormat money = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"));
    private final DateTimeFormatter dateTime = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML private void initialize() { cashierLabel.setText(CurrentSession.requireUser().displayName()); refresh(); }

    @FXML private void refresh() {
        try {
            var snapshot = service.snapshot();
            boolean open = snapshot.isPresent();
            openButton.setDisable(open); cashInButton.setDisable(!open); cashOutButton.setDisable(!open); expenseButton.setDisable(!open); cutXButton.setDisable(!open); cutZButton.setDisable(!open);
            if (snapshot.isEmpty()) {
                statusLabel.setText("Caja cerrada"); openedLabel.setText("—"); openingFundLabel.setText(money.format(BigDecimal.ZERO));
                salesLabel.setText(money.format(BigDecimal.ZERO)); cashInLabel.setText(money.format(BigDecimal.ZERO)); cashOutLabel.setText(money.format(BigDecimal.ZERO));
                expensesLabel.setText(money.format(BigDecimal.ZERO)); refundsLabel.setText(money.format(BigDecimal.ZERO)); expectedLabel.setText(money.format(BigDecimal.ZERO));
                movementsList.setItems(FXCollections.observableArrayList()); return;
            }
            var value=snapshot.orElseThrow(); var session=value.session(); cashierLabel.setText(session.cashierName());
            statusLabel.setText("Turno abierto · "+session.folio()); openedLabel.setText(session.openedAt().format(dateTime));
            openingFundLabel.setText(money.format(session.openingFund())); salesLabel.setText(money.format(value.cashSales()));
            cashInLabel.setText(money.format(value.cashIn())); cashOutLabel.setText(money.format(value.cashOut()));
            expensesLabel.setText(money.format(value.cashExpenses())); refundsLabel.setText(money.format(value.cashRefunds())); expectedLabel.setText(money.format(value.expectedCash()));
            movementsList.setItems(FXCollections.observableArrayList(value.movements().reversed().stream().map(this::movementLine).toList()));
            feedbackLabel.setText("");
        } catch (RuntimeException e) { feedbackLabel.setText(e.getMessage()); }
    }

    @FXML private void openCash() {
        TextField amount=new TextField("0.00");amount.setPromptText("0.00");TextArea notes=new TextArea();notes.setPromptText("Observaciones opcionales");notes.setPrefRowCount(2);
        GridPane form=new GridPane();form.setHgap(10);form.setVgap(10);form.addRow(0,new Label("Fondo inicial ($)"),amount);form.addRow(1,new Label("Observaciones"),notes);
        Label error=new Label();error.getStyleClass().add("error-text");
        VBox content=new VBox(8,form,error);
        Dialog<ButtonType> dialog=formDialog("Abrir caja",content,"Confirmar apertura");
        ButtonType confirmType=dialog.getDialogPane().getButtonTypes().getFirst();
        Button confirmButton=(Button)dialog.getDialogPane().lookupButton(confirmType);
        confirmButton.addEventFilter(javafx.event.ActionEvent.ACTION,event->{
            event.consume();
            try{
                service.open(parse(amount.getText()),notes.getText());
                dialog.setResult(confirmType);
                dialog.close();
                refresh();
            }catch(RuntimeException failure){
                error.setText(failure.getMessage()==null?"No se pudo abrir la caja.":failure.getMessage());
                amount.requestFocus();
            }
        });
        dialog.showAndWait();
    }
    @FXML private void cashIn(){movementDialog(CashMovementType.CASH_IN,"Entrada de efectivo");}
    @FXML private void cashOut(){movementDialog(CashMovementType.CASH_OUT,"Retiro de efectivo");}
    @FXML private void expense(){movementDialog(CashMovementType.EXPENSE,"Gasto de caja");}
    @FXML private void cutX(){try{var report=service.cutX();var dialog=new Alert(Alert.AlertType.INFORMATION,"El turno sigue abierto y puede continuar operando.",ButtonType.OK);dialog.initOwner(statusLabel.getScene().getWindow());dialog.setTitle("Corte X generado");dialog.setHeaderText(report.folio());TextArea snapshot=new TextArea(report.snapshotJson());snapshot.setEditable(false);snapshot.setWrapText(false);snapshot.setPrefColumnCount(70);snapshot.setPrefRowCount(16);dialog.getDialogPane().setContent(snapshot);dialog.showAndWait();refresh();}catch(RuntimeException e){feedbackLabel.setText(e.getMessage());}}
    @FXML private void cutZ(){
        var state=service.snapshot();if(state.isEmpty()){feedbackLabel.setText("No hay turno abierto.");return;}
        var denominations=service.denominations();var fields=new java.util.ArrayList<TextField>();
        VBox rows=new VBox(6);Label countedLabel=new Label();Label error=new Label();error.getStyleClass().add("error-text");
        Runnable updateCount=()->{
            BigDecimal total=BigDecimal.ZERO.setScale(2);
            for(int i=0;i<fields.size();i++){
                try{total=total.add(denominations.get(i).value().multiply(new BigDecimal(fields.get(i).getText().isBlank()?"0":fields.get(i).getText())));}
                catch(NumberFormatException ignored){/* TextFormatter prevents nonnumeric input. */}
            }
            countedLabel.setText("Total contado: "+money.format(total));
        };
        for(var denomination:denominations){
            TextField quantity=new TextField("0");quantity.setPrefWidth(90);
            quantity.setTextFormatter(new TextFormatter<String>(change->change.getControlNewText().matches("\\d{0,6}")?change:null));
            quantity.textProperty().addListener((observable,oldValue,newValue)->updateCount.run());fields.add(quantity);
            rows.getChildren().add(new HBox(10,new Label(denomination.label()),new Label(money.format(denomination.value())),quantity,new Label("pzas.")));
        }
        updateCount.run();
        TextArea notes=new TextArea();notes.setPromptText("Obligatorio si existe sobrante o faltante");notes.setPrefRowCount(2);
        javafx.scene.control.ScrollPane scroll=new javafx.scene.control.ScrollPane(rows);scroll.setFitToWidth(true);scroll.setPrefViewportHeight(330);
        VBox content=new VBox(10,new Label("Turno "+state.get().session().folio()+" · Esperado: "+money.format(state.get().expectedCash())),new HBox(10,new Label("Denominación"),new Label("Valor"),new Label("Cantidad")),scroll,countedLabel,new Label("Observaciones de diferencia"),notes,error);
        Dialog<ButtonType> dialog=formDialog("Arqueo y corte Z",content,"Continuar al cierre");
        ButtonType continueType=dialog.getDialogPane().getButtonTypes().getFirst();
        Button continueButton=(Button)dialog.getDialogPane().lookupButton(continueType);
        continueButton.addEventFilter(javafx.event.ActionEvent.ACTION,event->{
            event.consume();error.setText("");
            try{
                var entered=new java.util.ArrayList<CashCountLine>();BigDecimal counted=BigDecimal.ZERO.setScale(2);
                for(int i=0;i<denominations.size();i++){
                    int qty=Integer.parseInt(fields.get(i).getText().isBlank()?"0":fields.get(i).getText());
                    var denomination=denominations.get(i);var line=new CashCountLine(denomination.denominationCode(),denomination.label(),denomination.value(),qty);
                    entered.add(line);counted=counted.add(line.subtotal());
                }
                BigDecimal difference=counted.subtract(state.get().expectedCash());
                if(difference.signum()!=0&&notes.getText().isBlank()){
                    error.setText("Describe la diferencia de "+money.format(difference)+" para continuar.");notes.requestFocus();return;
                }
                Alert confirm=new Alert(Alert.AlertType.CONFIRMATION,"Esperado: "+money.format(state.get().expectedCash())+"\nContado: "+money.format(counted)+"\nDiferencia: "+money.format(difference)+"\n\nEl cierre es definitivo.",ButtonType.CANCEL,ButtonType.OK);
                confirm.initOwner(statusLabel.getScene().getWindow());confirm.setTitle("Confirmar cierre Z");confirm.setHeaderText("Se cerrará "+state.get().session().folio());
                if(confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty())return;
                var report=service.closeZ(entered,notes.getText());dialog.setResult(continueType);dialog.close();
                Alert done=new Alert(Alert.AlertType.INFORMATION,"Esperado: "+money.format(report.expectedCash())+"\nContado: "+money.format(report.countedCash())+"\nDiferencia: "+money.format(report.difference()),ButtonType.OK);
                done.initOwner(statusLabel.getScene().getWindow());done.setTitle("Corte Z completado");done.setHeaderText(report.folio());done.showAndWait();refresh();
            }catch(RuntimeException ex){error.setText(ex.getMessage()==null?"No se pudo completar el corte Z.":ex.getMessage());}
        });
        dialog.showAndWait();
    }
    @FXML private void history(){
        try{
            var history=service.history();TableView<mx.com.bienestarpos.model.CashXReport> xTable=new TableView<>(FXCollections.observableArrayList(history.xReports()));
            TableColumn<mx.com.bienestarpos.model.CashXReport,String> xFolio=column("Folio",r->r.folio()),xDate=column("Fecha",r->r.createdAt().format(dateTime));xTable.getColumns().setAll(xFolio,xDate);xTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
            TableView<mx.com.bienestarpos.model.CashZReport> zTable=new TableView<>(FXCollections.observableArrayList(history.zReports()));
            TableColumn<mx.com.bienestarpos.model.CashZReport,String> zFolio=column("Corte Z",r->r.folio()),zSession=column("Turno",mx.com.bienestarpos.model.CashZReport::sessionFolio),zCashier=column("Cajero",mx.com.bienestarpos.model.CashZReport::cashierName),zDate=column("Cierre",r->r.closedAt().format(dateTime)),zExpected=column("Esperado",r->money.format(r.expectedCash())),zCounted=column("Contado",r->money.format(r.countedCash())),zDiff=column("Diferencia",r->money.format(r.difference()));zTable.getColumns().setAll(zFolio,zSession,zCashier,zDate,zExpected,zCounted,zDiff);zTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
            TextArea detail=new TextArea("Selecciona un corte para consultar su snapshot persistido.");detail.setEditable(false);detail.setWrapText(false);detail.setPrefRowCount(16);
            xTable.getSelectionModel().selectedItemProperty().addListener((o,old,value)->{if(value!=null){zTable.getSelectionModel().clearSelection();detail.setText(value.snapshotJson());}});
            zTable.getSelectionModel().selectedItemProperty().addListener((o,old,value)->{if(value!=null){xTable.getSelectionModel().clearSelection();detail.setText(value.snapshotJson());}});
            TabPane tabs=new TabPane(new Tab("Cortes X ("+history.xReports().size()+")",xTable),new Tab("Cortes Z ("+history.zReports().size()+")",zTable));tabs.getTabs().forEach(t->t.setClosable(false));
            Button export=new Button("Exportar HTML imprimible"),print=new Button("Imprimir detalle");export.getStyleClass().add("secondary-button");print.getStyleClass().add("secondary-button");Label feedback=new Label();feedback.getStyleClass().add("error-text");
            export.setOnAction(e->{var chooser=new FileChooser();chooser.setTitle("Exportar corte");chooser.setInitialFileName("corte-caja.html");chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("HTML imprimible","*.html"));var file=chooser.showSaveDialog(statusLabel.getScene().getWindow());if(file!=null)try{java.nio.file.Files.writeString(file.toPath(),html(detail.getText()),java.nio.charset.StandardCharsets.UTF_8);feedback.setText("Reporte guardado.");}catch(Exception ex){feedback.setText("No se pudo exportar: "+ex.getMessage());}});
            print.setOnAction(e->{PrinterJob job=PrinterJob.createPrinterJob();if(job==null){feedback.setText("No hay una impresora disponible.");return;}if(job.showPrintDialog(statusLabel.getScene().getWindow())){if(job.printPage(detail)){job.endJob();feedback.setText("Corte enviado a impresión.");}else{job.cancelJob();feedback.setText("No se pudo imprimir el corte.");}}});
            HBox actions=new HBox(8,export,print,feedback);HBox.setHgrow(feedback,Priority.ALWAYS);VBox content=new VBox(8,tabs,detail,actions);content.setPrefSize(850,560);
            Dialog<ButtonType>d=new Dialog<>();d.initOwner(statusLabel.getScene().getWindow());d.setTitle("Historial de cortes");d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);d.getDialogPane().setContent(content);d.showAndWait();
        }catch(RuntimeException e){feedbackLabel.setText(e.getMessage());}
    }

    private void movementDialog(CashMovementType type,String title){
        TextField amount=new TextField();amount.setPromptText("0.00");TextField concept=new TextField();concept.setPromptText("Concepto o motivo");TextField reference=new TextField();reference.setPromptText("Referencia opcional / comprobante");ComboBox<String> category=new ComboBox<>(FXCollections.observableArrayList("Insumos","Transporte","Operación","Otros"));category.getSelectionModel().select("Otros");TextArea notes=new TextArea();notes.setPromptText("Observaciones");notes.setPrefRowCount(2);
        CheckBox paidCash=new CheckBox("Pagado en efectivo desde caja");paidCash.setSelected(true);paidCash.setVisible(type==CashMovementType.EXPENSE);paidCash.setManaged(type==CashMovementType.EXPENSE);
        GridPane form=new GridPane();form.setHgap(10);form.setVgap(10);form.addRow(0,new Label("Importe ($)"),amount);form.addRow(1,new Label(type==CashMovementType.CASH_OUT?"Motivo":"Concepto"),concept);if(type==CashMovementType.EXPENSE){form.addRow(2,new Label("Categoría"),category);form.addRow(3,new Label("Referencia / comprobante"),reference);form.addRow(4,new Label("Observaciones"),notes);form.add(paidCash,1,5);}else{form.addRow(2,new Label("Observaciones"),notes);}
        Dialog<ButtonType> dialog=formDialog(title,form,"Guardar movimiento");
        dialog.showAndWait().filter(ButtonType.OK::equals).ifPresent(ignored->{try{BigDecimal value=parse(amount.getText());switch(type){case CASH_IN->service.cashIn(value,concept.getText(),notes.getText());case CASH_OUT->service.cashOut(value,concept.getText(),notes.getText());case EXPENSE->service.expense(value,concept.getText(),category.getValue(),reference.getText(),notes.getText(),paidCash.isSelected());default->throw new IllegalArgumentException("Movimiento no disponible.");}refresh();}catch(RuntimeException e){feedbackLabel.setText(e.getMessage());}});
    }
    private Dialog<ButtonType> formDialog(String title,javafx.scene.Node form,String submit){Dialog<ButtonType>d=new Dialog<>();d.initOwner(statusLabel.getScene().getWindow());d.setTitle(title);d.getDialogPane().getButtonTypes().addAll(new ButtonType(submit,ButtonBar.ButtonData.OK_DONE),ButtonType.CANCEL);d.getDialogPane().setContent(form);return d;}
    private BigDecimal parse(String text){try{return new BigDecimal(text==null?"":text.trim().replace(',','.'));}catch(NumberFormatException e){throw new IllegalArgumentException("Escribe un importe válido.");}}
    private String movementLine(CashMovement m){String sign=switch(m.type()){case OPENING,CASH_IN,SALE,CASH_ADJUSTMENT->"+";case CASH_OUT,REFUND->"−";case EXPENSE->m.expensePaidCash()?"−":"·";};return m.occurredAt().format(dateTime)+"  "+m.type()+"  "+sign+money.format(m.amount())+"  "+m.concept()+(m.expenseCategory().isBlank()?"":" · "+m.expenseCategory())+(m.reference().isBlank()?"":" · "+m.reference());}
    private <T> TableColumn<T,String> column(String title,java.util.function.Function<T,String> value){TableColumn<T,String>c=new TableColumn<>(title);c.setCellValueFactory(cell->new javafx.beans.property.SimpleStringProperty(value.apply(cell.getValue())));return c;}
    private String html(String body){return "<!doctype html><html><head><meta charset=\"utf-8\"><title>Corte de caja</title><style>body{font-family:monospace;margin:24px;color:#17243a}pre{white-space:pre-wrap;word-break:break-word}h1{font:700 20px sans-serif}@media print{button{display:none}}</style></head><body><h1>BIENESTARPOS · Corte de caja</h1><pre>"+body.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")+"</pre></body></html>";}
}

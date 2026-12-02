package mx.com.bienestarpos.controller;

import javafx.collections.FXCollections;
import javafx.application.Platform;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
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
    @FXML
    private Label statusLabel, cashierLabel, openedLabel, openingFundLabel, salesLabel, cashInLabel,
            cashOutLabel, expensesLabel, refundsLabel, expectedLabel, feedbackLabel;
    @FXML
    private Button openButton, cashInButton, cashOutButton, expenseButton, cutXButton, cutZButton, shiftChangeButton;
    @FXML
    private ListView<String> movementsList;
    private final CashService service = new CashService();
    private final NumberFormat money = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"));
    private final DateTimeFormatter dateTime = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML
    private void initialize() {
        cashierLabel.setText(CurrentSession.requireUser().displayName());
        refresh();
    }

    @FXML
    private void refresh() {
        try {
            var snapshot = service.snapshot();
            boolean open = snapshot.isPresent();
            openButton.setDisable(open);
            cashInButton.setDisable(!open);
            cashOutButton.setDisable(!open);
            expenseButton.setDisable(!open);
            cutXButton.setDisable(!open);
            cutZButton.setDisable(!open);
            shiftChangeButton.setDisable(!open);
            if (snapshot.isEmpty()) {
                statusLabel.setText("Caja cerrada");
                openedLabel.setText("—");
                openingFundLabel.setText(money.format(BigDecimal.ZERO));
                salesLabel.setText(money.format(BigDecimal.ZERO));
                cashInLabel.setText(money.format(BigDecimal.ZERO));
                cashOutLabel.setText(money.format(BigDecimal.ZERO));
                expensesLabel.setText(money.format(BigDecimal.ZERO));
                refundsLabel.setText(money.format(BigDecimal.ZERO));
                expectedLabel.setText(money.format(BigDecimal.ZERO));
                movementsList.setItems(FXCollections.observableArrayList());
                return;
            }
            var value = snapshot.orElseThrow();
            var session = value.session();
            cashierLabel.setText(session.cashierName());
            statusLabel.setText("Turno abierto · " + session.folio());
            openedLabel.setText(session.openedAt().format(dateTime));
            openingFundLabel.setText(money.format(session.openingFund()));
            salesLabel.setText(money.format(value.cashSales()));
            cashInLabel.setText(money.format(value.cashIn()));
            cashOutLabel.setText(money.format(value.cashOut()));
            expensesLabel.setText(money.format(value.cashExpenses()));
            refundsLabel.setText(money.format(value.cashRefunds()));
            expectedLabel.setText(money.format(value.expectedCash()));
            movementsList.setItems(FXCollections
                    .observableArrayList(value.movements().reversed().stream().map(this::movementLine).toList()));
            feedbackLabel.setText("");
        } catch (RuntimeException e) {
            feedbackLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void openCash() {
        var denominations = service.denominations();
        var fields = new java.util.ArrayList<TextField>();
        TextField amount = new TextField("0.00");
        amount.setPromptText("0.00");
        amount.getStyleClass().add("cash-opening-amount");
        Label countTotal = new Label("Total por denominación: " + money.format(BigDecimal.ZERO));
        Label difference = new Label("Diferencia frente al fondo: " + money.format(BigDecimal.ZERO));
        Label error = new Label();
        error.getStyleClass().add("error-text");
        VBox rows = new VBox(6);
        Runnable updateOpeningTotal = () -> {
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            try {
                for (int i = 0; i < fields.size(); i++) {
                    String raw = fields.get(i).getText().trim();
                    int quantity = raw.isEmpty() ? 0 : Integer.parseInt(raw);
                    total = total.add(denominations.get(i).value().multiply(BigDecimal.valueOf(quantity)));
                }
                countTotal.setText("Total por denominación: " + money.format(total));
                BigDecimal declared = parseMoney(amount.getText());
                difference.setText("Diferencia frente al fondo: " + money.format(declared.subtract(total)));
                error.setText("");
            } catch (IllegalArgumentException | ArithmeticException invalid) {
                countTotal.setText("Total por denominación: no disponible");
                difference.setText("Diferencia frente al fondo: no disponible");
                error.setText(invalid.getMessage() == null ? "Revisa las cantidades y el fondo inicial."
                        : invalid.getMessage());
            }
        };
        for (var denomination : denominations) {
            TextField quantity = new TextField();
            quantity.setPromptText("0");
            quantity.setPrefWidth(82);
            quantity.setTextFormatter(new TextFormatter<String>(
                    change -> change.getControlNewText().matches("\\d{0,6}") ? change : null));
            quantity.textProperty().addListener((o, oldValue, newValue) -> updateOpeningTotal.run());
            fields.add(quantity);
            rows.getChildren().add(new HBox(10, new Label(denomination.label()),
                    new Label(money.format(denomination.value())), quantity, new Label("pzas.")));
        }
        amount.textProperty().addListener((o, oldValue, newValue) -> updateOpeningTotal.run());
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(250);
        TextArea notes = new TextArea();
        notes.setPromptText("Observaciones opcionales");
        notes.setPrefRowCount(2);
        Label openingInfo = new Label();
        openingInfo.getStyleClass().add("cash-opening-info");
        Runnable updateOpeningInfo = () -> openingInfo.setText(
                "Cajero: " + CurrentSession.requireUser().displayName() + "   ·   Caja: " + service.terminalCode()
                        + "   ·   Nuevo turno   ·   " + java.time.LocalDateTime.now().format(dateTime));
        updateOpeningInfo.run();
        Timeline headerClock = new Timeline(
                new KeyFrame(javafx.util.Duration.seconds(1), event -> updateOpeningInfo.run()));
        headerClock.setCycleCount(Timeline.INDEFINITE);
        headerClock.play();
        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.addRow(0, new Label("Fondo inicial en efectivo ($)"), amount);
        form.addRow(1, new Label("Observaciones"), notes);
        HBox quickAmounts = new HBox(8);
        quickAmounts.getStyleClass().add("cash-opening-quick-amounts");
        for (String preset : java.util.List.of("500", "1000", "1500", "2000")) {
            Button quick = new Button("$" + java.text.NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-MX"))
                    .format(Integer.parseInt(preset)));
            quick.getStyleClass().add("secondary-button");
            quick.setOnAction(event -> {
                amount.setText(preset + ".00");
                amount.requestFocus();
                amount.positionCaret(amount.getText().length());
            });
            quickAmounts.getChildren().add(quick);
        }
        VBox content = new VBox(8, new Label("Apertura de Caja"), openingInfo, form, quickAmounts,
                new Label("Desglose opcional por billetes y monedas"), scroll, countTotal, difference, error);
        updateOpeningTotal.run();
        Dialog<ButtonType> dialog = formDialog("Apertura de Caja", content, "Abrir caja e iniciar turno");
        ButtonType confirmType = dialog.getDialogPane().getButtonTypes().getFirst();
        Button confirmButton = (Button) dialog.getDialogPane().lookupButton(confirmType);
        confirmButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            try {
                BigDecimal opening = parseMoney(amount.getText());
                if (opening.signum() < 0)
                    throw new IllegalArgumentException("El fondo inicial no puede ser negativo.");
                BigDecimal denominationTotal = BigDecimal.ZERO.setScale(2);
                for (int i = 0; i < fields.size(); i++) {
                    int quantity = Integer.parseInt(fields.get(i).getText().isBlank() ? "0" : fields.get(i).getText());
                    denominationTotal = denominationTotal
                            .add(denominations.get(i).value().multiply(BigDecimal.valueOf(quantity)));
                }
                boolean countsCaptured = fields.stream().anyMatch(field -> !field.getText().isBlank());
                if (countsCaptured && opening.compareTo(denominationTotal) != 0)
                    throw new IllegalArgumentException(
                            "El fondo inicial debe coincidir con el desglose de denominaciones.");
                var openingCounts = new java.util.ArrayList<CashCountLine>();
                if (countsCaptured)
                    for (int i = 0; i < denominations.size(); i++) {
                        var denomination = denominations.get(i);
                        int quantity = Integer
                                .parseInt(fields.get(i).getText().isBlank() ? "0" : fields.get(i).getText());
                        openingCounts.add(new CashCountLine(denomination.denominationCode(), denomination.label(),
                                denomination.value(), quantity));
                    }
                service.open(opening, notes.getText(), openingCounts);
                dialog.setResult(confirmType);
                dialog.close();
                refresh();
            } catch (RuntimeException failure) {
                error.setText(failure.getMessage() == null ? "No se pudo abrir la caja." : failure.getMessage());
                amount.requestFocus();
            }
        });
        try {
            dialog.showAndWait();
        } finally {
            headerClock.stop();
        }
    }

    @FXML
    private void cashIn() {
        movementDialog(CashMovementType.CASH_IN, "Entrada de efectivo");
    }

    @FXML
    private void cashOut() {
        movementDialog(CashMovementType.CASH_OUT, "Retiro de efectivo");
    }

    @FXML
    private void expense() {
        movementDialog(CashMovementType.EXPENSE, "Gasto de caja");
    }

    @FXML
    private void cutX() {
        try {
            var report = service.cutX();
            var snapshot = service.snapshot().orElseThrow(() -> new IllegalStateException("No hay turno abierto."));
            mx.com.bienestarpos.util.CashCutXDialog.show(statusLabel.getScene().getWindow(), report, snapshot);
            refresh();
        } catch (RuntimeException e) {
            feedbackLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void cutZ() {
        runCutZ(false);
    }

    @FXML
    private void shiftChange() {
        runCutZ(true);
    }

    private void runCutZ(boolean logoutAfter) {
        var state = service.snapshot();
        if (state.isEmpty()) {
            feedbackLabel.setText("No hay turno abierto.");
            return;
        }
        var denominations = service.denominations();
        var fields = new java.util.ArrayList<TextField>();
        VBox rows = new VBox(6);
        Label countedLabel = new Label();
        Label error = new Label();
        error.getStyleClass().add("error-text");
        Runnable updateCount = () -> {
            BigDecimal total = BigDecimal.ZERO.setScale(2);
            try {
                for (int i = 0; i < fields.size(); i++) {
                    String raw = fields.get(i).getText().trim();
                    int quantity = raw.isEmpty() ? 0 : Integer.parseInt(raw);
                    total = total.add(denominations.get(i).value().multiply(BigDecimal.valueOf(quantity)));
                }
                BigDecimal delta = total.subtract(state.get().expectedCash());
                countedLabel.setText("Total contado: " + money.format(total) + " · "
                        + (delta.signum() < 0 ? "Faltante: " : delta.signum() > 0 ? "Sobrante: " : "Diferencia: ")
                        + money.format(delta.abs()));
                error.setText("");
            } catch (NumberFormatException invalid) {
                countedLabel.setText("Total contado: no disponible");
                error.setText("Una cantidad no es válida. Usa números enteros no negativos.");
            }
        };
        for (var denomination : denominations) {
            TextField quantity = new TextField("0");
            quantity.setPrefWidth(90);
            quantity.setTextFormatter(new TextFormatter<String>(
                    change -> change.getControlNewText().matches("\\d{0,6}") ? change : null));
            quantity.textProperty().addListener((observable, oldValue, newValue) -> updateCount.run());
            fields.add(quantity);
            rows.getChildren().add(new HBox(10, new Label(denomination.label()),
                    new Label(money.format(denomination.value())), quantity, new Label("pzas.")));
        }
        updateCount.run();
        TextArea notes = new TextArea();
        notes.setPromptText("Obligatorio si existe sobrante o faltante");
        notes.setPrefRowCount(2);
        javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(330);
        VBox content = new VBox(10,
                new Label("Turno " + state.get().session().folio() + " · Esperado: "
                        + money.format(state.get().expectedCash())),
                new HBox(10, new Label("Denominación"), new Label("Valor"), new Label("Cantidad")), scroll,
                countedLabel, new Label("Observaciones de diferencia"), notes, error);
        Dialog<ButtonType> dialog = formDialog("Arqueo y corte Z", content, "Continuar al cierre");
        ButtonType continueType = dialog.getDialogPane().getButtonTypes().getFirst();
        Button continueButton = (Button) dialog.getDialogPane().lookupButton(continueType);
        continueButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            error.setText("");
            try {
                var entered = new java.util.ArrayList<CashCountLine>();
                BigDecimal counted = BigDecimal.ZERO.setScale(2);
                for (int i = 0; i < denominations.size(); i++) {
                    int qty = Integer.parseInt(fields.get(i).getText().isBlank() ? "0" : fields.get(i).getText());
                    var denomination = denominations.get(i);
                    var line = new CashCountLine(denomination.denominationCode(), denomination.label(),
                            denomination.value(), qty);
                    entered.add(line);
                    counted = counted.add(line.subtotal());
                }
                BigDecimal difference = counted.subtract(state.get().expectedCash());
                if (difference.signum() != 0 && notes.getText().isBlank()) {
                    error.setText("Describe la diferencia de " + money.format(difference) + " para continuar.");
                    notes.requestFocus();
                    return;
                }
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        "Esperado: " + money.format(state.get().expectedCash()) + "\nContado: " + money.format(counted)
                                + "\nDiferencia: " + money.format(difference) + "\n\nEl cierre es definitivo.",
                        ButtonType.CANCEL, ButtonType.OK);
                confirm.initOwner(statusLabel.getScene().getWindow());
                confirm.setTitle("Confirmar cierre Z");
                confirm.setHeaderText("Se cerrará " + state.get().session().folio());
                if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty())
                    return;
                var report = service.closeZ(entered, notes.getText());
                dialog.setResult(continueType);
                dialog.close();
                Alert done = new Alert(Alert.AlertType.INFORMATION,
                        "Esperado: " + money.format(report.expectedCash()) + "\nContado: "
                                + money.format(report.countedCash()) + "\nDiferencia: "
                                + money.format(report.difference()),
                        ButtonType.OK);
                done.initOwner(statusLabel.getScene().getWindow());
                done.setTitle("Corte Z completado");
                done.setHeaderText(report.folio());
                done.showAndWait();
                if (logoutAfter) {
                    CurrentSession.clear();
                    mx.com.bienestarpos.util.NavigationManager.showLogin();
                    return;
                }
                refresh();
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage() == null ? "No se pudo completar el corte Z." : ex.getMessage());
            }
        });
        dialog.showAndWait();
    }

    @FXML
    private void history() {
        try {
            var history = service.history();
            TableView<mx.com.bienestarpos.model.CashXReport> xTable = new TableView<>(
                    FXCollections.observableArrayList(history.xReports()));
            TableColumn<mx.com.bienestarpos.model.CashXReport, String> xFolio = column("Folio", r -> r.folio()),
                    xDate = column("Fecha", r -> r.createdAt().format(dateTime));
            xTable.getColumns().setAll(xFolio, xDate);
            xTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
            TableView<mx.com.bienestarpos.model.CashZReport> zTable = new TableView<>(
                    FXCollections.observableArrayList(history.zReports()));
            TableColumn<mx.com.bienestarpos.model.CashZReport, String> zFolio = column("Corte Z", r -> r.folio()),
                    zSession = column("Turno", mx.com.bienestarpos.model.CashZReport::sessionFolio),
                    zCashier = column("Cajero", mx.com.bienestarpos.model.CashZReport::cashierName),
                    zDate = column("Cierre", r -> r.closedAt().format(dateTime)),
                    zExpected = column("Esperado", r -> money.format(r.expectedCash())),
                    zCounted = column("Contado", r -> money.format(r.countedCash())),
                    zDiff = column("Diferencia", r -> money.format(r.difference()));
            zTable.getColumns().setAll(zFolio, zSession, zCashier, zDate, zExpected, zCounted, zDiff);
            zTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
            TextArea detail = new TextArea("Selecciona un corte para consultar su snapshot persistido.");
            detail.setEditable(false);
            detail.setWrapText(false);
            detail.setPrefRowCount(16);
            xTable.getSelectionModel().selectedItemProperty().addListener((o, old, value) -> {
                if (value != null) {
                    zTable.getSelectionModel().clearSelection();
                    detail.setText(value.snapshotJson());
                }
            });
            zTable.getSelectionModel().selectedItemProperty().addListener((o, old, value) -> {
                if (value != null) {
                    xTable.getSelectionModel().clearSelection();
                    detail.setText(value.snapshotJson());
                }
            });
            TabPane tabs = new TabPane(new Tab("Cortes X (" + history.xReports().size() + ")", xTable),
                    new Tab("Cortes Z (" + history.zReports().size() + ")", zTable));
            tabs.getTabs().forEach(t -> t.setClosable(false));
            Button export = new Button("Exportar HTML imprimible"), print = new Button("Imprimir detalle");
            export.getStyleClass().add("secondary-button");
            print.getStyleClass().add("secondary-button");
            Label feedback = new Label();
            feedback.getStyleClass().add("error-text");
            export.setOnAction(e -> {
                var chooser = new FileChooser();
                chooser.setTitle("Exportar corte");
                chooser.setInitialFileName("corte-caja.html");
                chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("HTML imprimible", "*.html"));
                var file = chooser.showSaveDialog(statusLabel.getScene().getWindow());
                if (file != null)
                    try {
                        java.nio.file.Files.writeString(file.toPath(), html(detail.getText()),
                                java.nio.charset.StandardCharsets.UTF_8);
                        feedback.setText("Reporte guardado.");
                    } catch (Exception ex) {
                        feedback.setText("No se pudo exportar: " + ex.getMessage());
                    }
            });
            print.setOnAction(e -> {
                PrinterJob job = PrinterJob.createPrinterJob();
                if (job == null) {
                    feedback.setText("No hay una impresora disponible.");
                    return;
                }
                if (job.showPrintDialog(statusLabel.getScene().getWindow())) {
                    if (job.printPage(detail)) {
                        job.endJob();
                        feedback.setText("Corte enviado a impresión.");
                    } else {
                        job.cancelJob();
                        feedback.setText("No se pudo imprimir el corte.");
                    }
                }
            });
            HBox actions = new HBox(8, export, print, feedback);
            HBox.setHgrow(feedback, Priority.ALWAYS);
            VBox content = new VBox(8, tabs, detail, actions);
            content.setPrefSize(850, 560);
            Dialog<ButtonType> d = new Dialog<>();
            d.initOwner(statusLabel.getScene().getWindow());
            d.setTitle("Historial de cortes");
            d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            d.getDialogPane().setContent(content);
            d.showAndWait();
        } catch (RuntimeException e) {
            feedbackLabel.setText(e.getMessage());
        }
    }

    private void movementDialog(CashMovementType type, String title) {
        TextField amount = new TextField();
        amount.setPromptText("0.00");
        TextField concept = new TextField();
        concept.setPromptText("Concepto o motivo");
        TextField reference = new TextField();
        reference.setPromptText("Referencia opcional / comprobante");
        ComboBox<String> category = new ComboBox<>(
                FXCollections.observableArrayList("Insumos", "Transporte", "Operación", "Otros"));
        category.getSelectionModel().select("Otros");
        TextArea notes = new TextArea();
        notes.setPromptText("Observaciones");
        notes.setPrefRowCount(2);
        CheckBox paidCash = new CheckBox("Pagado en efectivo desde caja");
        paidCash.setSelected(true);
        paidCash.setVisible(type == CashMovementType.EXPENSE);
        paidCash.setManaged(type == CashMovementType.EXPENSE);
        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.addRow(0, new Label("Importe ($)"), amount);
        form.addRow(1, new Label(type == CashMovementType.CASH_OUT ? "Motivo" : "Concepto"), concept);
        if (type == CashMovementType.EXPENSE) {
            form.addRow(2, new Label("Categoría"), category);
            form.addRow(3, new Label("Referencia / comprobante"), reference);
            form.addRow(4, new Label("Observaciones"), notes);
            form.add(paidCash, 1, 5);
        } else {
            form.addRow(2, new Label("Observaciones"), notes);
        }
        Dialog<ButtonType> dialog = formDialog(title, form, "Guardar movimiento");
        dialog.showAndWait().filter(ButtonType.OK::equals).ifPresent(ignored -> {
            try {
                BigDecimal value = parse(amount.getText());
                switch (type) {
                    case CASH_IN -> service.cashIn(value, concept.getText(), notes.getText());
                    case CASH_OUT -> service.cashOut(value, concept.getText(), notes.getText());
                    case EXPENSE -> service.expense(value, concept.getText(), category.getValue(), reference.getText(),
                            notes.getText(), paidCash.isSelected());
                    default -> throw new IllegalArgumentException("Movimiento no disponible.");
                }
                refresh();
            } catch (RuntimeException e) {
                feedbackLabel.setText(e.getMessage());
            }
        });
    }

    private Dialog<ButtonType> formDialog(String title, javafx.scene.Node form, String submit) {
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(statusLabel.getScene().getWindow());
        d.setTitle(title);
        d.getDialogPane().getButtonTypes().addAll(new ButtonType(submit, ButtonBar.ButtonData.OK_DONE),
                ButtonType.CANCEL);
        d.getDialogPane().setContent(form);
        return d;
    }

    private BigDecimal parse(String text) {
        return parseMoney(text);
    }

    private BigDecimal parseMoney(String text) {
        try {
            BigDecimal value = new BigDecimal(text == null ? "" : text.trim().replace(',', '.'));
            if (value.scale() > 2 || value.precision() > 14)
                throw new IllegalArgumentException("El importe admite hasta dos decimales y debe ser razonable.");
            return value.setScale(2, java.math.RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("Escribe un importe válido con hasta dos decimales.");
        }
    }

    private String movementLine(CashMovement m) {
        String sign = switch (m.type()) {
            case OPENING, CASH_IN, SALE, CASH_ADJUSTMENT -> "+";
            case CASH_OUT, REFUND -> "−";
            case EXPENSE -> m.expensePaidCash() ? "−" : "·";
        };
        return m.occurredAt().format(dateTime) + "  " + m.type() + "  " + sign + money.format(m.amount()) + "  "
                + m.concept() + (m.expenseCategory().isBlank() ? "" : " · " + m.expenseCategory())
                + (m.reference().isBlank() ? "" : " · " + m.reference());
    }

    private <T> TableColumn<T, String> column(String title, java.util.function.Function<T, String> value) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(value.apply(cell.getValue())));
        return c;
    }

    private String html(String body) {
        return "<!doctype html><html><head><meta charset=\"utf-8\"><title>Corte de caja</title><style>body{font-family:monospace;margin:24px;color:#17243a}pre{white-space:pre-wrap;word-break:break-word}h1{font:700 20px sans-serif}@media print{button{display:none}}</style></head><body><h1>BIENESTARPOS · Corte de caja</h1><pre>"
                + body.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</pre></body></html>";
    }
}

package mx.com.bienestarpos.util;

import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import mx.com.bienestarpos.model.CashCountLine;
import mx.com.bienestarpos.model.CashSnapshot;
import mx.com.bienestarpos.model.CashZReport;
import mx.com.bienestarpos.service.CashService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Modal estilizado de Arqueo y Corte Z compartido entre Control de caja y POS. */
public final class CashCutZDialog {
    public record Outcome(CashZReport report, boolean logoutRequested) { }

    private static final DateTimeFormatter TIME_ONLY = DateTimeFormatter.ofPattern("HH:mm");

    private CashCutZDialog() { }

    public static Optional<Outcome> show(Window owner, CashService cashService, CashSnapshot state, boolean defaultLogout) {
        var denominations = cashService.denominations();
        List<TextField> fields = new ArrayList<>();
        List<Label> rowSubtotals = new ArrayList<>();

        Dialog<Outcome> dialog = new Dialog<>();
        if (owner != null) dialog.initOwner(owner);
        dialog.setTitle("Arqueo y Corte Z · " + state.session().folio());
        dialog.setResizable(true);
        var css = CashCutZDialog.class.getResource("/css/app.css");
        if (css != null) dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        dialog.getDialogPane().getStyleClass().add("pos-dialog-pane");

        Outcome[] completed = new Outcome[1];
        dialog.setResultConverter(btn -> completed[0]);

        // Encabezado
        Label icon = new Label("✓");
        icon.getStyleClass().add("pos-modal-icon");
        Label title = new Label("Arqueo y Corte Z");
        title.getStyleClass().add("pos-modal-title");
        Label badge = new Label("F9 · CIERRE DEFINITIVO");
        badge.getStyleClass().add("pos-badge");
        Button closeX = new Button("×");
        closeX.getStyleClass().add("pos-modal-close");
        closeX.setOnAction(e -> { completed[0] = null; dialog.setResult(null); dialog.close(); });
        HBox headerRow = new HBox(10, icon, title, badge, spacer(), closeX);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        Label metaSub = new Label("Turno " + state.session().folio()
                + " · Cajero: " + state.session().cashierName()
                + " · Caja: " + state.session().terminalCode()
                + " · Apertura " + state.session().openedAt().format(TIME_ONLY));
        metaSub.getStyleClass().add("pos-modal-subtitle");

        // 3 Tarjetas resumen: Esperado | Contado | Diferencia
        Label expectedVal = new Label(money(state.expectedCash()));
        expectedVal.getStyleClass().add("pos-summary-total");
        VBox expectedCard = kpiBox("EFECTIVO ESPERADO", expectedVal, "pos-pay-summary-box");

        Label countedVal = new Label(money(BigDecimal.ZERO));
        countedVal.getStyleClass().add("pos-summary-total");
        VBox countedCard = kpiBox("TOTAL CONTADO", countedVal, "pos-pay-summary-box");

        Label diffCaption = new Label("DIFERENCIA");
        diffCaption.getStyleClass().add("pos-summary-caption");
        Label diffVal = new Label(money(state.expectedCash().negate()));
        diffVal.getStyleClass().add("pos-summary-change");
        VBox diffCard = new VBox(3, diffCaption, diffVal);
        diffCard.setAlignment(Pos.CENTER);
        diffCard.getStyleClass().add("pos-change-box");

        GridPane kpiGrid = new GridPane();
        kpiGrid.setHgap(10);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(33.33);
            cc.setHgrow(Priority.ALWAYS);
            kpiGrid.getColumnConstraints().add(cc);
        }
        kpiGrid.add(expectedCard, 0, 0);
        kpiGrid.add(countedCard, 1, 0);
        kpiGrid.add(diffCard, 2, 0);

        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);

        // Dos columnas ordenadas: Billetes (izq) y Monedas (der)
        VBox billsBox = new VBox(7);
        VBox coinsBox = new VBox(7);

        Runnable recalculate = () -> {
            BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            try {
                for (int i = 0; i < fields.size(); i++) {
                    String raw = fields.get(i).getText().trim();
                    int qty = raw.isEmpty() ? 0 : Integer.parseInt(raw);
                    BigDecimal sub = denominations.get(i).value().multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
                    rowSubtotals.get(i).setText(money(sub));
                    total = total.add(sub);
                }
                BigDecimal delta = total.subtract(state.expectedCash());
                countedVal.setText(money(total));
                diffCard.getStyleClass().removeAll("pos-change-box-warn");
                if (delta.signum() == 0) {
                    diffCaption.setText("CUADRE EXACTO");
                    diffVal.setText(money(BigDecimal.ZERO));
                } else if (delta.signum() < 0) {
                    diffCaption.setText("FALTANTE");
                    diffVal.setText("−" + money(delta.abs()));
                    diffCard.getStyleClass().add("pos-change-box-warn");
                } else {
                    diffCaption.setText("SOBRANTE");
                    diffVal.setText("+" + money(delta));
                    diffCard.getStyleClass().add("pos-change-box-warn");
                }
                error.setText("");
            } catch (NumberFormatException invalid) {
                error.setText("Usa cantidades enteras no negativas.");
            }
        };

        for (CashCountLine d : denominations) {
            TextField qtyField = new TextField("0");
            qtyField.setPrefWidth(54);
            qtyField.setAlignment(Pos.CENTER);
            qtyField.getStyleClass().add("pos-auth-input");
            qtyField.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("\\d{0,6}") ? c : null));
            qtyField.textProperty().addListener((o, a, b) -> recalculate.run());
            fields.add(qtyField);

            Button minus = new Button("−");
            minus.getStyleClass().add("pos-line-action-button");
            minus.setOnAction(e -> {
                int cur = qtyField.getText().isBlank() ? 0 : Integer.parseInt(qtyField.getText().trim());
                qtyField.setText(String.valueOf(Math.max(0, cur - 1)));
            });
            Button plus = new Button("+");
            plus.getStyleClass().add("pos-line-action-button");
            plus.setOnAction(e -> {
                int cur = qtyField.getText().isBlank() ? 0 : Integer.parseInt(qtyField.getText().trim());
                qtyField.setText(String.valueOf(cur + 1));
            });

            Label denomLbl = new Label(d.label());
            denomLbl.getStyleClass().add("pos-pay-row-value");
            denomLbl.setMinWidth(105);

            Label subLbl = new Label(money(BigDecimal.ZERO));
            subLbl.getStyleClass().add("pos-pay-row-discount");
            subLbl.setMinWidth(76);
            subLbl.setAlignment(Pos.CENTER_RIGHT);
            rowSubtotals.add(subLbl);

            HBox row = new HBox(6, denomLbl, spacer(), minus, qtyField, plus, subLbl);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("pos-action-tile");

            if (d.label().toLowerCase(Locale.ROOT).contains("billete")) billsBox.getChildren().add(row);
            else coinsBox.getChildren().add(row);
        }

        Label billsTitle = new Label("BILLETES");
        billsTitle.getStyleClass().add("stat-label");
        Label coinsTitle = new Label("MONEDAS");
        coinsTitle.getStyleClass().add("stat-label");

        VBox leftCol = new VBox(8, billsTitle, billsBox);
        HBox.setHgrow(leftCol, Priority.ALWAYS);
        VBox rightCol = new VBox(8, coinsTitle, coinsBox);
        HBox.setHgrow(rightCol, Priority.ALWAYS);

        HBox denomColumns = new HBox(14, leftCol, rightCol);
        ScrollPane denomScroll = new ScrollPane(denomColumns);
        denomScroll.setFitToWidth(true);
        denomScroll.setPrefViewportHeight(290);
        denomScroll.getStyleClass().add("pos-breakdown-scroll");

        TextArea notes = new TextArea();
        notes.setPromptText("Observaciones (obligatorio si existe sobrante o faltante)...");
        notes.setPrefRowCount(2);
        notes.setWrapText(true);

        CheckBox logoutCheck = new CheckBox("Cerrar sesión al finalizar (Cambio de turno)");
        logoutCheck.setSelected(defaultLogout);
        logoutCheck.getStyleClass().add("pos-pay-checkbox");

        VBox.setVgrow(denomScroll, Priority.ALWAYS);
        VBox content = new VBox(10, headerRow, new Separator(), metaSub, kpiGrid, denomScroll, notes, logoutCheck, error);
        content.getStyleClass().add("pos-modal-container");

        Rectangle2D bounds = resolveScreenBounds(owner);
        double dialogWidth = Math.min(bounds.getWidth() - 48, Math.min(820, Math.max(620, bounds.getWidth() * 0.76)));
        double dialogHeight = Math.min(bounds.getHeight() - 48, Math.min(660, Math.max(480, bounds.getHeight() * 0.85)));

        ButtonType confirmType = new ButtonType("Confirmar Corte Z", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, confirmType);
        Button cancelBtn = (Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelBtn.setText("Cancelar");
        cancelBtn.getStyleClass().add("pos-modal-cancel");
        Button confirmBtn = (Button) dialog.getDialogPane().lookupButton(confirmType);
        confirmBtn.getStyleClass().add("pos-modal-primary");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setMinSize(Math.min(580, dialogWidth), Math.min(440, dialogHeight));
        dialog.getDialogPane().setPrefSize(dialogWidth, dialogHeight);
        dialog.setOnShown(e -> {
            Window w = dialog.getDialogPane().getScene().getWindow();
            if (w instanceof Stage stage) {
                stage.setMinWidth(Math.min(580, dialogWidth));
                stage.setMinHeight(Math.min(440, dialogHeight));
                stage.setWidth(dialogWidth);
                stage.setHeight(dialogHeight);
                stage.setX(bounds.getMinX() + Math.max(0, (bounds.getWidth() - dialogWidth) / 2));
                stage.setY(bounds.getMinY() + Math.max(0, (bounds.getHeight() - dialogHeight) / 2));
            }
        });
        recalculate.run();

        confirmBtn.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            try {
                var entered = new ArrayList<CashCountLine>();
                BigDecimal counted = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                for (int i = 0; i < denominations.size(); i++) {
                    int qty = Integer.parseInt(fields.get(i).getText().isBlank() ? "0" : fields.get(i).getText().trim());
                    var d = denominations.get(i);
                    var line = new CashCountLine(d.denominationCode(), d.label(), d.value(), qty);
                    entered.add(line);
                    counted = counted.add(line.subtotal());
                }
                BigDecimal diff = counted.subtract(state.expectedCash());
                if (diff.signum() != 0 && notes.getText().isBlank()) {
                    error.setText("Describe el motivo del " + (diff.signum() < 0 ? "faltante" : "sobrante") + " antes de cerrar.");
                    notes.requestFocus();
                    return;
                }
                boolean doLogout = logoutCheck.isSelected();
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        "Esperado: " + money(state.expectedCash())
                                + "\nContado: " + money(counted)
                                + "\nDiferencia: " + money(diff)
                                + "\n\nEl cierre Z es definitivo."
                                + (doLogout ? " Se cerrará la sesión al finalizar." : ""),
                        ButtonType.CANCEL, ButtonType.OK);
                confirm.initOwner(dialog.getDialogPane().getScene().getWindow());
                confirm.setTitle("Confirmar Corte Z");
                confirm.setHeaderText("Se cerrará el turno " + state.session().folio());
                if (confirm.showAndWait().filter(ButtonType.OK::equals).isEmpty()) return;

                CashZReport report = cashService.closeZ(entered, notes.getText());
                completed[0] = new Outcome(report, doLogout);
                dialog.setResult(completed[0]);
                dialog.close();
            } catch (RuntimeException failure) {
                error.setText(failure.getMessage() == null ? "No se pudo cerrar el turno." : failure.getMessage());
            }
        });

        dialog.showAndWait();
        return Optional.ofNullable(completed[0]);
    }

    private static Rectangle2D resolveScreenBounds(Window owner) {
        if (owner != null && !Double.isNaN(owner.getX()) && !Double.isNaN(owner.getY())) {
            var screens = Screen.getScreensForRectangle(owner.getX(), owner.getY(),
                    Math.max(1, owner.getWidth()), Math.max(1, owner.getHeight()));
            if (!screens.isEmpty()) return screens.get(0).getVisualBounds();
        }
        return Screen.getPrimary().getVisualBounds();
    }

    private static VBox kpiBox(String caption, Label value, String styleClass) {
        Label cap = new Label(caption);
        cap.getStyleClass().add("pos-summary-caption");
        VBox box = new VBox(3, cap, value);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add(styleClass);
        return box;
    }

    private static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private static String money(BigDecimal value) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
                .format((value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP));
    }
}

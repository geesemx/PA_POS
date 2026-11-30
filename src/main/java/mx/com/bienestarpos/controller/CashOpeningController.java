package mx.com.bienestarpos.controller;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import mx.com.bienestarpos.model.CashCountLine;
import mx.com.bienestarpos.service.CashService;
import mx.com.bienestarpos.util.CurrentSession;
import mx.com.bienestarpos.util.NavigationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CashOpeningController {
    @FXML private VBox openingRoot;
    @FXML private Label dateLabel;
    @FXML private Label clockLabel;
    @FXML private Label cashierInfoLabel;
    @FXML private Label terminalInfoLabel;
    @FXML private Label shiftInfoLabel;
    @FXML private TextField amountField;
    @FXML private Button preset500;
    @FXML private Button preset1000;
    @FXML private Button preset1500;
    @FXML private Button preset2000;
    @FXML private Button toggleBreakdownButton;
    @FXML private VBox breakdownBox;
    @FXML private VBox denominationRows;
    @FXML private Label denominationTotalLabel;
    @FXML private Label denominationDiffLabel;
    @FXML private TextField notesField;
    @FXML private Label errorLabel;
    @FXML private Button cancelButton;
    @FXML private Button openButton;

    private final CashService cashService = new CashService();
    private final NumberFormat money = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"));
    private final List<CashCountLine> denominations = new ArrayList<>();
    private final List<TextField> denominationFields = new ArrayList<>();
    private Runnable onOpened = () -> { };
    private Runnable onCancel;
    private Timeline clock;

    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public void setOnOpened(Runnable onOpened) {
        this.onOpened = onOpened == null ? () -> { } : onOpened;
    }

    public void setOnCancel(String label, Runnable onCancel) {
        this.onCancel = onCancel;
        if (cancelButton != null && label != null && !label.isBlank()) {
            cancelButton.setText(label);
        }
    }

    @FXML private void initialize() {
        String cashierName = CurrentSession.user().map(u -> u.displayName()).orElse("Sin usuario");
        cashierInfoLabel.setText("👤 Cajero: " + cashierName);
        terminalInfoLabel.setText("🖥 Caja: " + cashService.terminalCode());
        updateClock();

        clock = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateClock()));
        clock.setCycleCount(Timeline.INDEFINITE);
        clock.play();
        openingRoot.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null && clock != null) clock.stop();
        });

        denominations.addAll(cashService.denominations());
        for (var denomination : denominations) {
            TextField qty = new TextField();
            qty.setPromptText("0");
            qty.setPrefWidth(80);
            qty.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("\\d{0,6}") ? c : null));
            qty.textProperty().addListener((o, a, b) -> updateBreakdownSummary());
            denominationFields.add(qty);

            Label name = new Label(denomination.label());
            name.setPrefWidth(150);
            Label val = new Label(money.format(denomination.value()));
            val.setPrefWidth(90);
            HBox row = new HBox(10, name, val, qty, new Label("pzas."));
            row.setAlignment(Pos.CENTER_LEFT);
            denominationRows.getChildren().add(row);
        }

        amountField.textProperty().addListener((o, a, b) -> {
            highlightActivePreset();
            updateBreakdownSummary();
        });
        updateBreakdownSummary();
        Platform.runLater(() -> {
            amountField.requestFocus();
            amountField.selectAll();
        });
    }

    private void updateClock() {
        LocalDateTime now = LocalDateTime.now();
        dateLabel.setText(now.format(DATE_FORMAT));
        clockLabel.setText(now.format(CLOCK_FORMAT));
        shiftInfoLabel.setText("🕒 Turno: " + shiftName(now.getHour()));
    }

    private String shiftName(int hour) {
        if (hour >= 6 && hour < 14) return "Matutino";
        if (hour >= 14 && hour < 22) return "Vespertino";
        return "Nocturno";
    }

    @FXML private void selectPreset(ActionEvent event) {
        if (!(event.getSource() instanceof Button btn) || btn.getUserData() == null) return;
        amountField.setText(btn.getUserData().toString());
        amountField.requestFocus();
        amountField.positionCaret(amountField.getText().length());
        highlightActivePreset();
    }

    private void highlightActivePreset() {
        String current = amountField.getText() == null ? "" : amountField.getText().trim();
        for (Button preset : List.of(preset500, preset1000, preset1500, preset2000)) {
            preset.getStyleClass().remove("pos-preset-pill-active");
            if (preset.getUserData() != null && preset.getUserData().toString().equals(current)) {
                preset.getStyleClass().add("pos-preset-pill-active");
            }
        }
    }

    @FXML private void toggleBreakdown() {
        boolean next = !breakdownBox.isVisible();
        breakdownBox.setVisible(next);
        breakdownBox.setManaged(next);
        toggleBreakdownButton.setText(next ? "💵  Ocultar desglose" : "💵  Desglosar billetes");
    }

    private void updateBreakdownSummary() {
        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        try {
            for (int i = 0; i < denominationFields.size(); i++) {
                String raw = denominationFields.get(i).getText().trim();
                int qty = raw.isEmpty() ? 0 : Integer.parseInt(raw);
                total = total.add(denominations.get(i).value().multiply(BigDecimal.valueOf(qty)));
            }
            denominationTotalLabel.setText("Total desglosado: " + money.format(total));
            BigDecimal declared = parseMoney(amountField.getText());
            denominationDiffLabel.setText("Diferencia: " + money.format(declared.subtract(total)));
            errorLabel.setText("");
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            denominationTotalLabel.setText("Total desglosado: —");
            denominationDiffLabel.setText("Diferencia: —");
        }
    }

    @FXML private void confirmOpening() {
        errorLabel.setText("");
        try {
            BigDecimal opening = parseMoney(amountField.getText());
            if (opening.signum() < 0) throw new IllegalArgumentException("El fondo inicial no puede ser negativo.");

            BigDecimal denominationTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            boolean countsCaptured = denominationFields.stream().anyMatch(f -> !f.getText().isBlank());
            var openingCounts = new ArrayList<CashCountLine>();
            if (countsCaptured) {
                for (int i = 0; i < denominations.size(); i++) {
                    var d = denominations.get(i);
                    int qty = Integer.parseInt(denominationFields.get(i).getText().isBlank() ? "0" : denominationFields.get(i).getText().trim());
                    var line = new CashCountLine(d.denominationCode(), d.label(), d.value(), qty);
                    openingCounts.add(line);
                    denominationTotal = denominationTotal.add(line.subtotal());
                }
                if (opening.compareTo(denominationTotal) != 0) {
                    throw new IllegalArgumentException("El fondo inicial debe coincidir exactamente con el desglose de billetes y monedas.");
                }
            }

            cashService.open(opening, notesField.getText(), openingCounts);
            if (clock != null) clock.stop();
            onOpened.run();
        } catch (RuntimeException failure) {
            errorLabel.setText(failure.getMessage() == null ? "No se pudo abrir la caja." : failure.getMessage());
            amountField.requestFocus();
        }
    }

    @FXML private void logout() {
        if (clock != null) clock.stop();
        if (onCancel != null) {
            onCancel.run();
            return;
        }
        CurrentSession.clear();
        NavigationManager.showLogin();
    }

    private BigDecimal parseMoney(String text) {
        try {
            String cleaned = text == null ? "" : text.trim().replace(",", "").replace("$", "");
            BigDecimal value = new BigDecimal(cleaned);
            if (value.scale() > 2 || value.precision() > 14) {
                throw new IllegalArgumentException("El importe admite hasta dos decimales.");
            }
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("Escribe un importe válido con hasta dos decimales.");
        }
    }
}

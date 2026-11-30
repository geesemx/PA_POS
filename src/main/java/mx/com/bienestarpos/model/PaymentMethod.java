package mx.com.bienestarpos.model;

public enum PaymentMethod {
    CASH("Efectivo"), CARD("Tarjeta"), TRANSFER("Transferencia"), MIXED("Mixto");
    private final String label;
    PaymentMethod(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}

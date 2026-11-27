package mx.com.bienestarpos.model;

public enum RefundMethod {
    CASH("Efectivo"), CARD("Tarjeta"), TRANSFER("Transferencia");
    private final String label;
    RefundMethod(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}

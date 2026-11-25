package mx.com.bienestarpos.model;

public enum MovementType {
    ENTRY("Entrada", 1), EXIT("Salida", -1), ADJUSTMENT_INCREASE("Ajuste positivo", 1),
    ADJUSTMENT_DECREASE("Ajuste negativo", -1), SALE("Venta", -1), RETURN("Devolución", 1);

    private final String label;
    private final int direction;
    MovementType(String label, int direction) { this.label = label; this.direction = direction; }
    public String label() { return label; }
    public int direction() { return direction; }
    @Override public String toString() { return label; }
}

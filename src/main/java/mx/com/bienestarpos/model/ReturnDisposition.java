package mx.com.bienestarpos.model;

public enum ReturnDisposition {
    RESTOCK("Reintegrar al inventario"), DISCARD("No reintegrar al inventario");
    private final String label;
    ReturnDisposition(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}

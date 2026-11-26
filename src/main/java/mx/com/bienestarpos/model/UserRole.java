package mx.com.bienestarpos.model;

public enum UserRole {
    ADMIN("Administrador"), CAJERO("Cajero");
    private final String label;
    UserRole(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}

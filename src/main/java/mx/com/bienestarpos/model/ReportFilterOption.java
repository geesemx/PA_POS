package mx.com.bienestarpos.model;

public record ReportFilterOption(Long id, String label) {
    @Override public String toString() { return label; }
}

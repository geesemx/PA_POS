package mx.com.bienestarpos.model;

import java.math.BigDecimal;

public record InventoryItem(long productId, String internalCode, String barcode, String name, String categoryName,
                            String subcategoryName, BigDecimal stock, BigDecimal minimumStock, String unit) {
    public StockStatus status() {
        if (stock.compareTo(BigDecimal.ZERO) <= 0) return StockStatus.OUT_OF_STOCK;
        if (stock.compareTo(minimumStock) <= 0) return StockStatus.LOW_STOCK;
        return StockStatus.AVAILABLE;
    }
    public enum StockStatus { AVAILABLE("Disponible"), LOW_STOCK("Bajo stock"), OUT_OF_STOCK("Agotado");
        private final String label;
        StockStatus(String label) { this.label = label; }
        public String label() { return label; }
        @Override public String toString() { return label; }
    }
}

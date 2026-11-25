package mx.com.bienestarpos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Product(
        Long id, String internalCode, String barcode, String name, String description,
        long categoryId, String categoryName, Long subcategoryId, String subcategoryName,
        BigDecimal purchasePrice, BigDecimal salePrice, BigDecimal stock, BigDecimal minimumStock,
        String unit, String imagePath, boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) { }

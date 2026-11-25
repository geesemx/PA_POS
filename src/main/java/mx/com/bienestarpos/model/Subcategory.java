package mx.com.bienestarpos.model;

public record Subcategory(Long id, long categoryId, String categoryName, String name, String description, boolean active) { }

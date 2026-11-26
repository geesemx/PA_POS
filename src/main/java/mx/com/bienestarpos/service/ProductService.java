package mx.com.bienestarpos.service;

import mx.com.bienestarpos.exception.ProductValidationException;
import mx.com.bienestarpos.interfaces.ProductDao;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.Subcategory;

import java.math.BigDecimal;
import java.util.List;

public class ProductService {
    private final ProductDao dao;
    public ProductService(ProductDao dao) { this.dao = dao; }

    public List<Product> search(String query, Long categoryId, String sortBy, boolean ascending) {
        return dao.findProducts(query, categoryId, true, sortBy, ascending);
    }
    public List<Category> categories() { return dao.findCategories(true); }
    public List<Subcategory> subcategories(long categoryId) { return dao.findSubcategories(categoryId, true); }
    public List<Category> allCategories() { return dao.findCategories(false); }
    public List<Subcategory> allSubcategories(long categoryId) { return dao.findSubcategories(categoryId, false); }
    public Product get(long id) { return dao.findProduct(id).filter(Product::active).orElseThrow(() -> new ProductValidationException("El producto no existe o está inactivo.")); }

    public Product save(Product product) {
        AccessControlService.require(Permission.PRODUCT_WRITE);
        validate(product);
        if (product.id() == null && product.stock().compareTo(BigDecimal.ZERO) != 0) {
            throw new ProductValidationException("Las existencias iniciales se registran desde Inventario para conservar su historial.");
        }
        if (product.id() != null) {
            Product existing = dao.findProduct(product.id()).filter(Product::active)
                    .orElseThrow(() -> new ProductValidationException("El producto no existe o está inactivo."));
            if (existing.stock().compareTo(product.stock()) != 0) {
                throw new ProductValidationException("Las existencias solo pueden modificarse desde Inventario.");
            }
        }
        return dao.saveProduct(product);
    }

    public void deactivate(long id) { AccessControlService.require(Permission.PRODUCT_WRITE); get(id); dao.deactivateProduct(id); }

    public Category saveCategory(Category category) {
        AccessControlService.require(Permission.CATEGORY_WRITE);
        if (category.name() == null || category.name().isBlank()) throw new ProductValidationException("El nombre de la categoría es obligatorio.");
        return dao.saveCategory(category);
    }
    public void deactivateCategory(long id) {
        AccessControlService.require(Permission.CATEGORY_WRITE);
        if (dao.findCategories(true).stream().noneMatch(c -> c.id() == id)) throw new ProductValidationException("La categoría ya no existe o está inactiva.");
        dao.deactivateCategory(id);
    }
    public void activateCategory(long id) {
        AccessControlService.require(Permission.CATEGORY_WRITE);
        if (dao.findCategories(false).stream().noneMatch(c -> c.id() == id && !c.active())) throw new ProductValidationException("La categoría no existe o ya está activa.");
        dao.activateCategory(id);
    }
    public Subcategory saveSubcategory(Subcategory item) {
        AccessControlService.require(Permission.CATEGORY_WRITE);
        if (item.name() == null || item.name().isBlank()) throw new ProductValidationException("El nombre de la subcategoría es obligatorio.");
        boolean categoryExists = dao.findCategories(true).stream().anyMatch(c -> c.id() == item.categoryId());
        if (!categoryExists) throw new ProductValidationException("Selecciona una categoría activa.");
        return dao.saveSubcategory(item);
    }
    public void deactivateSubcategory(long id, long categoryId) {
        AccessControlService.require(Permission.CATEGORY_WRITE);
        if (dao.findSubcategories(categoryId, true).stream().noneMatch(s -> s.id() == id)) throw new ProductValidationException("La subcategoría ya no existe o está inactiva.");
        dao.deactivateSubcategory(id);
    }
    public void activateSubcategory(long id, long categoryId) {
        AccessControlService.require(Permission.CATEGORY_WRITE);
        if (dao.findSubcategories(categoryId, false).stream().noneMatch(s -> s.id() == id && !s.active())) throw new ProductValidationException("La subcategoría no existe o ya está activa.");
        if (dao.findCategories(true).stream().noneMatch(c -> c.id() == categoryId)) throw new ProductValidationException("Activa primero la categoría asociada.");
        dao.activateSubcategory(id);
    }

    private void validate(Product p) {
        if (p.name() == null || p.name().isBlank()) throw new ProductValidationException("El nombre del producto es obligatorio.");
        if (p.internalCode() == null || p.internalCode().isBlank()) throw new ProductValidationException("El código interno es obligatorio.");
        if (p.unit() == null || p.unit().isBlank()) throw new ProductValidationException("Selecciona una unidad de medida.");
        if (!validNonNegative(p.purchasePrice())) throw new ProductValidationException("El precio de compra debe ser un número válido igual o mayor que cero.");
        if (!validPositive(p.salePrice())) throw new ProductValidationException("El precio de venta debe ser mayor que cero.");
        if (!validNonNegative(p.stock())) throw new ProductValidationException("Las existencias deben ser un número igual o mayor que cero.");
        if (!validNonNegative(p.minimumStock())) throw new ProductValidationException("El stock mínimo debe ser un número igual o mayor que cero.");
        if (p.categoryId() <= 0 || dao.findCategories(true).stream().noneMatch(c -> c.id() == p.categoryId())) throw new ProductValidationException("Selecciona una categoría activa.");
        if (p.subcategoryId() != null && dao.findSubcategories(p.categoryId(), true).stream().noneMatch(s -> s.id() == p.subcategoryId())) throw new ProductValidationException("La subcategoría no pertenece a la categoría elegida o está inactiva.");
    }

    private boolean validPositive(BigDecimal value) { return validNonNegative(value) && value.compareTo(BigDecimal.ZERO) > 0; }
    private boolean validNonNegative(BigDecimal value) { return value != null && value.scale() <= 4 && value.precision() <= 14 && value.compareTo(BigDecimal.ZERO) >= 0; }
}

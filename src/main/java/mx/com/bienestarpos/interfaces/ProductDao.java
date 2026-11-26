package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.Product;
import mx.com.bienestarpos.model.Subcategory;

import java.util.List;
import java.util.Optional;

public interface ProductDao {
    List<Category> findCategories(boolean activeOnly);
    List<Subcategory> findSubcategories(long categoryId, boolean activeOnly);
    Category saveCategory(Category category);
    void deactivateCategory(long id);
    void activateCategory(long id);
    Subcategory saveSubcategory(Subcategory subcategory);
    void deactivateSubcategory(long id);
    void activateSubcategory(long id);
    List<Product> findProducts(String search, Long categoryId, boolean activeOnly, String sortBy, boolean ascending);
    Optional<Product> findProduct(long id);
    Product saveProduct(Product product);
    void deactivateProduct(long id);
}

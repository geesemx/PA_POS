# Secuencia: registro de producto

```mermaid
sequenceDiagram
    actor Usuario
    participant PC as ProductCatalogController
    participant PS as ProductService
    participant PD as ProductDao
    participant SPD as SqliteProductDao
    participant DB as SQLite

    Usuario->>PC: newProduct()
    PC->>PC: showProductForm(null)
    Usuario->>PC: completar formulario y guardar
    PC->>PC: buildProduct(...)
    PC->>PS: save(product)
    PS->>PS: validate(product)
    PS->>PD: findCategories(true)
    PD->>SPD: findCategories(true)
    SPD->>DB: SELECT categoría activa
    DB-->>SPD: categoría
    SPD-->>PD: Category
    PD-->>PS: categorías
    opt subcategoría seleccionada
        PS->>PD: findSubcategories(categoryId, true)
        PD->>SPD: findSubcategories(...)
        SPD->>DB: SELECT subcategoría compatible
        DB-->>SPD: subcategoría
        SPD-->>PS: subcategorías
    end
    alt validación rechazada
        PS-->>PC: ProductValidationException
        PC-->>Usuario: mostrar error y mantener formulario
    else válido
        PS->>PD: saveProduct(product)
        PD->>SPD: saveProduct(product)
        SPD->>DB: INSERT product con PreparedStatement
        DB-->>SPD: ID persistido
        SPD->>DB: findProduct(id)
        DB-->>SPD: fila guardada
        SPD-->>PD: Product
        PD-->>PS: Product
        PS-->>PC: Product guardado
        PC-->>Usuario: cerrar formulario y recargar catálogo
    end
```

En edición, el mismo `ProductService.save` verifica que el producto siga activo y que la cantidad de stock no haya sido modificada desde el catálogo.

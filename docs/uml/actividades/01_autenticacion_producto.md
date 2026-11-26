# Actividades: autenticación y registro de producto

## Inicio de sesión

```mermaid
flowchart TD
    A([Inicio]) --> B[LoginController.handleLogin]
    B --> C[AuthenticationService.authenticate username y password]
    C --> D[UserDao.passwordMatches]
    D --> E{Credenciales coinciden}
    E -- No --> F[Mostrar feedback de credenciales incorrectas]
    F --> Z([Fin])
    E -- Sí --> G[UserDao.findActiveByUsername]
    G --> H{Usuario activo encontrado}
    H -- No --> F
    H -- Sí --> I[CurrentSession.start]
    I --> J[NavigationManager.showHome]
    J --> Z
```

## Registro de producto

```mermaid
flowchart TD
    A([Inicio]) --> B[ProductCatalogController.newProduct]
    B --> C[Capturar datos y clasificación en showProductForm]
    C --> D[Construir Product con buildProduct]
    D --> E[ProductService.save]
    E --> F{Validaciones y asociación válidas}
    F -- No --> G[Mostrar error y conservar diálogo]
    G --> C
    F -- Sí --> H[ProductDao.saveProduct]
    H --> I[SqliteProductDao persiste producto]
    I --> J[Recuperar registro guardado]
    J --> K[Actualizar tabla del catálogo]
    K --> Z([Fin])
```

Los nombres corresponden a `ProductCatalogController`, `ProductService` y `ProductDao`. La categoría/subcategoría se administra desde el diálogo de catálogo existente. La baja es lógica; este flujo representa alta de producto.

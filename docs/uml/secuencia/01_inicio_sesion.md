# Secuencia: inicio de sesión

```mermaid
sequenceDiagram
    actor Usuario
    participant LC as LoginController
    participant AS as AuthenticationService
    participant UD as UserDao
    participant SUD as SqliteUserDao
    participant CS as CurrentSession
    participant NM as NavigationManager

    Usuario->>LC: handleLogin()
    LC->>AS: authenticate(username, password)
    AS->>UD: passwordMatches(username, password)
    UD->>SUD: passwordMatches(username, password)
    SUD-->>UD: coincidencia
    UD-->>AS: coincidencia
    alt passwordMatches = false
        AS-->>LC: Optional vacío
        LC-->>Usuario: feedback de acceso incorrecto
    else passwordMatches = true
        AS->>UD: findActiveByUsername(username)
        UD->>SUD: findActiveByUsername(username)
        SUD-->>UD: Optional~User~
        UD-->>AS: Optional~User~
        alt usuario activo encontrado
            AS-->>LC: Optional con User
            LC->>CS: start(user)
            LC->>NM: showHome()
            NM->>NM: cargar /fxml/main-layout.fxml y mostrar Stage
            NM-->>Usuario: vista principal
        else usuario inexistente o inactivo
            AS-->>LC: Optional vacío
            LC-->>Usuario: feedback de acceso incorrecto
        end
    end
```

Si no existe ningún usuario, `Main` selecciona `/fxml/first-admin.fxml`; `FirstAdminController.createAdmin()` llama `AuthenticationService.createFirstAdmin(...)` y al terminar navega a `NavigationManager.showLogin()`. Ese bootstrap no crea una contraseña predeterminada.

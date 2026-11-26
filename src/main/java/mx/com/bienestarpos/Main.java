package mx.com.bienestarpos;

import javafx.application.Application;
import javafx.stage.Stage;
import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.config.CatalogSeed;
import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.exception.ApplicationStartupException;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.util.NavigationManager;

public class Main extends Application {
    @Override
    public void start(Stage stage) {
        try {
            DatabaseInitializer.initialize();
            try (var connection = DatabaseConnection.getConnection()) { CatalogSeed.seed(connection); }
            NavigationManager.initialize(stage);
            if (new AuthenticationService(new SqliteUserDao()).hasAnyUsers()) NavigationManager.showLogin();
            else NavigationManager.showFirstAdmin();
        } catch (Exception exception) {
            throw new ApplicationStartupException("No se pudo iniciar BienestarPOS.", exception);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

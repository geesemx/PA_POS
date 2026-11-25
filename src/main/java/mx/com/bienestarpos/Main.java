package mx.com.bienestarpos;

import javafx.application.Application;
import javafx.stage.Stage;
import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.exception.ApplicationStartupException;
import mx.com.bienestarpos.util.NavigationManager;

public class Main extends Application {
    @Override
    public void start(Stage stage) {
        try {
            DatabaseInitializer.initialize();
            NavigationManager.initialize(stage);
            NavigationManager.showLogin();
        } catch (Exception exception) {
            throw new ApplicationStartupException("No se pudo iniciar BienestarPOS.", exception);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

module mx.com.bienestarpos {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.xerial.sqlitejdbc;
    requires javafx.graphics;

    exports mx.com.bienestarpos;
    exports mx.com.bienestarpos.model;
    exports mx.com.bienestarpos.interfaces;
    opens mx.com.bienestarpos to javafx.fxml;
    opens mx.com.bienestarpos.controller to javafx.fxml;
}

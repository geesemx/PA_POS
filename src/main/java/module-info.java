module mx.com.bienestarpos {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.xerial.sqlitejdbc;

    exports mx.com.bienestarpos;
    exports mx.com.bienestarpos.model;
    opens mx.com.bienestarpos to javafx.fxml;
    opens mx.com.bienestarpos.controller to javafx.fxml;
}

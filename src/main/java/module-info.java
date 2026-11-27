module mx.com.bienestarpos {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires org.xerial.sqlitejdbc;
    requires javafx.graphics;
    requires java.desktop;
    requires net.sf.jasperreports.core;
    requires net.sf.jasperreports.pdf.classic;
    requires net.sf.jasperreports.jdt;
    requires ecj;
    requires org.apache.commons.logging;
    requires org.apache.commons.collections4;
    requires com.fasterxml.jackson.core;
    requires com.fasterxml.jackson.annotation;
    requires com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.dataformat.xml;
    requires org.apache.commons.beanutils2;

    exports mx.com.bienestarpos;
    exports mx.com.bienestarpos.model;
    exports mx.com.bienestarpos.interfaces;
    opens mx.com.bienestarpos to javafx.fxml;
    opens mx.com.bienestarpos.controller to javafx.fxml;
}

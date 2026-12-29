/**
 * Tracker Three's engine, with no user interface: calls and their comments, time sheets, customers, contacts and
 * users, all behind one database connector (SQLite for now); access templates and flags; hashed passwords; settings in
 * Java Preferences; every screen described once as a page that the Swing and JavaFX Cartridges draw; and the reports,
 * made with JasperReports.
 */
module com.dframework.tracker {
    requires transitive com.dframework.core;
    requires transitive com.dframework.kb;   // reads the help
    requires transitive java.sql;
    requires transitive java.prefs;
    requires java.desktop;   // report pages as pictures, for JavaFX
    requires transitive net.sf.jasperreports.core;
    requires org.xerial.sqlitejdbc;

    exports com.dframework.tracker;
    exports com.dframework.tracker.data;
    exports com.dframework.tracker.page;
    exports com.dframework.tracker.report;

    // The logo and the compiled reports (.jasper) are read as resources by JasperReports and the Cartridges.
    opens com.dframework.tracker;
    opens com.dframework.tracker.report;
}

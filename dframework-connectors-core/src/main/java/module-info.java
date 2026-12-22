/**
 * Connectors Demo's engine, with no user interface: SQL queries through JDBC against SQLite, PostgreSQL or MySQL,
 * read-only unless asked otherwise; a small sample bookshop database; a sample REST API on the JDK's own HTTP
 * server; and a REST client. The Swing and JavaFX plugins both build on it.
 */
module com.dframework.connectors {
    requires transitive com.dframework.core;
    requires transitive java.sql;   // SampleDatabase throws SQLException
    requires transitive java.net.http;   // RestCall.send takes an HttpClient
    requires jdk.httpserver;
    // The drivers, found by DriverManager through their service files. SQLite's is a module and PostgreSQL's an
    // automatic module, so they're required, to be resolved on the module path. MySQL's has no module name, so it's
    // on the class path, where DriverManager finds it all the same; "uses" is what tells Export App Deck to take
    // every driver along, as Java's own service binding would.
    requires org.xerial.sqlitejdbc;
    requires org.postgresql.jdbc;

    uses java.sql.Driver;

    exports com.dframework.connectors;
}

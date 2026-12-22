package com.dframework.connectors;

import java.sql.Driver;
import java.sql.DriverManager;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which of Connectors Demo's JDBC drivers Java finds here, as DriverManager does when a query connects. Run it with
 * an exported App Deck's jars to see that its drivers came along: {@code java -cp "lib/*"
 * com.dframework.connectors.DriverCheck}.
 */
public final class DriverCheck {

    private static final Map<DatabaseKind, String> CLASSES = Map.of(
            DatabaseKind.SQLITE, "org.sqlite.JDBC",
            DatabaseKind.POSTGRESQL, "org.postgresql.Driver",
            DatabaseKind.MYSQL, "com.mysql.cj.jdbc.Driver");

    private DriverCheck() {
    }

    /** Each kind of database and its driver's version, or null where there's no driver. */
    public static Map<DatabaseKind, String> found() {
        Map<DatabaseKind, String> found = new LinkedHashMap<>();
        for (DatabaseKind kind : DatabaseKind.values()) {
            found.put(kind, null);
        }
        DriverManager.drivers().forEach(d -> CLASSES.forEach((kind, name) -> {
            if (d.getClass().getName().equals(name)) {
                found.put(kind, version(d));
            }
        }));
        return found;
    }

    private static String version(Driver d) {
        return d.getMajorVersion() + "." + d.getMinorVersion();
    }

    public static void main(String[] args) {
        boolean all = true;
        for (Map.Entry<DatabaseKind, String> e : found().entrySet()) {
            if (e.getValue() == null) {
                all = false;
                System.out.println("No " + e.getKey().shortName() + " driver here.");
            } else {
                System.out.println(e.getKey().shortName() + " driver " + e.getValue() + " is here.");
            }
        }
        System.out.println(all ? "Every driver Connectors Demo uses is here." : "Some drivers are missing.");
        System.exit(all ? 0 : 1);
    }
}

package com.dframework.connectors;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/**
 * Who Connectors Demo is, in one place, so its Swing and JavaFX plugins present it identically and share their
 * saved settings and audit records.
 */
public final class ConnectorsDemoInfo {

    /** The plugin id in both toolkits: names its settings node and its audit records. */
    public static final String ID = "com.dframework.connectors";

    /** Its picture among DFramework's icons (DIcons): Erin's database, until Erin draws one of its own. */
    public static final String ICON_ID = "database";

    /** Always the whole name: this is a demo of what connectors will do, not a connector itself. */
    public static final String NAME = "Connectors Demo";

    public static final String DESCRIPTION = "Try a SQL connector and a REST API connector: query a sample SQLite "
            + "database (or a MySQL or PostgreSQL server), and call a sample API that runs on this computer.";

    /** The audit action recorded for each attempt to connect to a database: kind, host, port, database, user. */
    public static final String CONNECT_ACTION = "connect";

    /** The audit action recorded for each query: its SQL, read-only or not, rows, outcome, refused or not. */
    public static final String QUERY_ACTION = "query";

    /** The audit action recorded for each REST request: method, address, status, outcome. */
    public static final String REQUEST_ACTION = "request";

    /** The audit actions recorded when the sample API starts and stops. */
    public static final String API_START_ACTION = "sample-api-start";
    public static final String API_STOP_ACTION = "sample-api-stop";

    /** The audit action recorded when the sample database is made again. */
    public static final String RESET_ACTION = "reset-sample";

    private ConnectorsDemoInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: its flat icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}

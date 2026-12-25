package com.dframework.builder;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.dframework.connectors.RestCall;

/**
 * What a built Cartridge can connect to, through Connectors Demo's engine. A {@code {name}} in a connector's text is
 * replaced, when it runs, by what's in the widget with that id.
 */
public enum ConnectorKind {

    SQL("SQL query", "database", List.of(
            Property.text("database", "Database", "sample", "sample, for Connectors Demo's bookshop, or the path of "
                    + "a SQLite file. Built Cartridges only read: nothing they run can change the database."),
            Property.longText("sql", "SQL", "SELECT title, year, genre, price FROM books ORDER BY title",
                    "The statement to run. {title} is replaced by what's in the widget called title, sent to the "
                            + "database as a value. Put it outside quotes: '%' || {title} || '%'."))),

    REST("REST request", "network", List.of(
            Property.choice("method", "Method", RestCall.METHODS, "What the request asks for."),
            Property.text("address", "Address", RestCall.DEFAULT_ADDRESS, "Where it's sent. {name} is replaced by "
                    + "what's in the widget called name, made safe for an address."),
            Property.longText("headers", "Headers", "", "Name: value lines. For a key, write {env:NAME} to read "
                    + "it from the environment variable NAME when it runs, so it's never in the file."),
            Property.longText("body", "Body", "", "What's sent with POST or PUT, usually JSON.")));

    private final String label;
    private final String iconId;
    private final List<Property> properties;

    ConnectorKind(String label, String iconId, List<Property> properties) {
        this.label = label;
        this.iconId = iconId;
        this.properties = properties;
    }

    /** Its name in the file: {@code "sql"} or {@code "rest"}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<ConnectorKind> of(String key) {
        for (ConnectorKind kind : values()) {
            if (kind.key().equals(key)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }

    public String label() {
        return label;
    }

    public String iconId() {
        return iconId;
    }

    public List<Property> properties() {
        return properties;
    }

    public Optional<Property> property(String name) {
        return properties.stream().filter(p -> p.name().equals(name)).findFirst();
    }

    /** The start of the ids new connectors of this kind get. */
    public String idStem() {
        return this == SQL ? "query" : "request";
    }
}

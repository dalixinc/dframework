/**
 * Connectors Demo for JavaFX: query a sample SQLite database (or MySQL or PostgreSQL) and call a sample REST API.
 * The engine is {@code com.dframework.connectors}, shared with the Swing plugin.
 */
module com.dframework.connectors.fx {
    requires com.dframework.fx;
    requires com.dframework.connectors;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.connectors.fx.ConnectorsDemoPlugin;
}

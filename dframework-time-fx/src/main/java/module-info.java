/**
 * Time in Java for JavaFX: a talk on Java's date and time APIs, with every
 * example compiled and run live. The engine is {@code com.dframework.time},
 * shared with the Swing plugin.
 */
module com.dframework.time.fx {
    requires com.dframework.fx;
    requires com.dframework.time;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.time.fx.TimePlugin;
}

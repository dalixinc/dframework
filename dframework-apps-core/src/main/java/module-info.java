/**
 * App Manager's engine, with no user interface: which apps are installed and
 * running, the background services, and the commands that quit, restart,
 * reset or restore them. The Swing and JavaFX plugins both build on it.
 */
module com.dframework.apps {
    requires transitive com.dframework.core;

    exports com.dframework.apps;
}

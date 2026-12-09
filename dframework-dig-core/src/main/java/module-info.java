/**
 * DNS Dig's engine, with no user interface: what decides the command, what may
 * be typed, how dig's output is read, and the prompt for an AI explanation.
 * The Swing and JavaFX plugins both build on it.
 */
module com.dframework.dig {
    requires transitive com.dframework.core;

    exports com.dframework.dig;
}

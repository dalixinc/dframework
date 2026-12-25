/**
 * Special Relativity's engine, with no user interface: the Lorentz factor, length contraction and time dilation at a
 * speed, the speed read from what's typed, the graphs' curves, and every word both screens show. The Swing and
 * JavaFX plugins both build on it, so they say the same thing.
 */
module com.dframework.relativity {
    requires transitive com.dframework.core;

    exports com.dframework.relativity;
}

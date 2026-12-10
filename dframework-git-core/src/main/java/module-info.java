/**
 * The Git Browser's engine, with no user interface: the read-only git
 * commands it runs, what may be typed, how git's output is read, and the
 * prompt for an AI explanation. The Swing and JavaFX plugins both build on it.
 */
module com.dframework.git {
    requires transitive com.dframework.core;

    exports com.dframework.git;
}

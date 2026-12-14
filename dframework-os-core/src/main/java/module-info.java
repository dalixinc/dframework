/**
 * OS Commander's engine, with no user interface: which operating system this
 * is, and the facts about the computer. The Swing and JavaFX plugins both
 * build on it.
 */
module com.dframework.os {
    requires transitive com.dframework.core;

    exports com.dframework.os;
}

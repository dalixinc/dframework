/**
 * Time in Java's engine, with no user interface: the lessons, the snippet
 * runner that compiles and runs them in memory with the JDK's compiler,
 * Java syntax colouring, and the prompt for an AI explanation. The Swing and
 * JavaFX plugins both build on it.
 */
module com.dframework.time {
    requires transitive com.dframework.core;
    requires java.compiler;
    // The Joda-Time lessons' snippets need it loaded; requiring it makes sure a modular app has it.
    requires org.joda.time;

    exports com.dframework.time;
}

/**
 * Sets and Numbers' engine, with no user interface: sets of things, Venn diagrams with a name for every way to colour them, the
 * exercises, the drawings, and every word its screens show. DFramework Web reads the same words and exercises.
 */
module com.dframework.sets {
    requires transitive com.dframework.learning;
    requires transitive com.dframework.relativity;

    exports com.dframework.sets;
}

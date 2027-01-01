/**
 * The Learning System's screen for JavaFX, which every lesson uses, and the plugin that each lesson extends. A lesson adds only its
 * {@code LessonInfo}.
 */
module com.dframework.learning.fx {
    requires transitive com.dframework.fx;
    requires transitive com.dframework.learning;
    requires com.dframework.relativity.fx;

    exports com.dframework.learning.fx;
}

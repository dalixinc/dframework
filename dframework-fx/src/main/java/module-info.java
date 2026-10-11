/** DFramework for JavaFX: DStage, live themes and DTextField, built on DFramework core. */
module com.dframework.fx {
    requires transitive javafx.controls;
    requires atlantafx.base;
    requires java.prefs;
    requires transitive com.dframework.core;

    exports com.dframework.fx;
    exports com.dframework.fx.theme;
    exports com.dframework.fx.field;
}

/**
 * DFramework for JavaFX: DStage, live themes, DTextField, plugin hosting and
 * the tool panes (command, AI explanation), built on DFramework core.
 */
module com.dframework.fx {
    requires transitive javafx.controls;
    requires atlantafx.base;
    requires java.prefs;
    requires transitive com.dframework.core;

    exports com.dframework.fx;
    exports com.dframework.fx.applet;
    exports com.dframework.fx.theme;
    exports com.dframework.fx.field;
    exports com.dframework.fx.graph;
    exports com.dframework.fx.plugin;
    exports com.dframework.fx.exec;
    exports com.dframework.fx.ai;
    exports com.dframework.fx.layout;
    exports com.dframework.fx.notify;
    exports com.dframework.fx.table;
    exports com.dframework.fx.command;
    exports com.dframework.fx.nav;
    exports com.dframework.fx.button;
    exports com.dframework.fx.busy;
    exports com.dframework.fx.menu;

    uses com.dframework.fx.plugin.FxPlugin;
    uses com.dframework.fx.plugin.FxPluginSource;
}

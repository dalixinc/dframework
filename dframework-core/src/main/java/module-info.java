/**
 * DFramework core: the logic the Swing and JavaFX libraries share. It uses
 * neither toolkit, so a validator, filter or audit log behaves the same in both.
 */
module com.dframework.core {
    requires transitive java.prefs;

    exports com.dframework.core;
    exports com.dframework.core.ai;
    exports com.dframework.core.applet;
    exports com.dframework.core.audit;
    exports com.dframework.core.command;
    exports com.dframework.core.export;
    exports com.dframework.core.nav;
    exports com.dframework.core.exec;
    exports com.dframework.core.field;
    exports com.dframework.core.graph;
    exports com.dframework.core.host;
    exports com.dframework.core.icon;
    exports com.dframework.core.json;
    exports com.dframework.core.login;
    exports com.dframework.core.plugin;
    exports com.dframework.core.table;

    uses com.dframework.core.ai.AiAssistant;
}

package com.dframework.core.export;

/**
 * Which toolkit an exported App Deck runs with. Each names, as text, the classes it needs from its own library, so
 * this package needs neither toolkit.
 */
public enum Toolkit {

    SWING("Swing", "swing", "com.dframework.swing.plugin.DPlugin", "com.dframework.swing.applet.DAppletRunner"),
    JAVAFX("JavaFX", "javafx", "com.dframework.fx.plugin.FxPlugin", "com.dframework.fx.applet.FxAppletRunner");

    private final String label;
    private final String suffix;
    private final String service;
    private final String runner;

    Toolkit(String label, String suffix, String service, String runner) {
        this.label = label;
        this.suffix = suffix;
        this.service = service;
        this.runner = runner;
    }

    /** What to call it on screen. */
    public String label() {
        return label;
    }

    /** The end of the zip's name, such as disk-doctor-swing.zip. */
    public String suffix() {
        return suffix;
    }

    /** The plugin interface its Cartridges provide, found with ServiceLoader. */
    public String service() {
        return service;
    }

    /** The small main class that reads an App Deck file and opens it. */
    public String runner() {
        return runner;
    }

    /** The module the runner is in, for a JavaFX start on the module path. */
    public String runnerModule() {
        return this == JAVAFX ? "com.dframework.fx" : "com.dframework.swing";
    }
}

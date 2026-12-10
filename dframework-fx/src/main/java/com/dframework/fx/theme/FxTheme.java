package com.dframework.fx.theme;

import java.util.function.Supplier;

import javafx.application.Application;
import javafx.scene.paint.Color;

import atlantafx.base.theme.CupertinoDark;
import atlantafx.base.theme.CupertinoLight;
import atlantafx.base.theme.Dracula;
import atlantafx.base.theme.NordDark;
import atlantafx.base.theme.NordLight;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;

/**
 * The JavaFX themes DFramework knows: AtlantaFX's (the JavaFX counterpart to
 * FlatLaf) and JavaFX's own Modena and Caspian.
 */
public enum FxTheme {
    // Accents are each stylesheet's own: AtlantaFX's -color-accent-emphasis, and -fx-accent in
    // Modena and Caspian. The themes share no colour name, so CSS alone can't find it.
    PRIMER_LIGHT("Primer Light", false, "#0969DA", () -> new PrimerLight().getUserAgentStylesheet()),
    PRIMER_DARK("Primer Dark", true, "#1F6FEB", () -> new PrimerDark().getUserAgentStylesheet()),
    NORD_LIGHT("Nord Light", false, "#476283", () -> new NordLight().getUserAgentStylesheet()),
    NORD_DARK("Nord Dark", true, "#5E81AC", () -> new NordDark().getUserAgentStylesheet()),
    CUPERTINO_LIGHT("Cupertino Light", false, "#007AFF", () -> new CupertinoLight().getUserAgentStylesheet()),
    CUPERTINO_DARK("Cupertino Dark", true, "#0A84FF", () -> new CupertinoDark().getUserAgentStylesheet()),
    DRACULA("Dracula", true, "#9580FF", () -> new Dracula().getUserAgentStylesheet()),
    MODENA("Modena (JavaFX)", false, "#0096C9", () -> Application.STYLESHEET_MODENA),
    CASPIAN("Caspian (JavaFX 2)", false, "#0093FF", () -> Application.STYLESHEET_CASPIAN);

    private final String displayName;
    private final boolean dark;
    private final Color accent;
    private final Supplier<String> stylesheet;

    FxTheme(String displayName, boolean dark, String accent, Supplier<String> stylesheet) {
        this.displayName = displayName;
        this.dark = dark;
        this.accent = Color.web(accent);
        this.stylesheet = stylesheet;
    }

    public String displayName() {
        return displayName;
    }

    public boolean isDark() {
        return dark;
    }

    /** The theme's accent colour: what it fills a selected switch, check box or slider with. */
    public Color accent() {
        return accent;
    }

    /** Whether this is an AtlantaFX theme, which understands AtlantaFX's colour variables and states. */
    public boolean isAtlantaFx() {
        return this != MODENA && this != CASPIAN;
    }

    String stylesheet() {
        return stylesheet.get();
    }
}

package com.dframework.builder;

import java.net.URL;
import java.nio.file.Path;

import com.dframework.core.export.AppDeckFile;
import com.dframework.core.icon.DIcons;

/** Cartridge Builder's names, shared by its toolkits. */
public final class BuilderInfo {

    /** The builder's plugin id. */
    public static final String ID = "com.dframework.builder";

    public static final String NAME = "Cartridge Builder";

    public static final String DESCRIPTION = "Build a Cartridge from DFramework's widgets: drag them onto a page, "
            + "wire them to a SQL query or a REST request, and try it straight away.";

    /** What a built Cartridge's plugin id starts with, before its own id: {@code com.dframework.built.book-finder}. */
    public static final String BUILT_PREFIX = "com.dframework.built.";

    /** Its own group on the Outlook bar. */
    public static final String CATEGORY = "Build";

    /** Erin's icon for it, in both icon sets. */
    public static final String ICON_ID = "applet-builder";

    /** The audit actions a built Cartridge's connectors record, as Connectors Demo does: a query and a request. */
    public static final String[] RUN_ACTIONS = {"query", "request"};

    private BuilderInfo() {
    }

    /** A 32-pixel icon either toolkit can load, for the Classic icon set: its flat icon. */
    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }

    /** The plugin id of the built Cartridge with this id, such as {@code com.dframework.built.book-finder}. */
    public static String builtId(String cartridgeId) {
        return BUILT_PREFIX + cartridgeId;
    }

    /**
     * Where designs are saved and built Cartridges are read from: {@code ~/.dframework/cartridges}, beside the audit
     * log, unless {@link AppDeckFile#CARTRIDGES_PROPERTY} names another folder, as it does for an exported App Deck.
     */
    public static Path defaultFolder() {
        String set = System.getProperty(AppDeckFile.CARTRIDGES_PROPERTY);
        return set != null && !set.isBlank() ? Path.of(set)
                : Path.of(System.getProperty("user.home"), ".dframework", "cartridges");
    }
}

package com.dframework.dpaint;

import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.export.AppDeckFile;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.Toolkit;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** DPaint's names and its App Deck, shared by the Swing and JavaFX applications. */
public final class DPaintInfo {

    /** The application's name. */
    public static final String NAME = "DPaint";
    /** Who built it. */
    public static final String BUILT_BY = "Image 7 Synthetics";
    /** The Image 7 Synthetics logo, as a resource beside this class. */
    public static final String LOGO = "image7-synthetics-logo.png";
    /** The App Deck's file, as a resource beside this class. */
    public static final String DECK_FILE = "dpaint.json";

    /** The Paint Cartridge's id. */
    public static final String PAINT_ID = "com.dframework.dpaint.paint";
    /** The Paint Cartridge's name. */
    public static final String PAINT_NAME = "Paint";
    /** What the Paint Cartridge is. */
    public static final String PAINT_DESCRIPTION =
            "Draw on a picture, crop it and scale it. Part of " + NAME + ".";
    /** The Paint Cartridge's icon. */
    public static final String PAINT_ICON = "theme";

    /** The Outlook bar's group for what's about DPaint itself. */
    public static final String ADMIN = "Admin";
    /** The Admin group's and the Help menu's About. */
    public static final String ABOUT = "About " + NAME;
    /** The icon for its help. */
    public static final String HELP_ICON = "help";
    /** The icon for its export. */
    public static final String EXPORT_ICON = "export";
    /** The icon for About. */
    public static final String ABOUT_ICON = "about";

    /** What an export starts, and where its web version is. */
    public static final OwnProgram PROGRAM = new OwnProgram("dpaint", NAME, PAINT_ICON,
            Map.of(Toolkit.SWING, "com.dframework.dpaint.swing.DPaintApp", Toolkit.JAVAFX, "com.dframework.dpaint.fx.DPaintFx"),
            NAME + "'s window opens, with a blank picture to draw on. Press F1 for help.",
            Optional.of(new OwnProgram.Server("com.dframework.dpaint.web.DPaintWeb", "dpaint", 8500, "does the painting")));

    private DPaintInfo() {
    }

    /** Such as "DPaint 4.4.37". */
    public static String nameAndVersion() {
        return NAME + " " + DFramework.version();
    }

    /** What About DPaint says, under the logo. */
    public static String about() {
        return nameAndVersion() + "\n\nBuilt by " + BUILT_BY + ".\n\n"
                + "Open a picture or start a new one, and draw on it, crop it and scale it."
                + "\n\nMade with " + DFramework.nameAndVersion()
                + ". Java " + Runtime.version() + ".";
    }

    /** The App Deck that comes with DPaint, or the one in this file if given. */
    public static AppletConfig deck(Path file) throws AppletException {
        if (file != null) {
            return AppletReader.read(file);
        }
        try (InputStream in = DPaintInfo.class.getResourceAsStream(DECK_FILE)) {
            if (in == null) {
                throw new AppletException(DECK_FILE + " is missing from " + NAME + ".");
            }
            return AppletReader.read(DECK_FILE, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new AppletException("Can't read " + DECK_FILE + ": " + e.getMessage());
        }
    }

    /** The file named after {@code --applet}, or the one an export has, or {@code null}. */
    public static Path deckArgument(List<String> args) {
        return AppDeckFile.given(args).orElse(null);
    }
}

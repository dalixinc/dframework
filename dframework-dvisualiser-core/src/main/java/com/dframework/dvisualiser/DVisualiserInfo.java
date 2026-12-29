package com.dframework.dvisualiser;

import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.export.AppDeckFile;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.OwnPrograms;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** DVisualiser's names and its App Deck, shared by the Swing and JavaFX applications. */
public final class DVisualiserInfo {

    /** The application's name. */
    public static final String NAME = "DVisualiser";
    /** Who built it. */
    public static final String BUILT_BY = "Image 7 Synthetics";
    /** The Image 7 Synthetics logo, as a resource beside this class. */
    public static final String LOGO = "image7-synthetics-logo.png";
    /** The App Deck's file, as a resource beside this class. */
    public static final String DECK_FILE = "dvisualiser.json";

    /** The Equations Cartridge's id. */
    public static final String EQUATIONS_ID = "com.dframework.dvisualiser.equations";
    /** The Equations Cartridge's name. */
    public static final String EQUATIONS_NAME = "Equations";
    /** What the Equations Cartridge is. */
    public static final String EQUATIONS_DESCRIPTION =
            "Several equations on one graph. Part of " + NAME + ".";
    /** The Equations Cartridge's icon. */
    public static final String EQUATIONS_ICON = "processes";

    /** The Fourier Cartridge's id. */
    public static final String FOURIER_ID = "com.dframework.dvisualiser.fourier";
    /** The Fourier Cartridge's name. */
    public static final String FOURIER_NAME = "Fourier";
    /** What the Fourier Cartridge is. */
    public static final String FOURIER_DESCRIPTION =
            "Sine waves that add up to other shapes. Part of " + NAME + ".";
    /** The Fourier Cartridge's icon. */
    public static final String FOURIER_ICON = "controls";

    /** The Outlook bar's group for what isn't a screen. */
    public static final String ADMIN = "Admin";

    /** What an export starts, and where its web version is. */
    public static final OwnProgram PROGRAM = OwnPrograms.DVISUALISER;

    private DVisualiserInfo() {
    }

    /** Such as "DVisualiser 4.4.33". */
    public static String nameAndVersion() {
        return NAME + " " + DFramework.version();
    }

    /** What About DVisualiser says, under the logo. */
    public static String about() {
        return nameAndVersion() + "\n\nBuilt by " + BUILT_BY + ".\n\n"
                + "Type equations, and see them on one graph. Add sine waves together, as Fourier did.\n\nMade with " + DFramework.nameAndVersion()
                + ". Java " + Runtime.version() + ".";
    }

    /** The App Deck that comes with DVisualiser, or the one in this file if given. */
    public static AppletConfig deck(Path file) throws AppletException {
        if (file != null) {
            return AppletReader.read(file);
        }
        try (InputStream in = DVisualiserInfo.class.getResourceAsStream(DECK_FILE)) {
            if (in == null) {
                throw new AppletException(DECK_FILE + " is missing from " + NAME + ".");
            }
            return AppletReader.read(DECK_FILE, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new AppletException("Can't read " + DECK_FILE + ": " + e.getMessage());
        }
    }

    /** The file named after {@code --applet}, or the one an export has, or {@code null}. */
    public static Path deckArgument(java.util.List<String> args) {
        return AppDeckFile.given(args).orElse(null);
    }
}

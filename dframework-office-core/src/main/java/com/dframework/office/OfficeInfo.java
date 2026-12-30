package com.dframework.office;

import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.applet.Recent;
import com.dframework.core.export.AppDeckFile;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.OwnPrograms;
import com.dframework.core.login.LoginNow;
import com.dframework.office.recovery.Recovery;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Office's names and its App Deck, shared by the Swing and JavaFX applications. */
public final class OfficeInfo {

    /** The application's name. */
    public static final String NAME = "Office";
    /** Its id, which its folder is named by. */
    public static final String ID = "office";
    /** Who built it. */
    public static final String BUILT_BY = "Image 7 Synthetics";
    /** The Image 7 Synthetics logo, as a resource beside this class. */
    public static final String LOGO = "image7-synthetics-logo.png";
    /** The App Deck's file, as a resource beside this class. */
    public static final String DECK_FILE = "office.json";

    /** The word processor's id, name, icon, and what it is. */
    public static final String VERBA_ID = "com.dframework.office.dverba";
    public static final String VERBA_NAME = "DVerba";
    public static final String VERBA_ICON = "notes";
    public static final String VERBA_DESCRIPTION = "Write documents, with formatting and pictures, and save them as rich text, plain text or PDF. Part of "
            + NAME + ".";

    /** The spreadsheet's id, name, icon, and what it is. */
    public static final String NUMERI_ID = "com.dframework.office.dnumeri";
    public static final String NUMERI_NAME = "DNumeri";
    public static final String NUMERI_ICON = "table";
    public static final String NUMERI_DESCRIPTION = "Work with numbers and formulas in sheets, and save them as OpenDocument, CSV or PDF. Part of "
            + NAME + ".";

    /** The Outlook bar's group for what's about Office itself. */
    public static final String ADMIN = "Admin";

    /** How it starts and is exported, and its login. */
    public static final OwnProgram PROGRAM = OwnPrograms.OFFICE;

    private OfficeInfo() {
    }

    /** Such as "Office 4.4.55". */
    public static String nameAndVersion() {
        return NAME + " " + DFramework.version();
    }

    /** What About Office says, under the logo. */
    public static String about() {
        return nameAndVersion() + "\n\nBuilt by " + BUILT_BY + ".\n\n"
                + "DVerba is the word processor. Verba is Latin for \u201cwords\u201d. "
                + "DNumeri is the spreadsheet. Numeri is Latin for \u201cnumbers\u201d."
                + "\n\nMade with " + DFramework.nameAndVersion() + ". Java " + Runtime.version() + ".";
    }

    private static Path deckFolder() {
        return Path.of(System.getProperty("user.home"), ".dframework", ID);
    }

    /** The latest documents of whoever is using it. */
    public static Recent recentFiles() {
        return Recent.in(deckFolder());
    }

    /** Their latest workbooks. */
    public static Recent recentWorkbooks() {
        return new Recent(LoginNow.folder(deckFolder()).resolve("workbooks.txt"));
    }

    private static Recovery recovery;

    /** The recovery copies of whoever is using it. DVerba and DNumeri share them. */
    public static synchronized Recovery recovery() {
        Path folder = LoginNow.folder(deckFolder()).resolve("recovery");
        if (recovery == null || !recovery.folder().equals(folder)) {
            closeRecovery();
            recovery = new Recovery(NAME, folder);
        }
        return recovery;
    }

    /** The program is ending, or someone else is about to use it. What isn't saved gets a last copy. */
    public static synchronized void closeRecovery() {
        if (recovery != null) {
            recovery.close();
            recovery = null;
        }
    }

    /**
     * Where to offer to open and save documents at first, or null for wherever the computer does. Someone who logs in, other
     * than the owner, has a folder of their own.
     */
    public static Path documentsFolder() {
        Path own = LoginNow.folder(deckFolder());
        if (own.equals(deckFolder())) {
            return null;
        }
        try {
            return Files.createDirectories(own.resolve("documents"));
        } catch (IOException e) {
            return null;
        }
    }

    /** The App Deck that comes with Office, or the one in this file if given. */
    public static AppletConfig deck(Path file) throws AppletException {
        if (file != null) {
            return AppletReader.read(file);
        }
        try (InputStream in = OfficeInfo.class.getResourceAsStream(DECK_FILE)) {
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

package com.dframework.core.export;

import java.util.Optional;

/** The words both Export App Deck dialogs use, Swing's and JavaFX's, so they say the same. */
public final class ExportText {

    public static final String BUTTON = "Export App Deck…";
    public static final String BUTTON_TIP = "Make a zip of this App Deck that runs on its own, without Master Studio or Gradle";
    public static final String TITLE = "Export App Deck";
    public static final String KIND = "What kind of export";
    public static final String TOOLKIT = "Toolkit";
    public static final String ASSISTANT = "Include the assistant behind Explain";
    public static final String ASSISTANT_TIP = "Adds dframework-ai and the Anthropic SDK, so Explain works when "
            + "ANTHROPIC_API_KEY is set. It makes the export much bigger.";
    public static final String ADMIN = "The web Admin group";
    public static final String ADMIN_TIP = "Settings, About DFramework and the Plugin Manager are always there.";
    public static final String UNSAVED = "It has changes that aren't saved. What's on screen is exported.";
    public static final String EXPORT = "Export…";
    /** For the window that asks where to save it itself. */
    public static final String START = "Export";
    public static final String WHERE = "Where to save it";
    public static final String BROWSE = "Browse…";
    public static final String PROGRESS = "Progress";
    public static final String OPEN_FOLDER = "Open folder";
    public static final String NOT_EXPORTED = "It wasn't exported, because of the problems on the Problems tab.";
    public static final String OLD_WEB = "Export it anyway?";
    public static final String WORKING = "Exporting…";

    private ExportText() {
    }

    /** The JavaFX choice's tooltip: the export runs only on this kind of system. */
    public static String javafxTip() {
        return "A JavaFX export only runs on the system it was made on, here " + NativeTools.systemLabel()
                + ", because JavaFX's own jars differ by system.";
    }

    /** What's said at the top: what will be exported. */
    public static String intro(String name) {
        return "Make \"" + name + "\" into a zip that runs on its own, without Master Studio or Gradle.";
    }

    /** Asks before replacing a zip. */
    public static String replace(String fileName) {
        return "There's already a file called " + fileName + ". Replace it?";
    }

    /** Why the native kind can't be chosen here, if it can't. */
    public static Optional<String> nativeMissing() {
        return NativeTools.missing();
    }

    /** What's said when it's done. */
    public static String done(AppDeckExporter.Result result) {
        StringBuilder text = new StringBuilder("Exported to " + result.zip() + ".");
        for (String warning : result.warnings()) {
            text.append("\n").append(warning);
        }
        return text.toString();
    }
}

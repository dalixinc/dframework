package com.dframework.core.export;

/** The three ways to hand an App Deck to someone else. */
public enum ExportKind {

    /** The App Deck, a small runner and only the jars it uses. The other computer needs Java 21. */
    DESKTOP("Condensed Desktop Zip", "Needs Java 21 on the other computer."),
    /** The same, with a trimmed Java 21 made by jlink and jpackage. For this kind of computer only. */
    NATIVE("Self-Contained Native Zip", "No Java needed; for this system only (Windows, Linux or macOS)."),
    /** A copy of the built DFramework Web that opens straight into the App Deck. */
    WEB("Condensed Web Zip", "A small website for any web server.");

    private final String label;
    private final String sentence;

    ExportKind(String label, String sentence) {
        this.label = label;
        this.sentence = sentence;
    }

    /** What to call it on screen. */
    public String label() {
        return label;
    }

    /** One plain sentence saying what it's for. */
    public String sentence() {
        return sentence;
    }
}

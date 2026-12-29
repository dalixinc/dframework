package com.dframework.core.export;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The App Decks that are programs of their own, and that Master Studio has a screen for. They're described here, rather
 * than in their own jars, because Master Studio keeps those jars apart from its own and still has to export them. A new one
 * needs a description here, a screen in each Master Studio, and its jars beside Master Studio's.
 */
public final class OwnPrograms {

    /** Tracker Three, which has a login and a database. */
    public static final OwnProgram TRACKER_THREE = new OwnProgram("tracker-three", "Tracker Three", "tracker",
            Map.of(Toolkit.SWING, "com.dframework.tracker.swing.TrackerThreeApp",
                    Toolkit.JAVAFX, "com.dframework.tracker.fx.TrackerThreeFx"),
            "Tracker Three's logo shows for about two seconds. Then a window asks you to log in.",
            Optional.of(new OwnProgram.Server("com.dframework.tracker.web.TrackerWeb", "tracker", 8200, "keeps the calls")),
            List.of(new OwnProgram.Topic("Logging in the first time", """
                            Type alex as the user name, leave the password empty, and press Log in. Tracker Three then
                            asks you to choose a password for alex. Type it twice, in New password and New password
                            again, and press the button. Next time, log in with that password.

                            alex may do everything. jordan, priya and tom log in in the same way, and see less.
                            The calls, customers and people you see at first are made up, for you to try it with.""", false),
                    new OwnProgram.Topic("Where your calls are kept", """
                            On this computer, in one file in your home folder:
                              Windows:          C:\\Users\\(your name)\\.dframework\\tracker-three\\tracker-three.db
                              Linux and macOS:  ~/.dframework/tracker-three/tracker-three.db
                            To keep a copy, close Tracker Three and copy that file. If Tracker Three has been used on
                            this computer before, it carries on with the file that's there. The version in the browser
                            and the one in its own window use the same file.""", false),
                    new OwnProgram.Topic("Using it from other computers", """
                            Only this computer can open it, unless you start it with --network:
                              Windows:          run.bat --network
                              Linux and macOS:  sh run.sh --network
                            Then anyone on your network can reach its login page, so choose the passwords first.""", true)));

    /** DScribbler, which keeps notes. */
    public static final OwnProgram DSCRIBBLER = new OwnProgram("dscribbler", "DScribbler", "notes",
            Map.of(Toolkit.SWING, "com.dframework.dscribbler.swing.DScribblerApp",
                    Toolkit.JAVAFX, "com.dframework.dscribbler.fx.DScribblerFx"),
            "DScribbler's window opens, with one blank page to write on. What you type is saved as you type it.",
            Optional.of(new OwnProgram.Server("com.dframework.dscribbler.web.DScribblerWeb", "dscribbler", 8300, "keeps the notes")),
            List.of(new OwnProgram.Topic("Where your notes are kept", """
                    On this computer, in a folder in your home folder:
                      Windows:          C:\\Users\\(your name)\\.dframework\\dscribbler
                      Linux and macOS:  ~/.dframework/dscribbler
                    To keep a copy, close DScribbler and copy that folder. If DScribbler has been used on this
                    computer before, it opens the notes that are there.

                    The version in the browser and the ones in their own window share these notes. Close one
                    before you open another.""", false)));

    /** DVisualiser, for graphs. */
    public static final OwnProgram DVISUALISER = new OwnProgram("dvisualiser", "DVisualiser", "processes",
            Map.of(Toolkit.SWING, "com.dframework.dvisualiser.swing.DVisualiserApp",
                    Toolkit.JAVAFX, "com.dframework.dvisualiser.fx.DVisualiserFx"),
            "DVisualiser's window opens. Type an equation, such as y = x^2, to see its graph.",
            Optional.of(new OwnProgram.Server("com.dframework.dvisualiser.web.DVisualiserWeb", "dvisualiser", 8400, "works out the graphs")));

    /** DPaint, for pictures. */
    public static final OwnProgram DPAINT = new OwnProgram("dpaint", "DPaint", "theme",
            Map.of(Toolkit.SWING, "com.dframework.dpaint.swing.DPaintApp", Toolkit.JAVAFX, "com.dframework.dpaint.fx.DPaintFx"),
            "DPaint's window opens, with a blank picture to draw on. Press F1 for help.",
            Optional.of(new OwnProgram.Server("com.dframework.dpaint.web.DPaintWeb", "dpaint", 8500, "does the painting")));

    private OwnPrograms() {
    }
}

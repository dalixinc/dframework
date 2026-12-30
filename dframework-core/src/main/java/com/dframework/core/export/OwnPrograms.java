package com.dframework.core.export;

import com.dframework.core.login.DeckLogin;
import com.dframework.core.login.OwnerSetting;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The App Decks that are programs of their own: the one list of them. Both Master Studios make a screen for each, with its
 * Open, Open in browser and Export… buttons, and the tests export and use every one. They're described here, rather than in
 * their own jars, because Master Studio keeps those jars apart from its own.
 *
 * <p>To add one, describe it here and put it in {@link #all}. The Technical Manual's "The standard for a new App Deck" says
 * what else it has to have.
 */
public final class OwnPrograms {

    /** Tracker Three, which has a login and a database. */
    public static final OwnProgram TRACKER_THREE = new OwnProgram("tracker-three", "Tracker Three", "tracker",
            "Tracker Two, the Visual Basic 6 call tracker, rebuilt in Java as an "
                    + "App Deck that runs on its own: a splash, a login, then Logging, Reports and Admin, showing only what "
                    + "each user's access level allows. It opens in its own window and carries on if Master Studio closes. "
                    + "Log in as alex (Super User), jordan, priya or tom; the first time, each chooses a password. "
                    + "Open in browser starts the web version: the same screens, bar and database, served on this computer "
                    + "and opened in your browser.",
            Map.of(Toolkit.SWING, "com.dframework.tracker.swing.TrackerThreeApp",
                    Toolkit.JAVAFX, "com.dframework.tracker.fx.TrackerThreeFx"),
            "Tracker Three's logo shows for about two seconds. Then a window asks you to log in.",
            Optional.of(new OwnProgram.Server("com.dframework.tracker.web.TrackerWeb", "tracker", 8200, "keeps the calls",
                    "It keeps the calls, customers and people there, for everyone whose access level lets them see them.")),
            """
                    Everything you do in Tracker Three is kept on this computer, in one file in your home folder:
                      Windows:          C:\\Users\\(your name)\\.dframework\\tracker-three\\tracker-three.db
                      Linux and macOS:  ~/.dframework/tracker-three/tracker-three.db
                    To keep a copy, close Tracker Three and copy that file. If Tracker Three has been used on
                    this computer before, it carries on with the file that's there. The version in the browser
                    and the one in its own window use the same file.""", DeckLogin.ITS_OWN,
            List.of(new OwnProgram.Topic("Logging in the first time", """
                            Type alex as the user name, leave the password empty, and press Log in. Tracker Three then
                            asks you to choose a password for alex. Type it twice, in New password and New password
                            again, and press Choose password and log in. Next time, log in with that password.

                            alex may do everything. jordan, priya and tom log in in the same way, and see less.
                            The calls, customers and people you see at first are made up, for you to try it with.""", false),
                    new OwnProgram.Topic("Using it from other computers", """
                            Only this computer can open it, unless you start it with --network:
                              Windows:          run.bat --network
                              Linux and macOS:  sh run.sh --network
                            Then anyone on your network can reach its login page. alex must have a password first: log
                            in as alex without --network and choose one, or put one in DFRAMEWORK_OWNER_PASSWORD before
                            you start it. Nobody else can choose their own first password from another computer: alex
                            gives them one, in Add User.""", true)));

    /** DScribbler, which keeps notes. */
    public static final OwnProgram DSCRIBBLER = new OwnProgram("dscribbler", "DScribbler", "notes",
            "A place to put down whatever you hear, read or think, inspired by "
                    + "Microsoft OneNote: notebooks, sections and pages of text and pictures on one screen, saved as you type, "
                    + "with a search across every page. It opens in its own window and carries on if Master Studio closes. Your "
                    + "notes are kept on this computer, in .dframework/dscribbler in your home folder. Open in browser starts the "
                    + "web version, with the same notes: close one DScribbler before you open the other.",
            Map.of(Toolkit.SWING, "com.dframework.dscribbler.swing.DScribblerApp",
                    Toolkit.JAVAFX, "com.dframework.dscribbler.fx.DScribblerFx"),
            "DScribbler's window opens, with one blank page to write on. What you type is saved as you type it.",
            Optional.of(new OwnProgram.Server("com.dframework.dscribbler.web.DScribblerWeb", "dscribbler", 8300, "keeps the notes",
                    "It keeps your notes and pictures there, as you type them.")),
            """
                    Your notes are kept on this computer, in a folder in your home folder:
                      Windows:          C:\\Users\\(your name)\\.dframework\\dscribbler
                      Linux and macOS:  ~/.dframework/dscribbler
                    To keep a copy, close DScribbler and copy that folder. If DScribbler has been used on this
                    computer before, it opens the notes that are there.

                    The version in the browser and the ones in their own window share these notes. Close one
                    before you open another.""", DeckLogin.OFFERED_TO_OWNER, loginTopics("DScribbler"));

    /** DVisualiser, for graphs. */
    public static final OwnProgram DVISUALISER = new OwnProgram("dvisualiser", "DVisualiser", "processes",
            "Graphs of equations: type several, one under another, such as y = x^2 or "
                    + "y = a*x^2 + b*x + c, and see them all on one graph, each in its own colour. Each letter has a box for its "
                    + "value, and the graph is drawn again as you type. It opens in its own window and carries on if Master Studio "
                    + "closes. Open in browser starts the web version, which draws the same graphs in your browser.",
            Map.of(Toolkit.SWING, "com.dframework.dvisualiser.swing.DVisualiserApp",
                    Toolkit.JAVAFX, "com.dframework.dvisualiser.fx.DVisualiserFx"),
            "DVisualiser's window opens. Type an equation, such as y = x^2, to see its graph.",
            Optional.of(new OwnProgram.Server("com.dframework.dvisualiser.web.DVisualiserWeb", "dvisualiser", 8400, "works out the graphs",
                    "It works out the graphs and keeps none of your equations. Save them to a file on your own computer.")),
            """
                    Your equations are kept only in the files you save, where you choose to save them. The theme
                    and the icons you choose are remembered on this computer.""", DeckLogin.OFFERED, loginTopics("DVisualiser"));

    /** DPaint, for pictures. */
    public static final OwnProgram DPAINT = new OwnProgram("dpaint", "DPaint", "theme",
            "Paint on pictures: open a PNG, a JPEG or a GIF, or start with a blank one. Draw with a "
                    + "pencil, lines, rectangles and ellipses, fill an area with colour, crop it, scale it, and save it as a PNG or "
                    + "a JPEG. It opens in its own window and carries on if Master Studio closes. Open in browser starts the web "
                    + "version, which paints in the same way in your browser. Your pictures stay on this computer.",
            Map.of(Toolkit.SWING, "com.dframework.dpaint.swing.DPaintApp", Toolkit.JAVAFX, "com.dframework.dpaint.fx.DPaintFx"),
            "DPaint's window opens, with a blank picture to draw on. Press F1 for help.",
            Optional.of(new OwnProgram.Server("com.dframework.dpaint.web.DPaintWeb", "dpaint", 8500, "does the painting",
                    "It has your pictures only in its memory, so a restart, an update or a long time away loses any that you haven't "
                            + "saved. Save them to your own computer often.")),
            """
                    Your pictures are kept only in the files you save, where you choose to save them. The theme
                    and icons you choose, and where your recent files are, are remembered on this computer.""", DeckLogin.OFFERED, loginTopics("DPaint"));

    /** Office, whose first program is DVerba, for documents. */
    public static final OwnProgram OFFICE = new OwnProgram("office", "Office", "file",
            "A small office suite. For now it has DVerba, a word processor: write with headings, fonts, colours, lists, "
                    + "links and pictures, on pages that look as they will print. It opens and saves rich text and plain text, and saves "
                    + "as PDF. It opens in its own window and carries on if Master Studio closes. Open in browser starts the web version, "
                    + "with the same pages in your browser. Your documents stay on this computer.",
            Map.of(Toolkit.SWING, "com.dframework.office.swing.OfficeApp", Toolkit.JAVAFX, "com.dframework.office.fx.OfficeFx"),
            "Office's window opens, with a blank document in DVerba to write on. Press F1 for help.",
            Optional.of(new OwnProgram.Server("com.dframework.office.web.OfficeWeb", "office", 8600, "sets out the pages",
                    "It has your documents only in its memory, so a restart, an update or a long time away loses any that you haven't "
                            + "saved. Save them to your own computer often.")),
            """
                    Your documents are kept only in the files you save, where you choose to save them. The theme
                    and icons you choose, and where your recent files are, are remembered on this computer.""", DeckLogin.OFFERED, loginTopics("Office"));

    /** What README.txt says about the login that's off at first, the same for every App Deck that has it. */
    private static List<OwnProgram.Topic> loginTopics(String name) {
        return List.of(new OwnProgram.Topic("Asking for a login", """
                        %1$s opens without a login. To have it ask for one on this computer, choose Login in the
                        Admin group, choose a user name and password, and press Turn on.
                        A login doesn't encrypt the files on the computer.""".formatted(name), false),
                new OwnProgram.Topic("Using it from other computers", """
                        Only this computer can open it, unless you start it with --network. Then it always asks for a
                        login, and it needs the owner's first password before it starts. On Windows:
                          set %2$s=(the password)
                          run.bat --network
                        On Linux and macOS:
                          %2$s='(the password)' sh run.sh --network
                        The owner's user name is owner. Passwords cross the network as they're typed, so on any
                        network you don't trust, put a web server with HTTPS in front of it, and start this with
                        --proxy instead of --network.""".formatted(name, OwnerSetting.PASSWORD), true));
    }

    private static final List<OwnProgram> ALL = List.of(TRACKER_THREE, DSCRIBBLER, DVISUALISER, DPAINT, OFFICE);

    private OwnPrograms() {
    }

    /** Every one, in the order Master Studio shows them. */
    public static List<OwnProgram> all() {
        return ALL;
    }
}

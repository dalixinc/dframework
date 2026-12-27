package com.dframework.demo;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.dframework.core.applet.StandaloneDeck;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.util.SwingIcons;
import com.dframework.swing.util.WrappedText;

/**
 * The App Decks group's screen for one App Deck that runs as its own application, such as Tracker Three: a button
 * that starts it in its own window and its own process, and the command that does it. The JavaFX showcase's
 * {@code DeckPage} is the same screen.
 */
final class DeckScreen extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Tracker Three for Swing, from the jars the build puts beside this demo. */
    static final StandaloneDeck TRACKER_THREE = new StandaloneDeck("tracker-three", "Tracker Three",
            "com.dframework.tracker.swing.TrackerThreeApp");

    /** Tracker Three for the web: its server, started with --open, which opens it in the browser. */
    static final StandaloneDeck TRACKER_THREE_WEB = new StandaloneDeck("tracker-three-web", "Tracker Three for the web",
            "com.dframework.tracker.web.TrackerWeb");

    /** DScribbler for Swing, from the jars the build puts beside this program. */
    static final StandaloneDeck DSCRIBBLER = new StandaloneDeck("dscribbler", "DScribbler",
            "com.dframework.dscribbler.swing.DScribblerApp");

    /** DScribbler for the web: its server, started with --open, which opens it in the browser. */
    static final StandaloneDeck DSCRIBBLER_WEB = new StandaloneDeck("dscribbler-web", "DScribbler for the web",
            "com.dframework.dscribbler.web.DScribblerWeb");

    /** DVisualiser for Swing, from the jars the build puts beside this program. */
    static final StandaloneDeck DVISUALISER = new StandaloneDeck("dvisualiser", "DVisualiser",
            "com.dframework.dvisualiser.swing.DVisualiserApp");

    /** DVisualiser for the web: its server, started with --open, which opens it in the browser. */
    static final StandaloneDeck DVISUALISER_WEB = new StandaloneDeck("dvisualiser-web", "DVisualiser for the web",
            "com.dframework.dvisualiser.web.DVisualiserWeb");

    static final String DVISUALISER_INTRO = "Graphs of equations: type several, one under another, such as y = x^2 or "
            + "y = a*x^2 + b*x + c, and see them all on one graph, each in its own colour. Each letter has a box for its "
            + "value, and the graph is drawn again as you type. It opens in its own window and carries on if Master Studio "
            + "closes. Open in browser starts the web version, which draws the same graphs in your browser.";

    /** DPaint for Swing, from the jars the build puts beside this program. */
    static final StandaloneDeck DPAINT = new StandaloneDeck("dpaint", "DPaint",
            "com.dframework.dpaint.swing.DPaintApp");

    /** DPaint for the web: its server, started with --open, which opens it in the browser. */
    static final StandaloneDeck DPAINT_WEB = new StandaloneDeck("dpaint-web", "DPaint for the web",
            "com.dframework.dpaint.web.DPaintWeb");

    static final String DPAINT_INTRO = "Paint on pictures: open a PNG, a JPEG or a GIF, or start with a blank one. Draw with a "
            + "pencil, lines, rectangles and ellipses, fill an area with colour, crop it, scale it, and save it as a PNG or "
            + "a JPEG. It opens in its own window and carries on if Master Studio closes. Open in browser starts the web "
            + "version, which paints in the same way in your browser. Your pictures stay on this computer.";

    static final String DSCRIBBLER_INTRO = "A place to put down whatever you hear, read or think, inspired by "
            + "Microsoft OneNote: notebooks, sections and pages of text and pictures on one screen, saved as you type, "
            + "with a search across every page. It opens in its own window and carries on if Master Studio closes. Your "
            + "notes are kept on this computer, in .dframework/dscribbler in your home folder. Open in browser starts the "
            + "web version, with the same notes: close one DScribbler before you open the other.";

    /** What the web version is started with: open it in the browser once it's ready. */
    static final List<String> WEB_ARGS = List.of("--open");

    static final String TRACKER_THREE_INTRO = "Tracker Two, the Visual Basic 6 call tracker, rebuilt in Java as an "
            + "App Deck that runs on its own: a splash, a login, then Logging, Reports and Admin, showing only what "
            + "each user's access level allows. It opens in its own window and carries on if Master Studio closes. "
            + "Log in as alex (Super User), jordan, priya or tom; the first time, each chooses a password. "
            + "Open in browser starts the web version: the same screens, bar and database, served on this computer "
            + "and opened in your browser.";

    private final transient StandaloneDeck deck;
    private final transient StandaloneDeck web;
    final WrappedText status = new WrappedText("");
    final JButton open;
    /** Starts the web version, or null when there isn't one. */
    final JButton browser;

    DeckScreen(StandaloneDeck deck, String intro, String iconId) {
        this(deck, null, intro, iconId);
    }

    /** @param web its web version, started with {@link #WEB_ARGS}, or {@code null} */
    DeckScreen(StandaloneDeck deck, StandaloneDeck web, String intro, String iconId) {
        super(new BorderLayout());
        this.deck = deck;
        this.web = web;
        open = new JButton("Open " + deck.name());
        browser = web == null ? null : new JButton("Open in browser");

        JLabel heading = new JLabel(deck.name());
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() * 1.3f));
        heading.setIconTextGap(10);
        heading.setIcon(SwingIcons.small(iconId, 32).orElse(null));
        SwingIcons.onChange(() -> heading.setIcon(SwingIcons.small(iconId, 32).orElse(null)));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        buttons.add(open);
        if (browser != null) {
            buttons.add(browser);
        }
        buttons.setAlignmentX(LEFT_ALIGNMENT);

        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        for (JComponent part : new JComponent[] {heading, new WrappedText(intro), status}) {
            part.setAlignmentX(LEFT_ALIGNMENT);
            column.add(part);
            column.add(Box.createVerticalStrut(12));
        }
        column.add(buttons);
        add(column, BorderLayout.NORTH);

        open.addActionListener(e -> start());
        Optional<String> classPath = deck.classPath(DemoApp.class);
        open.setEnabled(classPath.isPresent());
        String said = classPath.map(path -> "Under the hood: " + String.join(" ", deck.command("…")))
                .orElse(deck.name() + " isn't installed with this Master Studio. Run it with ./gradlew "
                        + ":dframework-demo:run, or from its download, which has a " + deck.id() + " folder.");
        if (web != null) {
            browser.addActionListener(e -> startWeb());
            Optional<String> webPath = web.classPath(DemoApp.class);
            browser.setEnabled(webPath.isPresent());
            said += webPath.map(path -> " For the browser: " + String.join(" ", web.command("…", WEB_ARGS)))
                    .orElse(" " + web.name() + " isn't installed with this Master Studio: its download has a " + web.id()
                            + " folder.");
        }
        status.setText(said);
    }

    /** Starts the web version in its own process, which opens the browser when it's ready. */
    void startWeb() {
        try {
            web.start(DemoApp.class, WEB_ARGS);
            toast(DToast.Type.SUCCESS, web.name() + " is starting, and will open in your browser.");
        } catch (IOException e) {
            status.setText(e.getMessage());
            toast(DToast.Type.ERROR, "Can't start " + web.name());
        }
    }

    /** Starts it in its own process. */
    void start() {
        try {
            deck.start(DemoApp.class);
            toast(DToast.Type.SUCCESS, deck.name() + " is starting in its own window.");
        } catch (IOException e) {
            status.setText(e.getMessage());
            toast(DToast.Type.ERROR, "Can't start " + deck.name());
        }
    }

    private void toast(DToast.Type type, String message) {
        if (isShowing()) {
            DToast.builder(this).type(type).message(message).show();
        }
    }
}

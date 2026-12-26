package com.dframework.demo;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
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

    static final String TRACKER_THREE_INTRO = "Tracker Two, the Visual Basic 6 call tracker, rebuilt in Java as an "
            + "App Deck that runs on its own: a splash, a login, then Logging, Reports and Admin, showing only what "
            + "each user's access level allows. It opens in its own window and carries on if this demo closes. "
            + "Log in as alex (Super User), jordan, priya or tom; the first time, each chooses a password.";

    private final transient StandaloneDeck deck;
    final WrappedText status = new WrappedText("");
    final JButton open;

    DeckScreen(StandaloneDeck deck, String intro, String iconId) {
        super(new BorderLayout());
        this.deck = deck;
        open = new JButton("Open " + deck.name());

        JLabel heading = new JLabel(deck.name());
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() * 1.3f));
        heading.setIconTextGap(10);
        SwingIcons.onChange(() -> heading.setIcon(SwingIcons.small(iconId, 32).orElse(null)));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        buttons.add(open);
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
        status.setText(classPath.map(path -> "Under the hood: " + String.join(" ", deck.command("…")))
                .orElse(deck.name() + " isn't installed with this demo. Run the demo with ./gradlew "
                        + ":dframework-demo:run, or from its download, which has a " + deck.id() + " folder."));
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

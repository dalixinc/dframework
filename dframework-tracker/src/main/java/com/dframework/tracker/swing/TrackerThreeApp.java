package com.dframework.tracker.swing;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.plugin.DMetaCreator;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerDeck;
import com.dframework.tracker.TrackerInfo;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.report.Reports;
import java.awt.BorderLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

/**
 * Tracker Three for Swing, as its own application: the splash, then the login, then the App Deck, with the Outlook
 * bar showing only what the user's access level allows.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with Tracker Three, as the Meta
 * Creator's Test run does after Cartridges are added to it.
 */
public final class TrackerThreeApp {

    /** How long the splash stays, at the least, as Tracker Two's did. */
    static final int SPLASH_MILLIS = 2000;

    private TrackerThreeApp() {
    }

    public static void main(String[] args) {
        Path deck = null;
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals("--applet")) {
                deck = Path.of(args[i + 1]);
            }
        }
        Path file = deck;
        SwingUtilities.invokeLater(() -> start(file));
    }

    private static void start(Path deck) {
        ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.METAL);
        JWindow splash = Branding.splash();
        splash.setVisible(true);
        long shown = System.currentTimeMillis();
        new SwingWorker<Tracker, Void>() {
            @Override
            protected Tracker doInBackground() throws Exception {
                Tracker tracker = Tracker.get();
                Reports.warmUp();
                return tracker;
            }

            @Override
            protected void done() {
                int wait = (int) Math.max(0, SPLASH_MILLIS - (System.currentTimeMillis() - shown));
                Timer timer = new Timer(wait, e -> {
                    splash.dispose();
                    try {
                        logIn(get(), deck);
                    } catch (InterruptedException | ExecutionException ex) {
                        fail("Tracker Three can't open its database", ex.getCause() == null ? ex : ex.getCause());
                    }
                });
                timer.setRepeats(false);
                timer.start();
            }
        }.execute();
    }

    private static void logIn(Tracker tracker, Path deck) {
        JDialog dialog = new JDialog((JFrame) null, "Log in to " + TrackerInfo.NAME, true);
        dialog.setName("login");
        PageView view = new PageView(new LoginPage(tracker, session -> dialog.dispose()), outcome -> { });
        JPanel panel = new JPanel(new BorderLayout());
        JLabel logo = new JLabel(Branding.logo(260));
        logo.setOpaque(true);
        logo.setBackground(Branding.paper());
        logo.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(logo, BorderLayout.NORTH);
        panel.add(view, BorderLayout.CENTER);
        dialog.setContentPane(panel);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        view.start();
        dialog.pack();
        // Room for the longer messages, such as choosing a first password, without a scroll bar.
        dialog.setSize(Math.max(dialog.getWidth(), 640), dialog.getHeight() + 90);
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(null);
        view.focusFirst();
        dialog.setVisible(true);
        if (tracker.session().isEmpty()) {
            System.exit(0);
        }
        openDeck(tracker, tracker.session().get(), deck);
    }

    /** Shows the App Deck for someone logged in, and gives back its window. */
    static DApplet openDeck(Tracker tracker, Session session, Path deck) {
        try {
            AppletConfig config = TrackerDeck.forSession(TrackerDeck.read(deck), session);
            DApplet applet = DApplet.create(config);
            JFrame frame = applet.frame();
            applet.setAbout(() -> Branding.showAbout(frame));
            frame.setTitle(TrackerDeck.title(tracker, session));
            if (session.may(AccessFlag.SET_SYSTEM_PARAMETERS)) {
                JMenu tools = new JMenu("Tools");
                JMenuItem creator = new JMenuItem("Meta Creator\u2026");
                creator.setToolTipText("Add Cartridges to Tracker Three's App Deck, and test run it");
                creator.addActionListener(e -> metaCreator(applet));
                tools.add(creator);
                frame.getJMenuBar().add(tools, frame.getJMenuBar().getMenuCount() - 1);
            }
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    tracker.closing();
                }
            });
            Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "tracker-three-shutdown"));
            frame.setVisible(true);
            return applet;
        } catch (AppletException e) {
            fail("Tracker Three can't start", e);
            return null;
        }
    }

    private static void metaCreator(DApplet applet) {
        DMetaCreator creator = new DMetaCreator(applet.host());
        creator.allowTestRun(TrackerThreeApp.class);
        JFrame window = new JFrame("Meta Creator - " + TrackerInfo.NAME);
        window.setContentPane(creator);
        window.setSize(960, 600);
        window.setLocationRelativeTo(applet.frame());
        window.setVisible(true);
    }

    private static void fail(String what, Throwable e) {
        System.err.println(what + ": " + e.getMessage());
        JOptionPane.showMessageDialog(null, e.getMessage(), what, JOptionPane.ERROR_MESSAGE);
        System.exit(1);
    }
}

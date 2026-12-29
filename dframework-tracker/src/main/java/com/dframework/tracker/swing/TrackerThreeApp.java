package com.dframework.tracker.swing;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.export.AppDeckFile;
import com.dframework.core.export.OwnExport;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.plugin.DMetaCreator;
import com.dframework.swing.plugin.DOwnExportDialog;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Help;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerDeck;
import com.dframework.tracker.TrackerInfo;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.report.Reports;
import java.awt.BorderLayout;
import java.awt.Dialog.ModalityType;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.List;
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

    /** How long the login is kept in front of every other window as it opens. */
    static final int FRONT_MILLIS = 1000;

    /** The Outlook bar's group for the help and About. */
    static final String HELP = "Help";

    private TrackerThreeApp() {
    }

    public static void main(String[] args) {
        Path file = AppDeckFile.given(List.of(args)).orElse(null);
        SwingUtilities.invokeLater(() -> start(file));
    }

    private static void start(Path deck) {
        ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.METAL);
        JWindow splash = Branding.splash();
        splash.setAlwaysOnTop(true);   // or it can open behind the window Tracker Three was started from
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
        JDialog dialog = loginWindow();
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
        HelpWindow.openWithF1(dialog, Help.DECK);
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

    /**
     * The login's empty window. It's owned by no window at all: given a null frame, Swing uses a hidden one, and
     * Windows then gives the login no taskbar button, so behind another window it can't be found. It also comes to the
     * front as it opens, which Windows doesn't let a program started from a terminal do just by asking.
     */
    static JDialog loginWindow() {
        JDialog dialog = new JDialog((Window) null, "Log in to " + TrackerInfo.NAME, ModalityType.APPLICATION_MODAL);
        dialog.setName("login");
        dialog.setIconImages(Branding.icons());
        dialog.setAlwaysOnTop(true);
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                dialog.toFront();
                // In front once is enough: after that, other windows may cover it.
                Timer timer = new Timer(FRONT_MILLIS, done -> dialog.setAlwaysOnTop(false));
                timer.setRepeats(false);
                timer.start();
            }
        });
        return dialog;
    }

    /** Shows the App Deck for someone logged in, and gives back its window. */
    static DApplet openDeck(Tracker tracker, Session session, Path deck) {
        try {
            AppletConfig whole = TrackerDeck.read(deck);
            AppletConfig config = TrackerDeck.forSession(whole, session);
            DApplet applet = DApplet.create(config);
            JFrame frame = applet.frame();
            frame.setIconImages(Branding.icons());
            applet.setAbout(() -> Branding.showAbout(frame));
            fillExport(applet, session, export(whole));
            fillHelp(applet);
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

    /**
     * The export, on the File menu and in the Outlook bar's Admin group, for those whose access level has that group. The
     * Outlook bar is as they may see it, but the export is of the whole App Deck.
     */
    static void fillExport(DApplet applet, Session session, OwnExport export) {
        if (session.may(AccessFlag.ADMIN_BAR)) {
            DOwnExportDialog.addToMenu(applet, export);
            DOwnExportDialog.addToBar(applet, TrackerInfo.ADMIN, export);
        }
    }

    /** Exports Tracker Three with this App Deck. None of its data goes in. */
    static OwnExport export(AppletConfig deck) {
        return DOwnExportDialog.of(TrackerInfo.PROGRAM, TrackerThreeApp.class, deck);
    }

    /**
     * The help, on the Help menu, with F1, and in an Outlook bar group with About. It's a group of its own, as Admin is only
     * for those whose access level has it, and the help is for everyone.
     */
    static void fillHelp(DApplet applet) {
        HelpWindow.addToMenu(applet, Help.DECK);
        HelpWindow.addToBar(applet, HELP, Help.DECK);
        applet.addBarCommand(HELP, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> Branding.showAbout(applet.frame()));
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
        JDialog dialog = new JOptionPane(e.getMessage(), JOptionPane.ERROR_MESSAGE).createDialog(null, what);
        dialog.setAlwaysOnTop(true);   // it has no taskbar button, so it mustn't be hidden
        dialog.setVisible(true);
        System.exit(1);
    }
}

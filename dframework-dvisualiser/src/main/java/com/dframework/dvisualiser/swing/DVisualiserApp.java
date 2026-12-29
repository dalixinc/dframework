package com.dframework.dvisualiser.swing;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.icon.DIcons;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Help;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.plugin.DLogin;
import com.dframework.swing.plugin.DOwnExportDialog;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * DVisualiser for Swing, as its own application.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with DVisualiser, such as one with more
 * Cartridges.
 */
public final class DVisualiserApp {

    /** How long the window is kept in front of every other as it opens. */
    private static final int FRONT_MILLIS = 1000;

    private DVisualiserApp() {
    }

    public static void main(String[] args) {
        Path deck = DVisualiserInfo.deckArgument(List.of(args));
        SwingUtilities.invokeLater(() -> start(deck));
    }

    private static void start(Path deck) {
        ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.METAL);
        enter(deck, DLogin.of(DVisualiserInfo.PROGRAM, icons(), dialog -> {
            HelpWindow.openWithF1(dialog, Help.DECK);
            return HelpWindow.button(Help.DECK);
        }));
    }

    /** Opens the window, once whoever it is has logged in, if they have to. */
    private static void enter(Path deck, DLogin login) {
        if (!login.enter()) {
            System.exit(0);
        }
        try {
            AppletConfig config = DVisualiserInfo.deck(deck);
            DApplet applet = DApplet.create(config);
            JFrame frame = applet.frame();
            frame.setIconImages(icons());
            applet.setAbout(() -> Branding.showAbout(frame));
            fillFileMenu(applet);
            fillAdmin(applet, export(config));
            login.addTo(applet, DVisualiserInfo.ADMIN, () -> mayClose(applet), () -> enter(deck, login));
            askBeforeClosing(applet);
            // Closing the window ends the program.
            Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dvisualiser-shutdown"));
            comeToTheFront(frame);
            frame.setVisible(true);
            equations(applet, view -> view.onTitle(frame::setTitle));   // there's no view until it's shown
        } catch (AppletException e) {
            fail(e);
        }
    }

    /**
     * The help, on the Help menu, with F1, and the export, on the File menu. Both are in the Outlook bar's Admin group too, with
     * About. The screen stays as it is.
     */
    static void fillAdmin(DApplet applet, OwnExport export) {
        DOwnExportDialog.addToMenu(applet, export);
        HelpWindow.addToMenu(applet, Help.DECK);
        HelpWindow.addToBar(applet, DVisualiserInfo.ADMIN, Help.DECK);
        DOwnExportDialog.addToBar(applet, DVisualiserInfo.ADMIN, export);
        applet.addBarCommand(DVisualiserInfo.ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> Branding.showAbout(applet.frame()));
    }

    /** Exports DVisualiser with the App Deck it's showing. */
    static OwnExport export(AppletConfig deck) {
        return DOwnExportDialog.of(DVisualiserInfo.PROGRAM, DVisualiserApp.class, deck);
    }

    private static List<Image> icons() {
        return Stream.of(32, 64).flatMap(size -> DIcons.spectrum(DVisualiserInfo.EQUATIONS_ICON, size, false).stream()).map(url -> new ImageIcon(url).getImage()).toList();
    }

    /** Windows can open a program started from another one behind it, so the window starts in front of all others. */
    private static void comeToTheFront(JFrame frame) {
        frame.setAlwaysOnTop(true);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                frame.toFront();
                Timer timer = new Timer(FRONT_MILLIS, done -> frame.setAlwaysOnTop(false));
                timer.setRepeats(false);
                timer.start();
            }
        });
    }

    /** New, Open, Save and Save As, for the equations. */
    static void fillFileMenu(DApplet applet) {
        int ctrl = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        applet.addFileCommand("New", KeyStroke.getKeyStroke(KeyEvent.VK_N, ctrl), () -> equations(applet, EquationsView::startNew));
        applet.addFileCommand("Open...", KeyStroke.getKeyStroke(KeyEvent.VK_O, ctrl), () -> equations(applet, EquationsView::open));
        applet.addFileCommand("Save", KeyStroke.getKeyStroke(KeyEvent.VK_S, ctrl), () -> equations(applet, EquationsView::save));
        applet.addFileCommand("Save As...", KeyStroke.getKeyStroke(KeyEvent.VK_S, ctrl | InputEvent.SHIFT_DOWN_MASK),
                () -> equations(applet, EquationsView::saveAs));
    }

    private static void equations(DApplet applet, Consumer<EquationsView> run) {
        applet.goTo(EquationsView.class).ifPresent(run);
    }

    /** Equations that aren't saved are asked about first, and the window stays if that's cancelled. */
    private static void askBeforeClosing(DApplet applet) {
        JFrame frame = applet.frame();
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (mayClose(applet)) {
                    System.exit(0);
                }
            }
        });
    }

    private static boolean mayClose(DApplet applet) {
        return applet.goTo(EquationsView.class).map(EquationsView::mayLeave).orElse(true);
    }

    private static void fail(Exception e) {
        String what = DVisualiserInfo.NAME + " can't start";
        System.err.println(what + ": " + e.getMessage());
        JDialog dialog = new JOptionPane(e.getMessage(), JOptionPane.ERROR_MESSAGE).createDialog(null, what);
        dialog.setAlwaysOnTop(true);   // it has no taskbar button, so it mustn't be hidden
        dialog.setVisible(true);
        System.exit(1);
    }
}

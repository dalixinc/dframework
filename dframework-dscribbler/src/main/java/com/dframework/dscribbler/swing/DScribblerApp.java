package com.dframework.dscribbler.swing;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.icon.DIcons;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Help;
import com.dframework.dscribbler.Notes;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.plugin.DLogin;
import com.dframework.swing.plugin.DOwnExportDialog;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import java.awt.Image;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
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
 * DScribbler for Swing, as its own application.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with DScribbler, such as one with more
 * Cartridges.
 */
public final class DScribblerApp {

    /** How long the window is kept in front of every other as it opens. */
    private static final int FRONT_MILLIS = 1000;

    private DScribblerApp() {
    }

    public static void main(String[] args) {
        Path deck = DScribblerInfo.deckArgument(List.of(args));
        SwingUtilities.invokeLater(() -> start(deck));
    }

    private static void start(Path deck) {
        ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.METAL);
        enter(deck, DLogin.of(DScribblerInfo.PROGRAM, icons(), dialog -> {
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
            Notes.get();
            AppletConfig config = DScribblerInfo.deck(deck);
            DApplet applet = DApplet.create(config);
            JFrame frame = applet.frame();
            frame.setIconImages(icons());
            applet.setAbout(() -> Branding.showAbout(frame));
            fillFileMenu(applet);
            fillAdmin(applet, export(config));
            login.addTo(applet, DScribblerInfo.ADMIN, () -> true, () -> enter(deck, login));
            // Closing the window ends the program, and this saves what was typed last.
            Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dscribbler-shutdown"));
            comeToTheFront(frame);
            frame.setVisible(true);
        } catch (IOException | AppletException e) {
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
        HelpWindow.addToBar(applet, DScribblerInfo.ADMIN, Help.DECK);
        DOwnExportDialog.addToBar(applet, DScribblerInfo.ADMIN, export);
        applet.addBarCommand(DScribblerInfo.ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> Branding.showAbout(applet.frame()));
    }

    /** Exports DScribbler with the App Deck it's showing. */
    static OwnExport export(AppletConfig deck) {
        return DOwnExportDialog.of(DScribblerInfo.PROGRAM, DScribblerApp.class, deck);
    }

    private static List<Image> icons() {
        return Stream.of(32, 64).flatMap(size -> DIcons.jewel(DScribblerInfo.NOTES_ICON, size).stream()).map(url -> new ImageIcon(url).getImage()).toList();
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

    /** The three things to add. There's no Save, because a page is saved as it's typed. */
    static void fillFileMenu(DApplet applet) {
        int ctrl = System.getProperty("os.name").startsWith("Mac") ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
        applet.addFileCommand("New Page", KeyStroke.getKeyStroke(KeyEvent.VK_N, ctrl), () -> notes(applet, NotesView::addPage));
        applet.addFileCommand("New Section...", KeyStroke.getKeyStroke(KeyEvent.VK_T, ctrl),
                () -> notes(applet, NotesView::addSection));
        applet.addFileCommand("New Notebook...", KeyStroke.getKeyStroke(KeyEvent.VK_N, ctrl | InputEvent.SHIFT_DOWN_MASK),
                () -> notes(applet, NotesView::addNotebook));
    }

    private static void notes(DApplet applet, Consumer<NotesView> run) {
        applet.goTo(NotesView.class).ifPresent(run);
    }

    private static void fail(Exception e) {
        String what = DScribblerInfo.NAME + " can't start";
        System.err.println(what + ": " + e.getMessage());
        JDialog dialog = new JOptionPane(e.getMessage(), JOptionPane.ERROR_MESSAGE).createDialog(null, what);
        dialog.setAlwaysOnTop(true);   // it has no taskbar button, so it mustn't be hidden
        dialog.setVisible(true);
        System.exit(1);
    }
}

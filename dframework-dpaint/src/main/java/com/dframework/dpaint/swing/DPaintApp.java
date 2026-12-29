package com.dframework.dpaint.swing;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.icon.DIcons;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Help;
import com.dframework.core.applet.Recent;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.plugin.DLogin;
import com.dframework.swing.plugin.DOwnExportDialog;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import java.awt.Container;
import java.awt.Image;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * DPaint for Swing, as its own application.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with DPaint, such as one with more
 * Cartridges.
 */
public final class DPaintApp {

    /** How long the window is kept in front of every other as it opens. */
    private static final int FRONT_MILLIS = 1000;

    private DPaintApp() {
    }

    public static void main(String[] args) {
        Path deck = DPaintInfo.deckArgument(List.of(args));
        SwingUtilities.invokeLater(() -> start(deck));
    }

    private static void start(Path deck) {
        ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.METAL);
        enter(deck, DLogin.of(DPaintInfo.PROGRAM, icons(), dialog -> {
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
            AppletConfig config = DPaintInfo.deck(deck);
            DApplet applet = DApplet.create(config);
            OwnExport export = export(config);
            JFrame frame = applet.frame();
            frame.setIconImages(icons());
            applet.setAbout(() -> Branding.showAbout(frame));
            fillFileMenu(applet, export);
            fillHelpMenu(applet);
            fillAdmin(applet, export);
            login.addTo(applet, DPaintInfo.ADMIN, () -> mayClose(frame.getContentPane()), () -> enter(deck, login));
            // The screen takes what's dropped on it. This is for the rest of the window.
            frame.getRootPane().setTransferHandler(new FileDrop(files -> paint(applet, view -> view.openDropped(files))));
            // Closing the window ends the program.
            Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dpaint-shutdown"));
            askBeforeClosing(frame);
            comeToTheFront(frame);
            frame.setVisible(true);
        } catch (AppletException e) {
            fail(e);
        }
    }

    private static List<Image> icons() {
        return Stream.of(32, 64).flatMap(size -> DIcons.spectrum(DPaintInfo.PAINT_ICON, size, false).stream()).map(url -> new ImageIcon(url).getImage()).toList();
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

    /** A picture that isn't saved is asked about first, and the window stays if that's cancelled. */
    private static void askBeforeClosing(JFrame frame) {
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (mayClose(frame.getContentPane())) {
                    System.exit(0);
                }
            }
        });
    }

    private static boolean mayClose(Container container) {
        return views(container).allMatch(PaintView::mayLeave);
    }

    private static Stream<PaintView> views(Container container) {
        return Arrays.stream(container.getComponents()).flatMap(each -> each instanceof PaintView view ? Stream.of(view)
                : each instanceof Container inside ? views(inside) : Stream.empty());
    }

    /** New, Open, Save and Save As, which the toolbar has too, with the same keys, and the export. */
    static void fillFileMenu(DApplet applet, OwnExport export) {
        int ctrl = PaintView.menuKey();
        applet.addFileCommand("New...", KeyStroke.getKeyStroke(KeyEvent.VK_N, ctrl), () -> paint(applet, PaintView::startNew));
        applet.addFileCommand("Open...", KeyStroke.getKeyStroke(KeyEvent.VK_O, ctrl), () -> paint(applet, PaintView::open));
        applet.addFileList("Open Recent", menu -> paint(applet, view -> fillRecent(menu, view)));
        applet.addFileCommand("Save", KeyStroke.getKeyStroke(KeyEvent.VK_S, ctrl), () -> paint(applet, PaintView::save));
        applet.addFileCommand("Save As...", KeyStroke.getKeyStroke(KeyEvent.VK_S, ctrl | InputEvent.SHIFT_DOWN_MASK),
                () -> paint(applet, PaintView::saveAs));
        DOwnExportDialog.addToMenu(applet, export);
    }

    /** The help, with F1, above About DPaint. */
    static void fillHelpMenu(DApplet applet) {
        HelpWindow.addToMenu(applet, Help.DECK);
    }

    /** The Outlook bar's Admin group. What it opens leaves the picture on screen. */
    static void fillAdmin(DApplet applet, OwnExport export) {
        HelpWindow.addToBar(applet, DPaintInfo.ADMIN, Help.DECK);
        DOwnExportDialog.addToBar(applet, DPaintInfo.ADMIN, export);
        applet.addBarCommand(DPaintInfo.ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> Branding.showAbout(applet.frame()));
    }

    /** Exports DPaint with the App Deck it's showing. */
    static OwnExport export(AppletConfig deck) {
        return DOwnExportDialog.of(DPaintInfo.PROGRAM, DPaintApp.class, deck);
    }

    private static void fillRecent(JMenu menu, PaintView view) {
        for (Path file : view.recent().files()) {
            JMenuItem item = menu.add(Recent.label(file));
            item.addActionListener(e -> view.open(file));
        }
        if (menu.getItemCount() == 0) {
            menu.add("No files yet").setEnabled(false);
            return;
        }
        menu.addSeparator();
        menu.add("Clear the List").addActionListener(e -> view.recent().clear());
    }

    private static void paint(DApplet applet, Consumer<PaintView> run) {
        applet.goTo(PaintView.class).ifPresent(run);
    }

    private static void fail(Exception e) {
        String what = DPaintInfo.NAME + " can't start";
        System.err.println(what + ": " + e.getMessage());
        JDialog dialog = new JOptionPane(e.getMessage(), JOptionPane.ERROR_MESSAGE).createDialog(null, what);
        dialog.setAlwaysOnTop(true);   // it has no taskbar button, so it mustn't be hidden
        dialog.setVisible(true);
        System.exit(1);
    }
}

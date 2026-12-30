package com.dframework.office.swing;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.Recent;
import com.dframework.core.export.OwnExport;
import com.dframework.core.icon.DIcons;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.office.Help;
import com.dframework.office.OfficeInfo;
import com.dframework.office.Recovering;
import com.dframework.office.numeri.BookCommands;
import com.dframework.office.recovery.Recovery;
import com.dframework.office.verba.Commands;
import com.dframework.office.verba.Commands.Command;
import com.dframework.office.verba.Typefaces;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.plugin.DLogin;
import com.dframework.swing.plugin.DOwnExportDialog;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.Image;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Office for Swing, as its own application.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with Office, such as one with more
 * Cartridges.
 */
public final class OfficeApp {

    /** How long the window is kept in front of every other as it opens. */
    private static final int FRONT_MILLIS = 1000;

    private OfficeApp() {
    }

    public static void main(String[] args) {
        Path deck = OfficeInfo.deckArgument(List.of(args));
        Thread.ofVirtual().start(Typefaces::here);   // looking for the fonts takes a moment, so it starts now
        Runtime.getRuntime().addShutdownHook(new Thread(OfficeInfo::closeRecovery, "office-recovery"));
        SwingUtilities.invokeLater(() -> start(deck));
    }

    private static void start(Path deck) {
        ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.METAL);
        enter(deck, DLogin.of(OfficeInfo.PROGRAM, icons(), dialog -> {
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
            Recovery recovery = OfficeInfo.recovery();   // theirs, even if someone else has logged in by the time this closes
            AppletConfig config = OfficeInfo.deck(deck);
            DApplet applet = DApplet.create(config);
            OwnExport export = export(config);
            JFrame frame = applet.frame();
            frame.setIconImages(icons());
            applet.setAbout(() -> Branding.showAbout(frame));
            fillFileMenu(applet, export);
            fillHelpMenu(applet);
            fillAdmin(applet, export);
            login.addTo(applet, OfficeInfo.ADMIN, () -> mayLeave(frame, recovery), () -> {
                OfficeInfo.closeRecovery();
                enter(deck, login);
            });
            // The page takes what's dropped on it. This is for the rest of the window.
            frame.getRootPane().setTransferHandler(new PageTransfer(() -> null, clipped -> {
                if (clipped.files() != null) {
                    use(applet, view -> view.desk().dropped(clipped.files()), view -> clipped.files().forEach(view.desk()::open));
                }
            }, true));
            // Closing the window ends the program.
            Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "office-shutdown"));
            askBeforeClosing(frame, recovery);
            comeToTheFront(frame);
            frame.setVisible(true);
            SwingUtilities.invokeLater(() -> RecoverDialog.offer(applet));
        } catch (AppletException e) {
            fail(e);
        }
    }

    private static List<Image> icons() {
        return Stream.of(32, 64).flatMap(size -> DIcons.spectrum(OfficeInfo.VERBA_ICON, size, false).stream()).map(url -> new ImageIcon(url).getImage()).toList();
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

    /** Each document that isn't saved is asked about first, and the window stays if that's cancelled. */
    private static void askBeforeClosing(JFrame frame, Recovery recovery) {
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (mayLeave(frame, recovery)) {
                    System.exit(0);
                }
            }
        });
    }

    private static boolean mayLeave(JFrame frame, Recovery recovery) {
        boolean may = views(frame.getContentPane(), VerbaView.class).allMatch(view -> view.desk().mayLeave())
                && views(frame.getContentPane(), NumeriView.class).allMatch(NumeriView::mayLeave);
        if (may) {
            recovery.mayGo();
        }
        return may;
    }

    private static <T> Stream<T> views(Container container, Class<T> kind) {
        return Arrays.stream(container.getComponents()).flatMap(each -> kind.isInstance(each) ? Stream.of(kind.cast(each))
                : each instanceof Container inside ? views(inside, kind) : Stream.empty());
    }

    /** What the toolbar has too, with the same keys, and the export. */
    static void fillFileMenu(DApplet applet, OwnExport export) {
        add(applet, "New", "Shortcut+N", commands -> commands.startNew, commands -> commands.startNew);
        add(applet, "Open...", "Shortcut+O", commands -> commands.open, commands -> commands.open);
        applet.addFileList("Open Recent", menu -> use(applet, view -> fillRecent(menu, view.desk().recent(), view.desk()::open),
                view -> fillRecent(menu, view.desk().recent(), view.desk()::open)));
        applet.addFileCommand(Recovering.TITLE + "...", null, () -> RecoverDialog.show(applet));
        add(applet, "Save", "Shortcut+S", commands -> commands.save, commands -> commands.save);
        add(applet, "Save As...", "Shortcut+Shift+S", commands -> commands.saveAs, commands -> commands.saveAs);
        add(applet, "Save as PDF...", "Shortcut+Shift+E", commands -> commands.savePdf, commands -> commands.savePdf);
        add(applet, "Page Setup...", "", commands -> commands.pageSetup, commands -> commands.pageSetup);
        add(applet, "Print...", "Shortcut+P", commands -> commands.print, commands -> commands.print);
        add(applet, "Close Document", "Shortcut+W", commands -> commands.close, commands -> commands.close);
        DOwnExportDialog.addToMenu(applet, export);
    }

    /** The help, with F1, above About Office. */
    static void fillHelpMenu(DApplet applet) {
        HelpWindow.addToMenu(applet, Help.DECK);
    }

    /** Exports Office with the App Deck it's showing. */
    static OwnExport export(AppletConfig deck) {
        return DOwnExportDialog.of(OfficeInfo.PROGRAM, OfficeApp.class, deck);
    }

    private static void add(DApplet applet, String words, String keys, Function<Commands, Command> verba, Function<BookCommands, BookCommands.Command> numeri) {
        applet.addFileCommand(words, keys.isEmpty() ? null : Keys.of(keys),
                () -> use(applet, view -> verba.apply(view.commands()).run().run(), view -> view.run(numeri.apply(view.commands()))));
    }

    /** The Outlook bar's Admin group. What it opens leaves the document on screen. */
    static void fillAdmin(DApplet applet, OwnExport export) {
        HelpWindow.addToBar(applet, OfficeInfo.ADMIN, Help.DECK);
        DOwnExportDialog.addToBar(applet, OfficeInfo.ADMIN, export);
        applet.addBarCommand(OfficeInfo.ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> Branding.showAbout(applet.frame()));
    }

    private static void fillRecent(JMenu menu, Recent recent, Consumer<Path> open) {
        for (Path file : recent.files()) {
            JMenuItem item = menu.add(Recent.label(file));
            item.addActionListener(e -> open.accept(file));
        }
        if (menu.getItemCount() == 0) {
            menu.add("No files yet").setEnabled(false);
            return;
        }
        menu.addSeparator();
        menu.add("Clear the List").addActionListener(e -> recent.clear());
    }

    /** Runs it in whichever is on the screen, or in DVerba if neither is. */
    static void use(DApplet applet, Consumer<VerbaView> verba, Consumer<NumeriView> numeri) {
        boolean sheets = views(applet.frame().getContentPane(), NumeriView.class).anyMatch(OfficeApp::onScreen);
        if (sheets || applet.goTo(VerbaView.class).map(view -> {
            verba.accept(view);
            return view;
        }).isEmpty()) {
            applet.goTo(NumeriView.class).ifPresent(numeri);
        }
    }

    /** Whether it's the one that's chosen, even before the window opens. */
    private static boolean onScreen(Component view) {
        for (Component each = view; each != null && !(each instanceof JFrame); each = each.getParent()) {
            if (!each.isVisible()) {
                return false;
            }
        }
        return true;
    }

    private static void fail(Exception e) {
        String what = OfficeInfo.NAME + " can't start";
        System.err.println(what + ": " + e.getMessage());
        JDialog dialog = new JOptionPane(e.getMessage(), JOptionPane.ERROR_MESSAGE).createDialog(null, what);
        dialog.setAlwaysOnTop(true);   // it has no taskbar button, so it mustn't be hidden
        dialog.setVisible(true);
        System.exit(1);
    }
}

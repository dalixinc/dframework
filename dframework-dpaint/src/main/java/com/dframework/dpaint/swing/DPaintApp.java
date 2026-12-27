package com.dframework.dpaint.swing;

import com.dframework.core.applet.AppletException;
import com.dframework.core.icon.DIcons;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.List;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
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
        try {
            DApplet applet = DApplet.create(DPaintInfo.deck(deck));
            JFrame frame = applet.frame();
            frame.setIconImages(java.util.stream.Stream.of(32, 64)
                    .flatMap(size -> DIcons.spectrum(DPaintInfo.PAINT_ICON, size, false).stream())
                    .map(url -> new ImageIcon(url).getImage()).toList());
            applet.setAbout(() -> Branding.showAbout(frame));
            // Closing the window ends the program.
            Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dpaint-shutdown"));
            askBeforeClosing(frame);
            comeToTheFront(frame);
            frame.setVisible(true);
        } catch (AppletException e) {
            fail(e);
        }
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
        for (Component each : container.getComponents()) {
            if (each instanceof PaintView view && !view.mayLeave()
                    || each instanceof Container inside && !mayClose(inside)) {
                return false;
            }
        }
        return true;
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

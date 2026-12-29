package com.dframework.dpaint.swing;

import com.dframework.dpaint.Brush;
import com.dframework.dpaint.Document;
import com.dframework.dpaint.Tool;
import com.dframework.dpaint.exported.MemoryPreferences;
import com.dframework.dpaint.exported.ProbeAgent;
import com.dframework.swing.nav.DOutlookBar;
import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ContainerEvent;
import java.awt.event.WindowEvent;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

/**
 * Uses an exported DPaint as someone would, from inside it, and prints what it saw: opens the picture named by
 * {@code probe.picture}, draws on it, saves it, and opens each window. ProbeAgent prepares it, or it starts
 * DPaint itself, for a Java that can't use an agent.
 */
final class SwingProbe implements Runnable {

    private SwingProbe() {
    }

    public static void main(String[] args) {
        prepare();
        DPaintApp.main(new String[0]);
    }

    private static void prepare() {
        ProbeAgent.printUtf8();
        MemoryPreferences.use();
        // Other tests, at the same time, may need the keyboard. A window hears of its parts before it shows.
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            Window window = SwingUtilities.getWindowAncestor(((ContainerEvent) event).getContainer());
            if (window != null && !window.isShowing()) {
                window.setFocusableWindowState(false);
            }
        }, AWTEvent.CONTAINER_EVENT_MASK);
        Thread probe = new Thread(new SwingProbe(), "probe");
        probe.setDaemon(true);
        probe.start();
    }

    @Override
    public void run() {
        int exit = 1;
        try {
            look();
            exit = 0;
        } catch (Exception | LinkageError | AssertionError e) {
            e.printStackTrace(System.out);
        }
        System.out.flush();
        Runtime.getRuntime().halt(exit);
    }

    private static void saw(String what) {
        System.out.println("saw " + what);
    }

    private static <T> T onSwing(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static Window showing(Predicate<Window> which, String what) throws Exception {
        for (int i = 0; i < 600; i++) {
            Optional<Window> found = onSwing(() -> Arrays.stream(Window.getWindows()).filter(Window::isShowing).filter(which).findFirst());
            if (found.isPresent()) {
                return found.get();
            }
            Thread.sleep(100);
        }
        throw new AssertionError(what + " didn't open");
    }

    private static Window dialog(String title) throws Exception {
        return showing(window -> window instanceof JDialog dialog && title.equals(dialog.getTitle()), title);
    }

    private static Stream<Component> all(Container container) {
        return Arrays.stream(container.getComponents())
                .flatMap(each -> each instanceof Container inside ? Stream.concat(Stream.of(each), all(inside)) : Stream.of(each));
    }

    private static <T> T part(Container container, Class<T> type) {
        return all(container).filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    /** Presses a menu's item, whose window may hold up what pressed it. */
    private static void press(JFrame frame, int menu, String text) {
        SwingUtilities.invokeLater(() -> {
            JMenu items = frame.getJMenuBar().getMenu(menu);
            for (int i = 0; i < items.getItemCount(); i++) {
                JMenuItem item = items.getItem(i);
                if (item != null && item.getText().equals(text)) {
                    item.doClick(0);
                    return;
                }
            }
            throw new AssertionError("no " + text);
        });
    }

    private static void draw(PaintView view) throws Exception {
        Field field = PaintView.class.getDeclaredField("document");
        field.setAccessible(true);
        Document document = (Document) field.get(view);
        onSwing(() -> {
            document.studio().press(new Brush(Tool.PENCIL, 0xC62828, 9, false, true, 100, 15), 5, 5);
            document.studio().drag(20, 5);
            document.studio().release();
            return null;
        });
    }

    private static void look() throws Exception {
        JFrame frame = (JFrame) showing(JFrame.class::isInstance, "DPaint's window");
        saw("window " + frame.getTitle() + ", icons " + !frame.getIconImages().isEmpty());
        saw("File " + onSwing(() -> all(frame.getJMenuBar().getMenu(0).getPopupMenu()).filter(JMenuItem.class::isInstance)
                .map(item -> ((JMenuItem) item).getText()).collect(Collectors.joining(", "))));
        saw("Admin " + part(frame.getContentPane(), DOutlookBar.class).getGroups().get(1).getItems().stream()
                .map(DOutlookBar.Item::getText).collect(Collectors.joining(", ")));
        PaintView view = part(frame.getContentPane(), PaintView.class);
        onSwing(() -> {
            view.open(Path.of(System.getProperty("probe.picture")));
            return null;
        });
        saw("opened " + view.about.getText());
        draw(view);
        press(frame, 0, "Save");
        onSwing(() -> null);
        saw("saved " + view.about.getText());

        draw(view);
        SwingUtilities.invokeLater(() -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        Window asked = dialog("Not Saved");
        saw("asked about the changes");
        onSwing(() -> {
            asked.dispose();
            return null;
        });
        saw("still open " + frame.isShowing());

        press(frame, 2, "DPaint Help");
        dialog("DPaint Help");
        saw("DPaint Help");
        press(frame, 2, "About DPaint");
        Window about = dialog("About DPaint");
        saw("about " + part(about, JTextArea.class).getText().lines().findFirst().orElse(""));
        onSwing(() -> {
            about.dispose();
            return null;
        });
        press(frame, 0, "Export DPaint…");
        Window export = dialog("Export DPaint");
        saw("export " + all(export).filter(JTextArea.class::isInstance).map(text -> ((JTextArea) text).getText())
                .filter(text -> text.contains("Not here")).map(text -> text.replace('\n', ' ')).collect(Collectors.joining(" | ")));
    }
}

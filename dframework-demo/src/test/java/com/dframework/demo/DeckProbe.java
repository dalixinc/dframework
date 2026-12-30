package com.dframework.demo;

import com.dframework.core.export.ExportKind;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.OwnPrograms;
import javax.swing.JRadioButton;
import com.dframework.dpaint.exported.MemoryPreferences;
import com.dframework.dpaint.exported.ProbeAgent;
import com.dframework.swing.nav.DOutlookBar;
import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.MenuElement;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/**
 * Uses a Swing App Deck that Master Studio exported, from inside the copy, as someone would, and prints what it saw. The
 * App Deck's id is in {@code probe.with}. It knows the program only by what's on the screen.
 */
final class DeckProbe implements Runnable {

    private DeckProbe() {
    }

    /** For a copy with its own Java, which can't use an agent. */
    public static void main(String[] args) throws ReflectiveOperationException {
        prepare();
        Class.forName(System.getProperty("probe.main")).getMethod("main", String[].class).invoke(null, (Object) new String[0]);
    }

    private static void prepare() {
        ProbeAgent.printUtf8();
        MemoryPreferences.use();
        Thread probe = new Thread(new DeckProbe(), "probe");
        probe.setDaemon(true);
        probe.start();
    }

    @Override
    public void run() {
        int exit = 1;
        try {
            look(System.getProperty("probe.with"));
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

    /** Does something whose window may hold up what did it. */
    private static void later(Runnable work) {
        SwingUtilities.invokeLater(work);
    }

    private static <T> T soon(Callable<Optional<T>> look, String what) throws Exception {
        for (int i = 0; i < 450; i++) {
            Optional<T> found = onSwing(look);
            if (found.isPresent()) {
                return found.get();
            }
            Thread.sleep(100);
        }
        throw new AssertionError("There was no " + what + " after 45 seconds. These windows were open: " + onSwing(() -> Arrays.stream(Window.getWindows())
                .filter(Window::isShowing).map(each -> each.getClass().getSimpleName() + " " + each.getAccessibleContext().getAccessibleName()).toList()));
    }

    private static Window showing(Predicate<Window> which, String what) throws Exception {
        return soon(() -> Arrays.stream(Window.getWindows()).filter(Window::isShowing).filter(which).findFirst(), what);
    }

    private static Window dialog(String title) throws Exception {
        return showing(window -> window instanceof JDialog dialog && dialog.getTitle() != null && dialog.getTitle().startsWith(title), title);
    }

    private static void dispose(Window window) throws Exception {
        onSwing(() -> {
            window.dispose();
            return null;
        });
    }

    private static Stream<Component> all(Container container) {
        return Arrays.stream(container.getComponents())
                .flatMap(each -> each instanceof Container inside ? Stream.concat(Stream.of(each), all(inside)) : Stream.of(each));
    }

    private static <T> T named(Container container, Class<T> type, String name) throws Exception {
        return soon(() -> all(container).filter(Component::isShowing).filter(each -> name.equals(each.getName())
                || name.equals(each.getAccessibleContext() == null ? null : each.getAccessibleContext().getAccessibleName()))
                .filter(type::isInstance).map(type::cast).findFirst(), name);
    }

    private static void type(Container container, String name, String text) throws Exception {
        JTextComponent field = named(container, JTextComponent.class, name);
        onSwing(() -> {
            field.setText(text);
            return null;
        });
    }

    private static void press(Container container, String name) throws Exception {
        JButton button = named(container, JButton.class, name);
        later(() -> button.doClick(0));
    }

    private static Stream<JMenuItem> items(MenuElement menu) {
        return Arrays.stream(menu.getSubElements()).flatMap(each -> Stream.concat(
                each instanceof JMenuItem item ? Stream.of(item) : Stream.empty(), items(each)));
    }

    private static void choose(DOutlookBar bar, String text) {
        later(() -> bar.setSelectedItem(bar.getGroups().stream().flatMap(group -> group.getItems().stream())
                .filter(item -> item.getText().equals(text)).findFirst().orElseThrow()));
    }

    private static final String PASSWORD = "correct horse";

    /**
     * Uses the optional login, as probe.login says. "on": turns it on, adds Sam where there can be others, and exports a zip.
     * "off", in a program that was closed since: gets a password wrong, logs in as Sam, who can't turn it off, then as the
     * owner, who does. "still off", closed again: opens with no login, and what was done before is there.
     */
    private static void login(String id, String job) throws Exception {
        String program = OwnPrograms.all().stream().filter(each -> each.id().equals(id)).findFirst().orElseThrow().name();
        boolean others = !id.equals("dscribbler");
        if (job.equals("off")) {
            Window login = login(program);
            helpOpens("login help F1, button", id, login, List.of(() -> key(all(login).filter(JPanel.class::isInstance).findFirst().orElseThrow(), KeyEvent.VK_F1),
                    () -> helpButton(login)));
            type(login, "name", "Dana");
            type(login, "password", "a wrong password");
            press(login, "in");
            says(login, "don't match");
            if (others) {
                type(login, "name", "Sam");
                type(login, "password", PASSWORD);
                press(login, "in");
                JFrame sams = opened(program);
                Window box = loginWindow(sams);
                says(box, "Only the owner can turn it off.");
                if (has(box, "off") || has(box, "add")) {
                    throw new AssertionError("Sam has the owner's buttons");
                }
                press(box, "out");
            } else {
                type(login, "name", "Dana");
                type(login, "password", PASSWORD);
                press(login, "in");
                press(loginWindow(opened(program)), "out");
            }
            Window again = other(program, login);
            type(again, "name", "Dana");
            type(again, "password", PASSWORD);
            press(again, "in");
        }
        JFrame main = opened(program);
        if (id.equals("dscribbler")) {
            soon(() -> all(main).filter(JTextPane.class::isInstance).filter(each -> ((JTextPane) each).getText()
                    .contains("Written in the exported copy")).findFirst(), "what was written before");
        }
        if (!job.equals("still off")) {
            Window box = loginWindow(main);
            if (job.equals("on")) {
                type(box, "name", "Dana");
                type(box, "new", PASSWORD);
                type(box, "again", PASSWORD);
                press(box, "on");
                says(box, "asks for a login from now on");
                if (others) {
                    type(box, "added", "Sam");
                    type(box, "first", PASSWORD);
                    type(box, "firstAgain", PASSWORD);
                    press(box, "add");
                    says(box, "Sam can log in.");
                }
            } else {
                press(box, "off");
                says(box, "opens without a login from now on");
            }
            dispose(box);
        }
        exports(id, main, (DOutlookBar) soon(() -> all(main).filter(DOutlookBar.class::isInstance).findFirst(), "bar"));
        saw("login " + job);
    }

    /** The program's own window, and no login. */
    private static JFrame opened(String program) throws Exception {
        return (JFrame) showing(window -> window instanceof JFrame frame && frame.getTitle().contains(program), program);
    }

    private static Window login(String program) throws Exception {
        return dialog("Log in to " + program);
    }

    /** The login after logging out, which is another window. */
    private static Window other(String program, Window before) throws Exception {
        return showing(window -> window != before && window instanceof JDialog dialog && ("Log in to " + program).equals(dialog.getTitle()),
                "login after logging out");
    }

    private static Window loginWindow(JFrame frame) throws Exception {
        JMenuItem item = items(frame.getJMenuBar()).filter(each -> "Login…".equals(each.getText())).findFirst().orElseThrow();
        later(() -> item.doClick(0));
        dispose(dialog("Login"));
        choose((DOutlookBar) soon(() -> all(frame).filter(DOutlookBar.class::isInstance).findFirst(), "bar"), "Login");
        return dialog("Login");
    }

    private static void says(Window window, String words) throws Exception {
        soon(() -> all(window).filter(JTextComponent.class::isInstance).filter(each -> ((JTextComponent) each).getText().contains(words))
                .findFirst(), words);
    }

    private static boolean has(Window window, String name) throws Exception {
        return onSwing(() -> all(window).anyMatch(each -> name.equals(each.getName())));
    }

    private static void look(String id) throws Exception {
        if (System.getProperty("probe.login") != null) {
            login(id, System.getProperty("probe.login"));
            return;
        }
        if (id.equals("tracker-three")) {
            Window login = dialog("Log in to Tracker Three");
            saw("login, icons " + !login.getIconImages().isEmpty());
            helpOpens("login help F1, button", id, login, List.of(() -> key(all(login).filter(JPanel.class::isInstance).findFirst()
                    .orElseThrow(), KeyEvent.VK_F1), () -> helpButton(login)));
            type(login, "name", "alex");
            press(login, "login");
            soon(() -> all(login).filter(each -> "login".equals(each.getName()) && ((JButton) each).getText().startsWith("Choose password"))
                    .findFirst(), "question for a password");
            type(login, "new", "a new password");
            type(login, "again", "a new password");
            press(login, "login");
        }
        JFrame frame = (JFrame) showing(JFrame.class::isInstance, "window");
        saw("window " + frame.getTitle());
        saw("icons " + !frame.getIconImages().isEmpty());
        DOutlookBar bar = (DOutlookBar) soon(() -> all(frame).filter(DOutlookBar.class::isInstance).findFirst(), "bar");
        saw("bar " + bar.getGroups().stream().map(DOutlookBar.Group::getTitle).collect(Collectors.joining(", ")));
        saw("menus " + Arrays.stream(frame.getJMenuBar().getSubElements()).map(menu -> ((AbstractButton) menu).getText())
                .collect(Collectors.joining(", ")));
        switch (id) {
            case "tracker-three" -> logACall(frame, bar);
            case "dscribbler" -> write(frame);
            case "dvisualiser" -> draw(frame);
            case "dpaint" -> paint(frame);
            case "office" -> writeAndSave(frame);
            default -> saw("no job is known for " + id);
        }
        JMenuItem help = items(frame.getJMenuBar()).filter(item -> item.getText() != null && item.getText().endsWith(" Help"))
                .findFirst().orElseThrow();
        helpOpens("help F1, button, menu, bar", id, frame, List.of(() -> key(all(frame.getContentPane()).filter(JPanel.class::isInstance)
                .findFirst().orElseThrow(), KeyEvent.VK_F1), () -> helpButton(frame), () -> help.doClick(0),
                () -> bar.setSelectedItem(bar.getGroups().stream().flatMap(group -> group.getItems().stream())
                        .filter(item -> item.getText().equals(help.getText())).findFirst().orElseThrow())));
        exports(id, frame, bar);
        JMenuItem about = items(frame.getJMenuBar()).filter(item -> item.getText() != null && item.getText().startsWith("About "))
                .findFirst().orElseThrow();
        later(() -> about.doClick(0));
        Window box = dialog("About ");
        saw("about " + all(box).filter(JTextComponent.class::isInstance).map(text -> ((JTextComponent) text).getText())
                .filter(text -> text.contains("Built by")).findFirst().orElse("").replace('\n', ' '));
        dispose(box);
    }

    /** Presses a key, whichever window has the keyboard. */
    private static void key(Component in, int code) {
        SwingUtilities.processKeyBindings(new KeyEvent(in, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED));
    }

    /** The screen's own Help button, not the heading of a group called Help on the bar. */
    private static void helpButton(Container container) {
        all(container).filter(Component::isShowing).filter(each -> SwingUtilities.getAncestorOfClass(DOutlookBar.class, each) == null).filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(button -> "Help".equals(button.getText())).findFirst().orElseThrow().doClick(0);
    }

    /** Opens the help each way, and closes it with Esc. The window it's for stays. */
    private static void helpOpens(String done, String id, Window owner, List<Runnable> ways) throws Exception {
        String title = OwnPrograms.all().stream().filter(program -> program.id().equals(id)).findFirst().orElseThrow().name() + " Help";
        for (Runnable way : ways) {
            later(way);
            Window help = showing(window -> window instanceof JDialog dialog && title.equals(dialog.getTitle()), title);
            String words = onSwing(() -> all(help).filter(JTextComponent.class::isInstance).map(text -> ((JTextComponent) text).getText())
                    .collect(Collectors.joining()));
            if (!words.contains("User Guide") || !onSwing(owner::isShowing)) {
                throw new AssertionError("The help has nothing in it, or closed the window it's for");
            }
            onSwing(() -> {
                key(all(help).filter(JPanel.class::isInstance).findFirst().orElseThrow(), KeyEvent.VK_ESCAPE);
                return null;
            });
            if (onSwing(help::isShowing)) {
                throw new AssertionError("Esc doesn't close the help");
            }
        }
        saw(done);
    }

    /** Opens the export's window from the File menu and the Admin group. If it's asked to, makes a desktop zip there. */
    private static void exports(String id, JFrame frame, DOutlookBar bar) throws Exception {
        String title = "Export " + OwnPrograms.all().stream().filter(program -> program.id().equals(id)).findFirst().orElseThrow().name();
        JMenuItem item = items(frame.getJMenuBar()).filter(each -> (title + "…").equals(each.getText())).findFirst().orElseThrow();
        later(() -> item.doClick(0));
        dispose(dialog(title));
        later(() -> bar.setSelectedItem(bar.getGroups().stream().filter(group -> group.getTitle().equals("Admin"))
                .flatMap(group -> group.getItems().stream()).filter(each -> each.getText().equals(title)).findFirst().orElseThrow()));
        Window window = dialog(title);
        String zip = System.getProperty("probe.export");
        if (zip != null) {
            JRadioButton kind = named(window, JRadioButton.class, ExportKind.DESKTOP.label());
            onSwing(() -> {
                kind.doClick(0);
                return null;
            });
            type(window, ExportText.WHERE, zip);
            press(window, ExportText.START);
            soon(() -> all(window).filter(JButton.class::isInstance).filter(each -> ExportText.OPEN_FOLDER.equals(((JButton) each).getText()))
                    .filter(Component::isEnabled).findFirst(), "finished export");
        }
        dispose(window);
        saw("export window from the menu and the Admin group");
    }

    private static void logACall(JFrame frame, DOutlookBar bar) throws Exception {
        choose(bar, "Log Call");
        for (String list : new String[] {"customer", "category", "priority"}) {
            JComboBox<?> box = named(frame, JComboBox.class, list);
            onSwing(() -> {
                box.setSelectedIndex(1);
                return null;
            });
        }
        type(frame, "description", "The exported copy rang.");
        press(frame, "log");
        saw("did " + soon(() -> all(frame).filter(each -> "message".equals(each.getName())).map(each -> each instanceof JLabel label
                ? label.getText() : ((JTextComponent) each).getText()).filter(text -> text != null && text.contains("Logged call"))
                .findFirst(), "word that it was logged").replaceAll("<[^>]*>", ""));
        choose(bar, "Customers");
        press(frame, "show");
        Window report = showing(window -> "report".equals(window.getName()), "report");
        saw("report " + ((JDialog) report).getTitle());
        dispose(report);
    }

    private static void write(JFrame frame) throws Exception {
        JTextPane page = (JTextPane) soon(() -> all(frame).filter(JTextPane.class::isInstance).findFirst(), "page");
        onSwing(() -> {
            page.getDocument().insertString(0, "Written in the exported copy", null);
            return null;
        });
        Thread.sleep(3000);   // it saves by itself, soon after the typing stops
        saw("did write");
    }

    private static int[] picture(Component component) throws Exception {
        return onSwing(() -> {
            BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
            component.paint(image.getGraphics());
            return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        });
    }

    private static void draw(JFrame frame) throws Exception {
        Component graph = named(frame, Component.class, "Graph");
        int[] before = picture(graph);
        JTextField equation = named(frame, JTextField.class, "Equation");
        onSwing(() -> {
            equation.setText("y = 3*x + 1");
            return null;
        });
        Thread.sleep(1000);
        saw("did draw " + !Arrays.equals(before, picture(graph)));
        asksBeforeClosing(frame);
    }

    private static void paint(JFrame frame) throws Exception {
        Component canvas = named(frame, Component.class, "Picture");
        int[] before = picture(canvas);
        onSwing(() -> {
            for (int[] at : new int[][] {{MouseEvent.MOUSE_PRESSED, 20}, {MouseEvent.MOUSE_DRAGGED, 90}, {MouseEvent.MOUSE_RELEASED, 90}}) {
                canvas.dispatchEvent(new MouseEvent(canvas, at[0], System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, at[1], at[1],
                        1, false, MouseEvent.BUTTON1));
            }
            return null;
        });
        saw("did draw " + !Arrays.equals(before, picture(canvas)));
        asksBeforeClosing(frame);
    }

    /** Opens the letter that's on the list of recent documents, writes in it, and saves it. */
    private static void writeAndSave(JFrame frame) throws Exception {
        JMenu recent = (JMenu) items(frame.getJMenuBar()).filter(each -> "Open Recent".equals(each.getText())).findFirst().orElseThrow();
        onSwing(() -> {
            recent.setSelected(true);   // which fills it
            items(recent).filter(each -> each.getText().startsWith("letter.rtf")).findFirst().orElseThrow().doClick(0);
            recent.setSelected(false);
            return null;
        });
        soon(() -> Optional.of(frame.getTitle() + all(frame).filter(JTabbedPane.class::isInstance).map(tabs -> ((JTabbedPane) tabs).getTitleAt(0))
                .findFirst().orElse("")).filter(title -> title.contains("letter.rtf")), "letter");
        typeOnThePage(frame, "Written in the exported copy. ");
        JMenuItem save = items(frame.getJMenuBar()).filter(each -> "Save".equals(each.getText())).findFirst().orElseThrow();
        onSwing(() -> {
            save.doClick(0);
            return null;
        });
        saw("did save");
        typeOnThePage(frame, "Not saved. ");
        asksBeforeClosing(frame);
    }

    private static void typeOnThePage(JFrame frame, String text) throws Exception {
        Component page = named(frame, Component.class, "Document");
        onSwing(() -> {
            for (char each : text.toCharArray()) {
                KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(page, new KeyEvent(page, KeyEvent.KEY_TYPED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, each));
            }
            return null;
        });
    }

    private static void asksBeforeClosing(JFrame frame) throws Exception {
        later(() -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        Window asked = showing(JDialog.class::isInstance, "question before closing");
        saw("asked " + ((JDialog) asked).getTitle());
        dispose(asked);
        saw("still open " + frame.isShowing());
    }
}

package com.dframework.fxdemo;

import com.dframework.core.export.ExportKind;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.OwnPrograms;
import javafx.scene.control.RadioButton;
import com.dframework.dpaint.exported.MemoryPreferences;
import com.dframework.dpaint.exported.ProbeAgent;
import com.dframework.fx.nav.DOutlookBar;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;

/** Uses a JavaFX App Deck that Master Studio exported, as the Swing demo's {@code DeckProbe} uses a Swing one. */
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

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get();
    }

    private static <T> T soon(Callable<Optional<T>> look, String what) throws Exception {
        for (int i = 0; i < 450; i++) {
            try {
                Optional<T> found = onFx(look);
                if (found.isPresent()) {
                    return found.get();
                }
            } catch (IllegalStateException notStarted) {
                // JavaFX is still starting.
            }
            Thread.sleep(100);
        }
        String open;
        try {
            open = onFx(() -> Window.getWindows().stream().filter(Window::isShowing)
                    .map(each -> each instanceof Stage stage ? stage.getTitle() : each.getClass().getSimpleName()).toList()).toString();
        } catch (IllegalStateException notStarted) {
            open = "none, as JavaFX hadn't started";
        }
        throw new AssertionError("There was no " + what + " after 45 seconds. These windows were open: " + open);
    }

    private static Stage showing(String title) throws Exception {
        return soon(() -> Window.getWindows().stream().filter(Window::isShowing).filter(Stage.class::isInstance).map(Stage.class::cast)
                .filter(stage -> stage.getTitle() != null && stage.getTitle().startsWith(title)).findFirst(), title);
    }

    private static Stream<Node> all(Parent parent) {
        return parent.getChildrenUnmodifiable().stream()
                .flatMap(each -> each instanceof Parent inside ? Stream.concat(Stream.of(each), all(inside)) : Stream.of(each));
    }

    private static <T> T part(Stage stage, Class<T> type) throws Exception {
        return soon(() -> all(stage.getScene().getRoot()).filter(type::isInstance).map(type::cast).findFirst(), type.getSimpleName());
    }

    private static boolean seen(Node node) {
        return node == null || node.isVisible() && seen(node.getParent());
    }

    private static <T> T named(Stage stage, Class<T> type, String name) throws Exception {
        return soon(() -> all(stage.getScene().getRoot()).filter(DeckProbe::seen)
                .filter(each -> name.equals(each.getId()) || name.equals(each.getAccessibleText()))
                .filter(type::isInstance).map(type::cast).findFirst(), name);
    }

    private static void type(Stage stage, String name, String text) throws Exception {
        TextInputControl field = named(stage, TextInputControl.class, name);
        onFx(() -> {
            field.setText(text);
            return null;
        });
    }

    private static void press(Stage stage, String name) throws Exception {
        Button button = named(stage, Button.class, name);
        Platform.runLater(button::fire);
    }

    private static void choose(DOutlookBar bar, String text) {
        Platform.runLater(() -> bar.setSelectedItem(bar.getGroups().stream().flatMap(group -> group.getItems().stream())
                .filter(item -> item.getText().equals(text)).findFirst().orElseThrow()));
    }

    private static void close(Stage stage) throws Exception {
        onFx(() -> {
            stage.close();
            return null;
        });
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
            Stage login = login(program);
            helpOpens("login help F1, button", id, login, List.of(() -> key(login, KeyCode.F1), () -> helpButton(login)));
            type(login, "name", "Dana");
            type(login, "password", "a wrong password");
            press(login, "in");
            says(login, "don't match");
            if (others) {
                type(login, "name", "Sam");
                type(login, "password", PASSWORD);
                press(login, "in");
                Stage sams = opened(program);
                Stage box = loginWindow(sams);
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
            Stage again = other(program, login);
            type(again, "name", "Dana");
            type(again, "password", PASSWORD);
            press(again, "in");
        }
        Stage main = opened(program);
        if (id.equals("dscribbler")) {
            soon(() -> all(main.getScene().getRoot()).filter(each -> each.getClass().getSimpleName().equals("PageArea"))
                    .filter(each -> text(each).contains("Written in the exported copy")).findFirst(), "what was written before");
        }
        if (!job.equals("still off")) {
            Stage box = loginWindow(main);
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
            close(box);
        }
        exports(id, part(main, MenuBar.class), part(main, DOutlookBar.class));
        saw("login " + job);
    }

    /** The program's own window, and no login. */
    private static Stage opened(String program) throws Exception {
        return soon(() -> stages().filter(stage -> stage.getTitle().contains(program) && !stage.getTitle().startsWith("Log in"))
                .filter(stage -> all(stage.getScene().getRoot()).anyMatch(DOutlookBar.class::isInstance)).findFirst(), program);
    }

    private static Stream<Stage> stages() {
        return Window.getWindows().stream().filter(Window::isShowing).filter(Stage.class::isInstance).map(Stage.class::cast)
                .filter(stage -> stage.getTitle() != null);
    }

    private static String text(Node page) {
        try {
            return (String) page.getClass().getMethod("getText").invoke(page);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Stage login(String program) throws Exception {
        return showing("Log in to " + program);
    }

    /** The login after logging out, which is another window. */
    private static Stage other(String program, Stage before) throws Exception {
        return soon(() -> stages().filter(stage -> stage != before && stage.getTitle().equals("Log in to " + program)).findFirst(),
                "login after logging out");
    }

    private static Stage loginWindow(Stage stage) throws Exception {
        MenuItem item = part(stage, MenuBar.class).getMenus().stream().flatMap(menu -> menu.getItems().stream())
                .filter(each -> "Login…".equals(each.getText())).findFirst().orElseThrow();
        Platform.runLater(item::fire);
        close(showing("Login"));
        choose(part(stage, DOutlookBar.class), "Login");
        return showing("Login");
    }

    private static void says(Stage stage, String words) throws Exception {
        soon(() -> all(stage.getScene().getRoot()).filter(Label.class::isInstance).filter(each -> ((Label) each).getText().contains(words))
                .findFirst(), words);
    }

    private static boolean has(Stage stage, String id) throws Exception {
        return onFx(() -> all(stage.getScene().getRoot()).anyMatch(each -> id.equals(each.getId())));
    }

    private static void look(String id) throws Exception {
        if (System.getProperty("probe.login") != null) {
            login(id, System.getProperty("probe.login"));
            return;
        }
        if (id.equals("tracker-three")) {
            Stage login = showing("Log in to Tracker Three");
            saw("login, icons " + !login.getIcons().isEmpty());
            helpOpens("login help F1, button", id, login, List.of(() -> key(login, KeyCode.F1), () -> helpButton(login)));
            type(login, "name", "alex");
            press(login, "login");
            soon(() -> Optional.ofNullable((Button) login.getScene().lookup("#login"))
                    .filter(button -> button.getText().startsWith("Choose password")), "question for a password");
            type(login, "new", "a new password");
            type(login, "again", "a new password");
            press(login, "login");
        }
        // DPaint and DVisualiser may start their titles with what's open.
        Stage stage = showing(id.equals("tracker-three") ? "Tracker Three" : "");
        DOutlookBar bar = part(stage, DOutlookBar.class);
        saw("window " + stage.getTitle());
        saw("icons " + !stage.getIcons().isEmpty());
        saw("bar " + bar.getGroups().stream().map(DOutlookBar.Group::getTitle).collect(Collectors.joining(", ")));
        MenuBar menus = part(stage, MenuBar.class);
        saw("menus " + menus.getMenus().stream().map(Menu::getText).collect(Collectors.joining(", ")));
        switch (id) {
            case "tracker-three" -> logACall(stage, bar);
            case "dscribbler" -> write(stage);
            case "dvisualiser" -> draw(stage);
            case "dpaint" -> paint(stage);
            case "office" -> writeAndSave(stage);
            default -> saw("no job is known for " + id);
        }
        MenuItem help = menus.getMenus().stream().flatMap(menu -> menu.getItems().stream())
                .filter(item -> item.getText() != null && item.getText().endsWith(" Help")).findFirst().orElseThrow();
        helpOpens("help F1, button, menu, bar", id, stage, List.of(() -> key(stage, KeyCode.F1), () -> helpButton(stage), help::fire,
                () -> bar.setSelectedItem(bar.getGroups().stream().flatMap(group -> group.getItems().stream())
                        .filter(item -> item.getText().equals(help.getText())).findFirst().orElseThrow())));
        exports(id, menus, bar);
        MenuItem about = menus.getMenus().stream().flatMap(menu -> menu.getItems().stream())
                .filter(item -> item.getText() != null && item.getText().startsWith("About ")).findFirst().orElseThrow();
        Platform.runLater(about::fire);
        Stage box = showing("About ");
        saw("about " + onFx(() -> all(box.getScene().getRoot()).filter(Label.class::isInstance).map(label -> ((Label) label).getText())
                .filter(text -> text != null && text.contains("Built by")).findFirst().orElse("").replace('\n', ' ')));
        close(box);
    }

    private static void key(Stage stage, KeyCode code) {
        Event.fireEvent(stage.getScene().getRoot(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void helpButton(Stage stage) {
        all(stage.getScene().getRoot()).filter(DeckProbe::seen).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> "Help".equals(button.getText())).findFirst().orElseThrow().fire();
    }

    /** Opens the help each way, and closes it with Esc. The window it's for stays. */
    private static void helpOpens(String done, String id, Stage owner, List<Runnable> ways) throws Exception {
        String title = OwnPrograms.all().stream().filter(program -> program.id().equals(id)).findFirst().orElseThrow().name() + " Help";
        for (Runnable way : ways) {
            Platform.runLater(way);
            Stage help = showing(title);
            boolean words = onFx(() -> all(help.getScene().getRoot()).filter(Text.class::isInstance)
                    .anyMatch(text -> ((Text) text).getText().contains("User Guide")));
            if (!words || !owner.isShowing()) {
                throw new AssertionError("The help has nothing in it, or closed the window it's for");
            }
            onFx(() -> {
                key(help, KeyCode.ESCAPE);
                return null;
            });
            if (help.isShowing()) {
                throw new AssertionError("Esc doesn't close the help");
            }
        }
        saw(done);
    }

    /** Opens the export's window from the File menu and the Admin group. If it's asked to, makes a desktop zip there. */
    private static void exports(String id, MenuBar menus, DOutlookBar bar) throws Exception {
        String title = "Export " + OwnPrograms.all().stream().filter(program -> program.id().equals(id)).findFirst().orElseThrow().name();
        MenuItem item = menus.getMenus().stream().flatMap(menu -> menu.getItems().stream())
                .filter(each -> (title + "…").equals(each.getText())).findFirst().orElseThrow();
        Platform.runLater(item::fire);
        close(showing(title));
        Platform.runLater(() -> bar.setSelectedItem(bar.getGroups().stream().filter(group -> group.getTitle().equals("Admin"))
                .flatMap(group -> group.getItems().stream()).filter(each -> each.getText().equals(title)).findFirst().orElseThrow()));
        Stage window = showing(title);
        String zip = System.getProperty("probe.export");
        if (zip != null) {
            RadioButton kind = soon(() -> all(window.getScene().getRoot()).filter(RadioButton.class::isInstance).map(RadioButton.class::cast)
                    .filter(each -> ExportKind.DESKTOP.label().equals(each.getText())).findFirst(), "desktop kind");
            onFx(() -> {
                kind.fire();
                return null;
            });
            type(window, ExportText.WHERE, zip);
            Platform.runLater(() -> button(window, ExportText.START).orElseThrow().fire());
            soon(() -> button(window, ExportText.OPEN_FOLDER).filter(each -> !each.isDisabled()), "finished export");
        }
        close(window);
        saw("export window from the menu and the Admin group");
    }

    private static Optional<Button> button(Stage stage, String text) {
        return all(stage.getScene().getRoot()).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(each -> text.equals(each.getText())).findFirst();
    }

    private static void logACall(Stage stage, DOutlookBar bar) throws Exception {
        choose(bar, "Log Call");
        for (String list : new String[] {"customer", "category", "priority"}) {
            ComboBox<?> box = named(stage, ComboBox.class, list);
            onFx(() -> {
                box.getSelectionModel().select(1);
                return null;
            });
        }
        type(stage, "description", "The exported copy rang.");
        press(stage, "log");
        saw("did " + soon(() -> all(stage.getScene().getRoot()).filter(each -> "message".equals(each.getId()))
                .map(each -> ((Labeled) each).getText()).filter(text -> text != null && text.contains("Logged call")).findFirst(),
                "word that it was logged"));
        choose(bar, "Customers");
        press(stage, "show");
        Stage report = soon(() -> Window.getWindows().stream().filter(Stage.class::isInstance).map(Stage.class::cast)
                .filter(each -> each != stage && each.getTitle() != null && each.getTitle().endsWith(" - Tracker Three")).findFirst(), "report");
        saw("report " + report.getTitle());
        close(report);
    }

    /** The page is no text control, but takes text as one does. */
    private static void write(Stage stage) throws Exception {
        Node page = soon(() -> all(stage.getScene().getRoot()).filter(each -> each.getClass().getSimpleName().equals("PageArea"))
                .findFirst(), "page");
        onFx(() -> {
            page.getClass().getMethod("replaceText", int.class, int.class, String.class).invoke(page, 0, 0, "Written in the exported copy");
            return null;
        });
        Thread.sleep(3000);   // it saves by itself, soon after the writing stops
        saw("did write");
    }

    private static int[] picture(Node node) throws Exception {
        return onFx(() -> {
            WritableImage image = node.snapshot(null, null);
            int[] pixels = new int[(int) image.getWidth() * (int) image.getHeight()];
            image.getPixelReader().getPixels(0, 0, (int) image.getWidth(), (int) image.getHeight(),
                    javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, (int) image.getWidth());
            return pixels;
        });
    }

    private static void draw(Stage stage) throws Exception {
        Node graph = named(stage, Node.class, "Graph");
        int[] before = picture(graph);
        type(stage, "Equation", "y = 3*x + 1");
        Thread.sleep(1000);
        saw("did draw " + !java.util.Arrays.equals(before, picture(graph)));
        asksBeforeClosing(stage);
    }

    private static void paint(Stage stage) throws Exception {
        Node canvas = named(stage, Node.class, "Picture");
        int[] before = picture(canvas);
        onFx(() -> {
            Event.fireEvent(canvas, mouse(canvas, MouseEvent.MOUSE_PRESSED, 20));
            Event.fireEvent(canvas, mouse(canvas, MouseEvent.MOUSE_DRAGGED, 90));
            Event.fireEvent(canvas, mouse(canvas, MouseEvent.MOUSE_RELEASED, 90));
            return null;
        });
        saw("did draw " + !java.util.Arrays.equals(before, picture(canvas)));
        asksBeforeClosing(stage);
    }

    private static MouseEvent mouse(Node on, javafx.event.EventType<MouseEvent> type, double at) {
        Point2D place = on.localToScene(at, at);
        return new MouseEvent(type, place.getX(), place.getY(), place.getX(), place.getY(), MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, false, false,
                true, null);
    }

    /** Opens the letter that's on the list of recent documents, writes in it, and saves it. */
    private static void writeAndSave(Stage stage) throws Exception {
        MenuBar menus = part(stage, MenuBar.class);
        Menu file = menus.getMenus().getFirst();
        Menu recent = (Menu) file.getItems().stream().filter(each -> "Open Recent".equals(each.getText())).findFirst().orElseThrow();
        onFx(() -> {
            Event.fireEvent(file, new Event(Menu.ON_SHOWING));   // which fills it
            Event.fireEvent(recent, new Event(Menu.ON_SHOWING));
            recent.getItems().stream().filter(each -> each.getText() != null && each.getText().startsWith("letter.rtf")).findFirst().orElseThrow().fire();
            return null;
        });
        soon(() -> all(stage.getScene().getRoot()).filter(TabPane.class::isInstance).map(TabPane.class::cast)
                .filter(tabs -> tabs.getTabs().toString().contains("letter.rtf") || tabs.getTabs().stream().anyMatch(tab -> String.valueOf(tab.getText()).contains("letter.rtf")
                        || tab.getGraphic() instanceof Labeled label && label.getText().contains("letter.rtf"))).findFirst(), "letter");
        typeOnThePage(stage, "Written in the exported copy. ");
        onFx(() -> {
            file.getItems().stream().filter(each -> "Save".equals(each.getText())).findFirst().orElseThrow().fire();
            return null;
        });
        saw("did save");
        typeOnThePage(stage, "Not saved. ");
        asksBeforeClosing(stage);
    }

    private static void typeOnThePage(Stage stage, String text) throws Exception {
        Node page = named(stage, Node.class, "Document");
        onFx(() -> {
            for (char each : text.toCharArray()) {
                Event.fireEvent(page, new KeyEvent(KeyEvent.KEY_TYPED, String.valueOf(each), "", KeyCode.UNDEFINED, false, false, false, false));
            }
            return null;
        });
    }

    private static void asksBeforeClosing(Stage stage) throws Exception {
        Platform.runLater(() -> stage.fireEvent(new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST)));
        Stage asked = soon(() -> Window.getWindows().stream().filter(each -> each != stage && each.isShowing())
                .filter(Stage.class::isInstance).map(Stage.class::cast).findFirst(), "question before closing");
        saw("asked " + asked.getTitle());
        close(asked);
        saw("still open " + onFx(stage::isShowing));
    }
}

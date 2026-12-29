package com.dframework.dpaint.fx;

import com.dframework.dpaint.exported.MemoryPreferences;
import com.dframework.dpaint.exported.ProbeAgent;
import com.dframework.fx.nav.DOutlookBar;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;

/**
 * Uses an exported DPaint as someone would, from inside it, and prints what it saw, as SwingProbe does for Swing. It draws
 * nothing itself: turning the picture is the change it makes.
 */
final class FxProbe implements Runnable {

    private FxProbe() {
    }

    public static void main(String[] args) {
        prepare();
        DPaintFx.main(new String[0]);
    }

    private static void prepare() {
        ProbeAgent.printUtf8();
        MemoryPreferences.use();
        Thread probe = new Thread(new FxProbe(), "probe");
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

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get();
    }

    /** Waits for JavaFX to start, and for a window whose title starts so. */
    private static Stage showing(String title) throws Exception {
        for (int i = 0; i < 600; i++) {
            try {
                Optional<Stage> found = onFx(() -> Window.getWindows().stream().filter(Window::isShowing).filter(Stage.class::isInstance)
                        .map(Stage.class::cast).filter(stage -> stage.getTitle() != null && stage.getTitle().startsWith(title)).findFirst());
                if (found.isPresent()) {
                    return found.get();
                }
            } catch (IllegalStateException notStarted) {
                // JavaFX is still starting.
            }
            Thread.sleep(100);
        }
        throw new AssertionError(title + " didn't open");
    }

    private static Stream<Node> all(Parent parent) {
        return parent.getChildrenUnmodifiable().stream()
                .flatMap(each -> each instanceof Parent inside ? Stream.concat(Stream.of(each), all(inside)) : Stream.of(each));
    }

    private static <T> T part(Stage stage, Class<T> type) {
        return all(stage.getScene().getRoot()).filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    /** Presses a menu's item, whose window may hold up what pressed it. */
    private static void press(Stage stage, String text) {
        Platform.runLater(() -> part(stage, MenuBar.class).getMenus().stream().flatMap(menu -> menu.getItems().stream())
                .filter(item -> text.equals(item.getText())).findFirst().orElseThrow().fire());
    }

    private static void turn(Stage stage) throws Exception {
        onFx(() -> {
            FxPaintView view = part(stage, FxPaintView.class);
            view.turn(com.dframework.dpaint.Turn.RIGHT, com.dframework.dpaint.Turn.What.PICTURE);
            return null;
        });
    }

    private static void close(Stage stage) throws Exception {
        onFx(() -> {
            stage.close();
            return null;
        });
    }

    private static void look() throws Exception {
        Stage stage = showing("DPaint");
        saw("window " + stage.getTitle() + ", icons " + !stage.getIcons().isEmpty());
        saw("File " + onFx(() -> part(stage, MenuBar.class).getMenus().get(0).getItems().stream().map(MenuItem::getText)
                .collect(Collectors.joining(", "))));
        saw("Admin " + onFx(() -> part(stage, DOutlookBar.class).getGroups().get(1).getItems().stream()
                .map(DOutlookBar.Item::getText).collect(Collectors.joining(", "))));
        FxPaintView view = onFx(() -> part(stage, FxPaintView.class));
        onFx(() -> {
            view.open(Path.of(System.getProperty("probe.picture")));
            return null;
        });
        saw("opened " + onFx(() -> view.about.getText()));
        turn(stage);
        press(stage, "Save");
        saw("saved " + onFx(() -> view.about.getText()));

        turn(stage);
        Platform.runLater(() -> stage.fireEvent(new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST)));
        close(showing("Not Saved"));
        saw("asked about the changes");
        saw("still open " + onFx(stage::isShowing));

        press(stage, "DPaint Help");
        showing("DPaint Help");
        saw("DPaint Help");
        press(stage, "About DPaint");
        Stage about = showing("About DPaint");
        saw("about " + onFx(() -> ((Label) about.getScene().getRoot().lookup("#about")).getText().lines().findFirst().orElse("")));
        close(about);
        press(stage, "Export DPaint…");
        Stage export = showing("Export DPaint");
        saw("export " + onFx(() -> all(export.getScene().getRoot()).filter(Label.class::isInstance).map(label -> ((Label) label).getText())
                .filter(text -> text.contains("Not here")).map(text -> text.replace('\n', ' ')).collect(Collectors.joining(" | "))));
        onFx(() -> {
            export.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false));
            return null;
        });
    }
}

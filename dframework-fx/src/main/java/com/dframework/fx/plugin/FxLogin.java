package com.dframework.fx.plugin;

import com.dframework.core.export.OwnProgram;
import com.dframework.core.login.LoginDesk;
import com.dframework.core.login.LoginDesk.Field;
import com.dframework.core.login.LoginDesk.Kind;
import com.dframework.core.login.LoginDesk.Option;
import com.dframework.core.login.LoginDesk.Said;
import com.dframework.core.login.LoginDesk.Screen;
import com.dframework.core.login.LoginDesk.Section;
import com.dframework.core.login.LoginDesk.What;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.LoginNow;
import com.dframework.core.login.Logins;
import com.dframework.core.login.Who;
import com.dframework.fx.applet.FxApplet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import javafx.util.StringConverter;

/**
 * An App Deck's optional login, in JavaFX: the login before its window opens, and the Login window from the File menu and the
 * Outlook bar. What's in them, and every rule, is {@link LoginDesk}'s.
 *
 * <p>Every few seconds it looks whether the person may still be here, as the setting can be changed from another version of the
 * App Deck, and the owner can turn someone off. If not, it asks for a login over the window, which stays as it is behind it.
 */
public final class FxLogin {

    /** How long the login is kept in front of every other window as it opens. */
    private static final Duration FRONT = Duration.seconds(1);
    private static final Duration LOOK = Duration.seconds(5);

    private final LoginDesk desk;
    private final String program;
    private final List<Image> icons;
    private final Function<Scene, Button> help;
    /** The window that's open now, if one is. */
    private Box box;

    /** @param help has F1 open the help in a window, and gives back its Help button */
    public FxLogin(Logins logins, List<Image> icons, Function<Scene, Button> help) {
        this.desk = new LoginDesk(logins, true, "here", Optional.empty());
        this.program = logins.program();
        this.icons = List.copyOf(icons);
        this.help = help;
    }

    /** The login for the person using this computer. */
    public static FxLogin of(OwnProgram program, List<Image> icons, Function<Scene, Button> help) {
        return new FxLogin(Logins.of(program), icons, help);
    }

    /** Whether they may go on. If they have to log in, it asks, and waits. */
    public boolean enter() {
        if (!in()) {
            open(null, () -> true);
        }
        boolean in = in();
        LoginNow.set(in ? desk.who().orElse(null) : null);
        return in;
    }

    private boolean in() {
        try {
            return desk.in();
        } catch (LoginException e) {
            return false;   // the login's window says why
        }
    }

    /**
     * Puts the Login window on the File menu and in a group of the Outlook bar, and looks out for a login that's ended.
     *
     * @param mayLeave whether what's open can go. It asks about anything that isn't saved
     * @param again    starts the App Deck again, for whoever logs in next
     */
    public void addTo(FxApplet applet, String group, BooleanSupplier mayLeave, Runnable again) {
        Stage stage = applet.stage();
        Timeline look = new Timeline();
        Runnable reopen = () -> {
            look.stop();
            stage.setOnHidden(null);   // closing it doesn't end the program this time
            applet.dispose();
            stage.close();
            again.run();
        };
        Runnable show = () -> {
            open(stage, mayLeave);
            if (desk.who().isEmpty() && !in()) {   // logged out
                reopen.run();
            }
        };
        applet.addFileCommand(LoginDesk.TITLE + "…", null, show);
        applet.addBarCommand(group, LoginDesk.TITLE, LoginDesk.ICON, show);
        look.getKeyFrames().add(new KeyFrame(LOOK, e -> {
            if (stage.isShowing() && box == null && !in()) {
                look.pause();
                // Not from inside an animation, where no window may be waited for.
                Platform.runLater(() -> {
                    look.play();
                    askAgain(mayLeave, reopen);
                });
            }
        }));
        look.setCycleCount(Animation.INDEFINITE);
        look.play();
    }

    /** Their login has ended while the window is open. */
    private void askAgain(BooleanSupplier mayLeave, Runnable reopen) {
        String place = LoginNow.who().map(Who::place).orElse("");
        while (true) {
            boolean in = enter();
            if (in && LoginNow.who().map(Who::place).orElse("").equals(place)) {
                return;   // the same person, who goes on where they were
            }
            if (mayLeave.getAsBoolean()) {
                if (in) {
                    reopen.run();
                } else {
                    Platform.exit();
                }
                return;
            }
        }
    }

    private void open(Window owner, BooleanSupplier mayLeave) {
        box = new Box(owner, mayLeave);
        try {
            box.stage.showAndWait();
        } finally {
            box = null;
        }
    }

    /** The login, which only closes when they're in or have given up, or the Login window. */
    private final class Box {

        private final Stage stage = new Stage();
        private final BooleanSupplier mayLeave;
        private final Map<String, Control> fields = new LinkedHashMap<>();
        private final VBox sections = new VBox(14);
        private final Label message = text("");
        private boolean asking;

        private Box(Window owner, BooleanSupplier mayLeave) {
            this.mayLeave = mayLeave;
            sections.setPadding(new Insets(12));
            message.setId("message");
            message.setPadding(new Insets(8, 12, 12, 12));
            ScrollPane scroller = new ScrollPane(sections);
            scroller.setFitToWidth(true);
            BorderPane root = new BorderPane(scroller);
            root.setId("login");
            stage.setScene(new Scene(root, 480, 460));
            stage.getIcons().setAll(icons);
            if (owner != null) {
                stage.initOwner(owner);
            }
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, e -> {
                if (e.getCode() == KeyCode.ESCAPE) {
                    stage.close();
                    e.consume();
                }
            });
            HBox foot = new HBox(message, help.apply(stage.getScene()));
            foot.setPadding(new Insets(0, 12, 8, 0));
            message.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(message, Priority.ALWAYS);
            root.setBottom(foot);
            if (owner == null) {   // Windows can open a program started from another one behind it
                stage.setAlwaysOnTop(true);
                stage.setOnShown(e -> {
                    stage.toFront();
                    new Timeline(new KeyFrame(FRONT, done -> stage.setAlwaysOnTop(false))).play();
                });
            }
            show("");
            stage.setHeight(asking ? 320 : 520);
        }

        private void say(String words, boolean bad) {
            message.setText(words);
            message.setStyle("-fx-font-weight: bold;" + (bad ? " -fx-text-fill: -color-danger-fg;" : ""));
        }

        private void show(String said) {
            sections.getChildren().clear();
            fields.clear();
            say(said, false);
            try {
                Screen screen = desk.screen();
                asking = !screen.in();
                stage.setTitle(screen.title());
                screen.sections().forEach(this::add);
            } catch (LoginException e) {
                asking = true;
                stage.setTitle("Log in to " + program);
                say(e.getMessage(), true);
            }
            Platform.runLater(() -> fields.values().stream().findFirst().ifPresent(Control::requestFocus));
        }

        private void add(Section section) {
            VBox panel = new VBox(6);
            if (!section.heading().isEmpty()) {
                Label heading = new Label(section.heading());
                heading.setStyle("-fx-font-weight: bold;");
                panel.getChildren().add(heading);
            }
            if (!section.text().isEmpty()) {
                panel.getChildren().add(text(section.text()));
            }
            GridPane grid = new GridPane(8, 6);
            for (Field field : section.fields()) {
                Control typed = control(field);
                typed.setId(field.key());
                typed.setAccessibleText(field.label());
                typed.setMaxWidth(Double.MAX_VALUE);
                GridPane.setHgrow(typed, Priority.ALWAYS);
                Label label = new Label(field.label() + ":");
                label.setLabelFor(typed);
                label.setMinWidth(Region.USE_PREF_SIZE);
                fields.put(field.key(), typed);
                grid.addRow(grid.getRowCount(), label, typed);
            }
            HBox buttons = new HBox(6);
            for (Option option : section.buttons()) {
                Button button = new Button(option.label());
                button.setId(option.id());
                button.setOnAction(e -> press(option.id()));
                buttons.getChildren().add(button);
            }
            if (!section.fields().isEmpty()) {
                panel.getChildren().add(grid);
            }
            if (!section.buttons().isEmpty()) {
                panel.getChildren().add(buttons);
                section.fields().forEach(field -> {
                    if (fields.get(field.key()) instanceof TextField typed) {
                        typed.setOnAction(e -> press(section.buttons().getFirst().id()));
                    }
                });
            }
            sections.getChildren().add(panel);
        }

        private Control control(Field field) {
            if (field.kind() == Kind.CHOICE) {
                ComboBox<Option> choice = new ComboBox<>();
                choice.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(Option option) {
                        return option == null ? "" : option.label();
                    }

                    @Override
                    public Option fromString(String label) {
                        return null;   // nothing is typed in it
                    }
                });
                choice.getItems().setAll(field.options());
                choice.getSelectionModel().selectFirst();
                return choice;
            }
            return field.kind() == Kind.PASSWORD ? new PasswordField() : new TextField();
        }

        private void press(String button) {
            if (button.equals("out") && !mayLeave.getAsBoolean()) {
                return;
            }
            Map<String, char[]> typed = new HashMap<>();
            fields.forEach((key, control) -> typed.put(key, typed(control)));
            Said said = desk.press(button, typed);
            LoginNow.set(desk.who().orElse(null));
            if (said.what() == What.OUT || asking && said.what() == What.IN) {
                stage.close();
            } else if (said.bad()) {
                // What was typed stays, but for the passwords.
                fields.values().forEach(control -> {
                    if (control instanceof PasswordField password) {
                        password.clear();
                    }
                });
                say(said.message(), true);
            } else {
                show(said.message());
            }
        }

        private static char[] typed(Control control) {
            if (control instanceof ComboBox<?> choice) {
                return choice.getValue() instanceof Option option ? option.id().toCharArray() : new char[0];
            }
            return ((TextField) control).getText().toCharArray();
        }

        private static Label text(String words) {
            Label label = new Label(words);
            label.setWrapText(true);
            label.setMinHeight(Region.USE_PREF_SIZE);
            return label;
        }
    }
}

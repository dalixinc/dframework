package com.dframework.fx.notify;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Popup;
import javafx.stage.PopupWindow;
import javafx.stage.Window;

import com.dframework.fx.FxIcons;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

/**
 * A short, non-blocking notification that appears in the bottom-right corner
 * of the window and fades away by itself. The JavaFX twin of Swing's
 * {@code DToast}, with the same types and builder.
 *
 * <pre>{@code
 * DToast.success(node, "Saved");
 * DToast.builder(node)
 *         .type(DToast.Type.WARNING)
 *         .title("Deleted 3 calls")
 *         .message("They are in the bin for 30 days.")
 *         .action("Undo", this::undoDelete)
 *         .show();
 * }</pre>
 *
 * <p>Toasts stack when several are shown, pause while the mouse is over them,
 * and close on click. They follow the window when it moves or is resized.
 */
public final class DToast {

    /** What kind of news it is; sets the accent colour. */
    public enum Type {
        INFO(Color.web("#2F80ED")),
        SUCCESS(Color.web("#27AE60")),
        WARNING(Color.web("#E2A100")),
        ERROR(Color.web("#E0443E"));

        private final Color accent;

        Type(Color accent) {
            this.accent = accent;
        }

        /** The id of this type's flat icon among DFramework's icons: info, success, warning or error. */
        public String iconId() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public Color accent() {
            return accent;
        }
    }

    /** Style class of a toast's content, for applications that restyle it. */
    public static final String STYLE_CLASS = "d-toast";

    private static final double MARGIN = 16;
    private static final double GAP = 8;
    private static final double MAX_WIDTH = 380;
    private static final javafx.util.Duration FADE = javafx.util.Duration.millis(180);
    private static final Map<Window, List<DToast>> STACKS = new WeakHashMap<>();
    private static Duration defaultDuration = Duration.ofSeconds(4);
    private static boolean animated = true;

    private final Window window;
    private final Popup popup = new Popup();
    private final HBox box;
    private final PauseTransition timer;
    private final InvalidationListener follow;
    private boolean closing;

    private DToast(Builder b, Window window) {
        this.window = window;
        this.follow = o -> layout(window);   // closes the stack if the window goes away
        boolean dark = FxThemeManager.current().map(FxTheme::isDark).orElse(false);

        Region accent = new Region();
        accent.setMinWidth(4);
        accent.setPrefWidth(4);
        accent.setStyle("-fx-background-color: " + web(b.type.accent()) + "; -fx-background-radius: 6 0 0 6;");

        VBox text = new VBox(2);
        if (b.title != null && !b.title.isBlank()) {
            Label title = new Label(b.title);
            title.setStyle("-fx-font-weight: bold;");
            text.getChildren().add(title);
        }
        Label message = new Label(b.message);
        message.setWrapText(true);
        text.getChildren().add(message);
        // Fixed colours, so a toast reads the same in AtlantaFX, Modena and Caspian.
        String ink = "-fx-text-fill: " + (dark ? "#ECEFF4" : "#1F2328") + ";";
        text.getChildren().forEach(n -> n.setStyle(n.getStyle() + ink));
        text.setPadding(new Insets(10, 12, 10, 10));
        HBox.setHgrow(text, Priority.ALWAYS);

        box = new HBox(accent, text);
        // Erin's status icon (her Spectrum Collection), unless the application chose the Classic icon set.
        Node icon = FxIcons.view(FxIcons.small(b.type.iconId(), 24), 24);
        if (icon != null) {
            HBox.setMargin(icon, new Insets(10, 0, 10, 10));
            box.getChildren().add(1, icon);
        }
        if (b.actionText != null) {
            Button action = new Button(b.actionText);
            action.setOnAction(e -> {
                b.action.run();
                dismiss();
            });
            HBox.setMargin(action, new Insets(0, 10, 0, 0));
            box.getChildren().add(action);
        }
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(MAX_WIDTH);
        box.getStyleClass().add(STYLE_CLASS);
        box.setStyle("-fx-background-color: " + (dark ? "#2E3440" : "white") + "; -fx-background-radius: 6;"
                + "-fx-border-color: " + (dark ? "#4C566A" : "#D0D7DE") + "; -fx-border-radius: 6;");
        box.setEffect(new DropShadow(12, Color.rgb(0, 0, 0, 0.25)));
        box.setOnMouseClicked(e -> dismiss());
        box.setAccessibleText((b.title != null ? b.title + ". " : "") + b.message);
        popup.getContent().add(box);
        // Place the toast itself, not its window (which is larger, to make room for the shadow).
        popup.setAnchorLocation(PopupWindow.AnchorLocation.CONTENT_BOTTOM_RIGHT);

        timer = b.duration == null ? null : new PauseTransition(javafx.util.Duration.millis(b.duration.toMillis()));
        if (timer != null) {
            timer.setOnFinished(e -> dismiss());
            box.setOnMouseEntered(e -> timer.pause());
            box.setOnMouseExited(e -> timer.play());
        }
    }

    public static DToast info(Node owner, String message) {
        return builder(owner).type(Type.INFO).message(message).show();
    }

    public static DToast success(Node owner, String message) {
        return builder(owner).type(Type.SUCCESS).message(message).show();
    }

    public static DToast warning(Node owner, String message) {
        return builder(owner).type(Type.WARNING).message(message).show();
    }

    public static DToast error(Node owner, String message) {
        return builder(owner).type(Type.ERROR).message(message).show();
    }

    /** For a toast with a title, an action or its own duration. */
    public static Builder builder(Node owner) {
        return new Builder(owner);
    }

    /** How long toasts stay unless a builder says otherwise. Initially four seconds. */
    public static void setDefaultDuration(Duration duration) {
        defaultDuration = Objects.requireNonNull(duration, "duration");
    }

    public static Duration getDefaultDuration() {
        return defaultDuration;
    }

    /** Turns fading off, e.g. in tests. */
    public static void setAnimated(boolean animated) {
        DToast.animated = animated;
    }

    public static boolean isAnimated() {
        return animated;
    }

    /** The toasts showing in {@code window}, oldest first. Call on the JavaFX thread. */
    public static List<DToast> showing(Window window) {
        return List.copyOf(STACKS.getOrDefault(window, List.of()));
    }

    public boolean isShowing() {
        return popup.isShowing() && !closing;
    }

    /** The toast's content, e.g. to read its text in a test. */
    public Node getContent() {
        return box;
    }

    /** Closes the toast now, fading it out. */
    public void dismiss() {
        if (closing || !popup.isShowing()) {
            return;
        }
        closing = true;
        if (timer != null) {
            timer.stop();
        }
        if (animated) {
            FadeTransition fade = new FadeTransition(FADE, box);
            fade.setToValue(0);
            fade.setOnFinished(e -> close());
            fade.play();
        } else {
            close();
        }
    }

    private void open() {
        List<DToast> stack = STACKS.computeIfAbsent(window, w -> {
            InvalidationListener relayout = o -> layout(w);
            w.xProperty().addListener(relayout);
            w.yProperty().addListener(relayout);
            w.widthProperty().addListener(relayout);
            w.heightProperty().addListener(relayout);
            return new ArrayList<>();
        });
        stack.add(this);
        window.showingProperty().addListener(follow);
        popup.show(window);
        if (animated) {
            box.setOpacity(0);
            FadeTransition fade = new FadeTransition(FADE, box);
            fade.setToValue(1);
            fade.play();
        }
        layout(window);
        if (timer != null) {
            timer.play();
        }
    }

    private void close() {
        popup.hide();
        window.showingProperty().removeListener(follow);
        List<DToast> stack = STACKS.get(window);
        if (stack != null) {
            stack.remove(this);
        }
        layout(window);
    }

    /** Stacks the window's toasts upwards from its bottom-right corner, newest at the bottom. */
    private static void layout(Window window) {
        List<DToast> stack = STACKS.get(window);
        if (stack == null) {
            return;
        }
        if (!window.isShowing()) {
            List.copyOf(stack).forEach(DToast::close);
            return;
        }
        double bottom = window.getY() + window.getHeight() - MARGIN;
        for (int i = stack.size() - 1; i >= 0; i--) {
            DToast toast = stack.get(i);
            toast.box.applyCss();
            double width = Math.min(MAX_WIDTH, toast.box.prefWidth(-1));
            double height = toast.box.prefHeight(width);
            toast.box.resize(width, height);
            toast.popup.setAnchorX(window.getX() + window.getWidth() - MARGIN);
            toast.popup.setAnchorY(bottom);
            bottom -= height + GAP;
        }
    }

    private static String web(Color c) {
        return String.format("#%02X%02X%02X", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255),
                Math.round(c.getBlue() * 255));
    }

    /** Builds a toast: {@code DToast.builder(node).type(...).message(...).show()}. */
    public static final class Builder {

        private final Node owner;
        private Type type = Type.INFO;
        private String title;
        private String message = "";
        private Duration duration = defaultDuration;
        private String actionText;
        private Runnable action;

        private Builder(Node owner) {
            this.owner = Objects.requireNonNull(owner, "owner");
        }

        public Builder type(Type type) {
            this.type = Objects.requireNonNull(type, "type");
            return this;
        }

        /** Optional bold first line. */
        public Builder title(String title) {
            this.title = title;
            return this;
        }

        public Builder message(String message) {
            this.message = Objects.requireNonNull(message, "message");
            return this;
        }

        /** How long before it fades; {@code null} keeps it until closed. */
        public Builder duration(Duration duration) {
            this.duration = duration;
            return this;
        }

        /** Keeps the toast until the user closes it. */
        public Builder sticky() {
            return duration(null);
        }

        /** Adds a button such as "Undo"; clicking it runs {@code action} and closes the toast. */
        public Builder action(String text, Runnable action) {
            this.actionText = Objects.requireNonNull(text, "text");
            this.action = Objects.requireNonNull(action, "action");
            return this;
        }

        /**
         * Shows the toast. Safe from any thread; off the JavaFX thread it
         * appears shortly afterwards.
         *
         * @throws IllegalArgumentException if {@code owner} is not in a showing window
         */
        public DToast show() {
            Window window = owner.getScene() == null ? null : owner.getScene().getWindow();
            if (window == null || !window.isShowing()) {
                throw new IllegalArgumentException("A toast needs a node in a showing window");
            }
            DToast toast = new DToast(this, window);
            if (Platform.isFxApplicationThread()) {
                toast.open();
            } else {
                Platform.runLater(toast::open);
            }
            return toast;
        }
    }
}

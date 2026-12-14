package com.dframework.fx.plugin;

import java.net.URL;
import java.util.Map;
import java.util.Optional;

import javafx.beans.InvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.stage.Window;

import com.dframework.core.icon.IconColour;
import com.dframework.core.plugin.PluginRuntime;
import com.dframework.fx.FxIcons;

/**
 * Hosts one {@link FxPlugin}: a slim header with the plugin's icon, name and
 * description, and the plugin's own view beneath it. The JavaFX twin of
 * Swing's {@code DPluginPane}, sharing its lifecycle through
 * {@link PluginRuntime}.
 *
 * <p>The view is created the first time the pane is showing, so unused
 * plugins cost nothing. The pane counts as showing when it and its parents
 * are visible and it is in a window that is showing, so a host can switch
 * between plugins either by swapping panes in and out of the scene or by
 * toggling their visibility (as in a {@code StackPane} of cards). If the
 * plugin fails while starting, the pane shows what went wrong instead.
 * Created by {@link FxPluginHost#mount(FxPlugin)}.
 */
public class FxPluginPane extends BorderPane {

    /** Style class of the header, for applications that restyle it. */
    public static final String HEADER_STYLE_CLASS = "dframework-plugin-header";

    private final FxPlugin plugin;
    private final FxPluginContext context;
    private final PluginRuntime<Node> runtime;
    private final HBox header;

    private final InvalidationListener recheck = o -> refreshShowing();
    private final ChangeListener<Window> windowChanged = (obs, old, now) -> {
        if (old != null) {
            old.showingProperty().removeListener(recheck);
        }
        if (now != null) {
            now.showingProperty().addListener(recheck);
        }
        refreshShowing();
    };
    private Node watchedParent;

    /**
     * @param name   what to call it here, usually the plugin's own name
     * @param colour the colour of its icon
     */
    FxPluginPane(FxPlugin plugin, String name, IconColour colour, ContextFactory contexts) {
        this.plugin = plugin;
        this.context = contexts.create(plugin, this);
        this.runtime = new PluginRuntime<>(plugin, context, () -> plugin.createView(context));

        Label title = new Label(name);
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 1.15em;");
        title.setGraphic(headerIcon(plugin, colour));
        FxIcons.onChange(() -> title.setGraphic(headerIcon(plugin, colour)));
        title.setGraphicTextGap(8);
        title.setMinWidth(Region.USE_PREF_SIZE);   // the description shortens first, never the name
        Label description = new Label(plugin.description());
        description.getStyleClass().add("text-muted");   // AtlantaFX's quieter text
        description.setOpacity(0.75);
        header = new HBox(10, title, description);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(8, 12, 6, 12));
        header.getStyleClass().add(HEADER_STYLE_CLASS);
        setTop(header);

        visibleProperty().addListener(recheck);
        parentProperty().addListener((obs, old, now) -> watchParent(now));
        sceneProperty().addListener((obs, old, now) -> watchScene(old, now));
    }

    /** Creates the plugin's context; the factory is the host's. */
    @FunctionalInterface
    interface ContextFactory {
        FxPluginContext create(FxPlugin plugin, FxPluginPane pane);
    }

    public FxPlugin getPlugin() {
        return plugin;
    }

    public FxPluginContext getContext() {
        return context;
    }

    /** Whether the plugin's view has been created (successfully or not). */
    public boolean isStarted() {
        return runtime.isStarted();
    }

    /** Whether the plugin threw while creating its view. */
    public boolean isFailed() {
        return runtime.isFailed();
    }

    /** Starts the plugin if needed and passes it a request from another plugin. */
    boolean request(Map<String, String> request) {
        start();
        return runtime.request(request);
    }

    /** Why the plugin couldn't start, if it couldn't. */
    public Optional<Throwable> getFailure() {
        return runtime.failure();
    }

    /** The plugin's view, once started. */
    public Optional<Node> getView() {
        return runtime.view();
    }

    /** Shows or hides the name-and-description header. */
    public void setHeaderVisible(boolean visible) {
        header.setVisible(visible);
        header.setManaged(visible);
    }

    /** Starts the plugin now rather than waiting for it to be shown. */
    public void start() {
        if (runtime.start()) {
            setCenter(runtime.view().orElseGet(this::failureView));
        }
    }

    /**
     * Rechecks whether the pane is on screen and tells the plugin if that
     * changed. Called automatically; a host whose navigation hides panes in
     * some other way can call it too.
     */
    public void refreshShowing() {
        boolean now = isOnScreen();
        if (now) {
            start();
        }
        runtime.setShowing(now);
    }

    /** Shuts the plugin down. The host calls this; it is safe to call twice. */
    void dispose() {
        runtime.dispose();
    }

    private boolean isOnScreen() {
        Scene scene = getScene();
        if (scene == null || scene.getWindow() == null || !scene.getWindow().isShowing()) {
            return false;
        }
        for (Node node = this; node != null; node = node.getParent()) {
            if (!node.isVisible()) {
                return false;
            }
        }
        return true;
    }

    /** Hosts usually switch cards by toggling the parent's children, so watch the direct parent too. */
    private void watchParent(Node parent) {
        if (watchedParent != null) {
            watchedParent.visibleProperty().removeListener(recheck);
        }
        watchedParent = parent;
        if (parent != null) {
            parent.visibleProperty().addListener(recheck);
        }
        refreshShowing();
    }

    private void watchScene(Scene old, Scene now) {
        if (old != null) {
            old.windowProperty().removeListener(windowChanged);
            if (old.getWindow() != null) {
                old.getWindow().showingProperty().removeListener(recheck);
            }
        }
        if (now != null) {
            now.windowProperty().addListener(windowChanged);
            if (now.getWindow() != null) {
                now.getWindow().showingProperty().addListener(recheck);
            }
        }
        refreshShowing();
    }

    private Node failureView() {
        TextArea text = new TextArea(runtime.failureMessage());
        text.setEditable(false);
        text.setWrapText(true);
        return text;
    }

    /** The plugin's flat icon, or its own icon at 20 pixels under Classic or without an icon id. */
    private static Node headerIcon(FxPlugin plugin, IconColour colour) {
        String id = plugin.iconId();
        Optional<Image> flat = id == null ? Optional.empty() : FxIcons.small(id, 24, colour);
        return flat.isPresent() ? FxIcons.view(flat, 24) : icon(plugin.iconUrl()).orElse(null);
    }

    private static Optional<Node> icon(URL url) {
        if (url == null) {
            return Optional.empty();
        }
        ImageView view = new ImageView(new Image(url.toExternalForm(), 20, 20, true, true));
        return Optional.of(view);
    }
}

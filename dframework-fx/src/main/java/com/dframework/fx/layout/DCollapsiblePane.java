package com.dframework.fx.layout;

import java.util.Locale;
import java.util.Objects;
import java.util.prefs.Preferences;

import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;

/**
 * A titled section whose content folds away when the header is clicked, for
 * detail that some users want and others don't. The JavaFX twin of Swing's
 * {@code DCollapsiblePane}.
 *
 * <pre>{@code
 * DCollapsiblePane details = new DCollapsiblePane("Under the hood", commandPane);
 * details.rememberState(prefs, "underTheHood");   // reopen as the user left it
 * root.setCenter(DCollapsiblePane.splitBelow(results, details));
 * }</pre>
 *
 * <p>It is a {@link TitledPane}, so {@link #expandedProperty()}, the keyboard
 * (<kbd>Space</kbd> and <kbd>Enter</kbd> on the header), screen readers and
 * every theme's styling work as usual. It adds what DFramework's sections
 * share in both toolkits: remembering whether it was open, a header tooltip
 * that says what a click will do, and {@link #splitBelow}.
 *
 * <p>Style class, for a stylesheet: {@code d-collapsible-pane}, as well as
 * {@code titled-pane}.
 */
public class DCollapsiblePane extends TitledPane {

    /** The most of a split's height that {@link #splitBelow} gives the details, as in Swing. */
    public static final double DETAILS_SHARE = 1.0 / 3;

    private final Tooltip tooltip = new Tooltip();
    private final ChangeListener<Boolean> saver = (o, was, now) -> save();
    private Preferences store;
    private String storeKey;

    /** A pane that starts expanded. */
    public DCollapsiblePane(String title, Node content) {
        this(title, content, true);
    }

    public DCollapsiblePane(String title, Node content, boolean expanded) {
        super(Objects.requireNonNull(title, "title"), Objects.requireNonNull(content, "content"));
        getStyleClass().add("d-collapsible-pane");
        setExpanded(expanded);
        // On the header only: a tooltip on the whole pane would pop up over the content too.
        skinProperty().addListener((o, was, now) -> installTooltip());
        expandedProperty().addListener((o, was, now) -> updateHeader());
        textProperty().addListener((o, was, now) -> updateHeader());
        updateHeader();
    }

    /**
     * Restores the expanded state saved under {@code key} (if any) and saves it
     * whenever it changes, so the pane reopens as the user left it.
     */
    public void rememberState(Preferences node, String key) {
        Objects.requireNonNull(node, "node");
        Objects.requireNonNull(key, "key");
        expandedProperty().removeListener(saver);
        setExpanded(node.getBoolean(key, isExpanded()));
        store = node;
        storeKey = key;
        expandedProperty().addListener(saver);
    }

    /**
     * Puts {@code main} above {@code details} in a split the user can drag.
     * {@code details} get their preferred height, but never more than a third,
     * and collapsing them gives the room back to {@code main}, so the details
     * never squeeze the content they describe. A resized window places the
     * divider again. For another share, use {@link Splits#detailsBelow}.
     *
     * <pre>{@code
     * root.setCenter(DCollapsiblePane.splitBelow(results, new DCollapsiblePane("Under the hood", commands)));
     * }</pre>
     */
    public static SplitPane splitBelow(Node main, DCollapsiblePane details) {
        return Splits.detailsBelow(main, details, DETAILS_SHARE);
    }

    /** The header's tooltip, "Hide …" or "Show …". */
    public Tooltip getHeaderTooltip() {
        return tooltip;
    }

    private void installTooltip() {
        // The skin's own title bar, not lookup(), which could find a titled pane inside the content.
        for (Node child : getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("title")) {
                Tooltip.install(child, tooltip);
            }
        }
    }

    private void save() {
        if (store != null) {
            store.putBoolean(storeKey, isExpanded());
        }
    }

    private void updateHeader() {
        String title = getText() == null ? "" : getText();
        String lower = title.toLowerCase(Locale.ROOT);
        tooltip.setText(isExpanded() ? "Hide " + lower : "Show " + lower);
        setAccessibleHelp(isExpanded() ? "Expanded" : "Collapsed");
    }
}

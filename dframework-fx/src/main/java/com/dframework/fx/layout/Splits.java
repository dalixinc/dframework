package com.dframework.fx.layout;

import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.Region;

/**
 * Split-pane layouts for tools. The JavaFX twin of Swing's
 * {@code DCollapsiblePane.splitBelow}.
 */
public final class Splits {

    /** Room for the main content that the details never take. */
    private static final double MAIN_MINIMUM = 80;

    /** The details get all they'd like if the main content keeps at least this share. */
    static final double MAIN_SHARE_KEPT = 0.5;

    private Splits() {
    }

    /**
     * Puts collapsible {@code details} (such as "Under the hood") below
     * {@code main}, with a divider people can drag. The details get their
     * preferred height if that leaves {@code main} at least half the space.
     * Otherwise they get no more than {@code maxShare} of it, so they can't
     * crowd out what they describe, unless that's less than their minimum:
     * then they get their minimum, so nothing in them is cut off.
     * Collapsing them gives the room back, and a resized window refits both
     * parts.
     *
     * <pre>{@code
     * TitledPane underTheHood = new TitledPane("Under the hood", commandPane);
     * root.setCenter(Splits.detailsBelow(results, underTheHood, 0.4));
     * }</pre>
     *
     * @param maxShare the largest fraction of the height the details take when they open, e.g. 0.4
     */
    public static SplitPane detailsBelow(Node main, TitledPane details, double maxShare) {
        SplitPane split = new SplitPane(main, details);
        split.setOrientation(Orientation.VERTICAL);
        details.setAnimated(false);   // so the divider can follow the change at once
        if (main instanceof Region region) {
            region.setMinHeight(MAIN_MINIMUM);
        }
        SplitPane.setResizableWithParent(details, false);
        details.expandedProperty().addListener((o, was, now) -> Platform.runLater(() -> fit(split, details, maxShare)));
        split.heightProperty().addListener((o, was, now) -> {
            fit(split, details, maxShare);
            // Again once this layout pass is over: the first time the split is shown, the
            // details' content hasn't been laid out yet and reports too small a minimum (a
            // table's header isn't counted), which cut off the end of App Manager's
            // "Under the hood".
            Platform.runLater(() -> fit(split, details, maxShare));
        });
        return split;
    }

    /**
     * Places the divider so {@code details} get their preferred height if
     * {@code main} keeps half, otherwise up to {@code maxShare}, and at least
     * their minimum height when expanded.
     */
    static void fit(SplitPane split, TitledPane details, double maxShare) {
        double available = split.getHeight();
        if (available <= 0) {
            return;
        }
        double width = details.getWidth() > 0 ? details.getWidth() : split.getWidth();
        // What the open details need so nothing in them is cut off, measured before the
        // minimum is lowered below (which lets the divider be dragged to the title bar).
        details.setMinHeight(Region.USE_COMPUTED_SIZE);
        double least = details.minHeight(width);
        Node title = details.lookup(".title");
        if (title != null) {
            // Its content's minimum would otherwise hold the divider down; let it shrink to the title bar.
            details.setMinHeight(title.prefHeight(width));
        }
        double wanted;
        if (details.isExpanded()) {
            details.setMaxHeight(Region.USE_COMPUTED_SIZE);
            // All they'd like if the main content keeps half; otherwise the share caps them, but
            // never below the minimum: past that, the content is squeezed and its last lines
            // disappear (App Manager's audit-log note did).
            double preferred = details.prefHeight(width);
            wanted = preferred <= available * (1 - MAIN_SHARE_KEPT) ? preferred
                    : Math.min(preferred, Math.max(available * maxShare, least));
        } else {
            wanted = details.prefHeight(width);   // just the title bar
            details.setMaxHeight(wanted);          // and no dragging it open again
        }
        double mainHeight = Math.max(MAIN_MINIMUM, available - wanted);
        split.setDividerPositions(Math.min(1, mainHeight / available));
    }
}

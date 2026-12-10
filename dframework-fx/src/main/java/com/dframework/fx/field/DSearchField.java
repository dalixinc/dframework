package com.dframework.fx.field;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javafx.animation.PauseTransition;
import javafx.scene.Cursor;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.control.Label;
import javafx.scene.control.Skin;
import javafx.scene.control.TextField;
import javafx.scene.control.skin.TextFieldSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

/**
 * The JavaFX search box: a magnifier, a hint while empty, a clear button, and
 * <kbd>Esc</kbd> to clear. It is the JavaFX twin of the Swing
 * {@code DSearchField}.
 *
 * <p>Listeners registered with {@link #onSearch(Consumer)} hear the text once
 * the user pauses typing (debounced), so a large table is not re-filtered on
 * every keystroke. Enter and clearing notify straight away.
 *
 * <pre>{@code
 * DSearchField search = new DSearchField("Search calls");
 * search.onSearch(table::setFilterText);
 * }</pre>
 */
public class DSearchField extends TextField {

    private static final Duration DEFAULT_DELAY = Duration.millis(150);
    private static final double MIN_TEXT_WIDTH = 40;
    /** A magnifier and a cross, as shapes so they don't depend on the fonts installed. */
    private static final String MAGNIFIER = "M6.5 1a5.5 5.5 0 0 1 4.38 8.82l3.65 3.65-1.06 1.06-3.65-3.65A5.5 5.5 0 1 1 6.5 1z"
            + "m0 1.5a4 4 0 1 0 0 8 4 4 0 0 0 0-8z";
    private static final String CROSS = "M3.7 2.6 8 6.9l4.3-4.3 1.1 1.1L9.1 8l4.3 4.3-1.1 1.1L8 9.1l-4.3 4.3-1.1-1.1L6.9 8"
            + " 2.6 3.7z";

    private final List<Consumer<String>> listeners = new ArrayList<>();
    private final PauseTransition debounce = new PauseTransition(DEFAULT_DELAY);
    private final Label magnifier = new Label(null, icon(MAGNIFIER));
    private final Label clear = new Label(null, icon(CROSS));
    private String lastFired = "";

    public DSearchField() {
        this("Search");
    }

    /** @param prompt grey hint shown while empty, e.g. "Search calls" */
    public DSearchField(String prompt) {
        setPromptText(prompt);
        setAccessibleText(prompt);
        getStyleClass().add("d-search-field");

        magnifier.setStyle("-fx-opacity: 0.6; -fx-padding: 0 4 0 0;");

        clear.setStyle("-fx-opacity: 0.6; -fx-padding: 0 4 0 2;");
        clear.setCursor(Cursor.HAND);
        clear.setAccessibleText("Clear search");
        clear.setOnMouseClicked(e -> {
            clear();
            requestFocus();
        });
        clear.visibleProperty().bind(textProperty().isNotEmpty());

        debounce.setOnFinished(e -> fire());
        textProperty().addListener((o, was, now) -> changed());
        // Enter searches straight away, without waiting for the pause.
        setOnAction(e -> fire());
        // Esc clears; with nothing to clear it is left for dialogs and palettes.
        addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE && !getText().isEmpty()) {
                clear();
                e.consume();
            }
        });
    }

    @Override
    protected Skin<?> createDefaultSkin() {
        return new SearchSkin(this);
    }

    /** The usual text field skin, with the magnifier on the left and the clear cross on the right. */
    private static final class SearchSkin extends TextFieldSkin {

        private final DSearchField field;

        SearchSkin(DSearchField field) {
            super(field);
            this.field = field;
            getChildren().addAll(field.magnifier, field.clear);
        }

        @Override
        protected void layoutChildren(double x, double y, double w, double h) {
            double left = snapSizeX(field.magnifier.prefWidth(h));
            double right = snapSizeX(field.clear.prefWidth(h));
            super.layoutChildren(x + left, y, Math.max(0, w - left - right), h);
            layoutInArea(field.magnifier, x, y, left, h, 0, HPos.LEFT, VPos.CENTER);
            layoutInArea(field.clear, x + w - right, y, right, h, 0, HPos.RIGHT, VPos.CENTER);
        }

        /**
         * Room for the icons and a few characters. Left to SkinBase, the minimum
         * would be where the children sit now, so the field could grow but never shrink.
         */
        @Override
        protected double computeMinWidth(double h, double top, double right, double bottom, double left) {
            return left + right + field.magnifier.prefWidth(h) + field.clear.prefWidth(h) + MIN_TEXT_WIDTH;
        }

        @Override
        protected double computePrefWidth(double h, double top, double right, double bottom, double left) {
            return super.computePrefWidth(h, top, right, bottom, left)
                    + field.magnifier.prefWidth(h) + field.clear.prefWidth(h);
        }
    }

    private static SVGPath icon(String path) {
        SVGPath icon = new SVGPath();
        icon.setContent(path);
        icon.setScaleX(0.85);
        icon.setScaleY(0.85);
        icon.setFill(Color.GRAY);   // mid-grey reads on light and dark themes alike
        return icon;
    }

    /** Calls {@code listener} with the text after the user pauses typing, and on Enter or clear. */
    public void onSearch(Consumer<String> listener) {
        listeners.add(listener);
    }

    /** The pause before listeners hear of a change; zero notifies on every change. Default 150 ms. */
    public void setSearchDelay(Duration delay) {
        debounce.setDuration(delay);
    }

    public Duration getSearchDelay() {
        return debounce.getDuration();
    }

    private void changed() {
        // Clearing should feel instant; typing waits for a pause.
        if (getText().isEmpty() || debounce.getDuration().lessThanOrEqualTo(Duration.ZERO)) {
            fire();
        } else {
            debounce.playFromStart();
        }
    }

    private void fire() {
        debounce.stop();
        String text = getText() == null ? "" : getText();
        if (text.equals(lastFired)) {
            return;
        }
        lastFired = text;
        listeners.forEach(listener -> listener.accept(text));
    }
}

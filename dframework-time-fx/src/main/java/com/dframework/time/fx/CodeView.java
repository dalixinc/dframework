package com.dframework.time.fx;

import java.util.ArrayList;
import java.util.List;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.HitInfo;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.time.JavaSyntax;

/**
 * An example's code: syntax-coloured to read, plain to edit. JavaFX 21 has
 * no text control that is both editable and coloured, so the code shows as
 * coloured text, and clicking it (or tabbing to it) swaps in a text area
 * with the caret where you clicked. When focus leaves, it's coloured again.
 */
final class CodeView extends StackPane {

    private final TextArea editor = new TextArea();
    private final TextFlow flow = new TextFlow();
    private final ScrollPane reader = new ScrollPane(flow);
    private final ReadOnlyBooleanWrapper editing = new ReadOnlyBooleanWrapper(this, "editing");
    private double fontSize = 13;
    private final java.util.function.Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::highlight);

    CodeView() {
        getStyleClass().add("d-code-view");
        editor.setWrapText(false);
        editor.getStyleClass().add("d-code-editor");
        flow.setPadding(new Insets(6, 8, 6, 8));
        flow.getStyleClass().add("d-code");
        // Painted as each theme paints its text boxes, so it matches the editor it turns into.
        reader.getStyleClass().addAll("text-input", "d-code-reader");
        reader.setFocusTraversable(true);
        getChildren().addAll(editor, reader);
        showReader();

        editor.textProperty().addListener(o -> {
            if (!editing.get()) {
                highlight();   // changed from outside, such as Reset
            }
        });
        editor.focusedProperty().addListener((o, was, focused) -> {
            if (!focused) {
                showReader();
            }
        });
        // On press, so the caret goes where the click was before the focus handler below acts.
        reader.setOnMousePressed(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                HitInfo hit = flow.hitTest(flow.sceneToLocal(e.getSceneX(), e.getSceneY()));
                edit(Math.max(0, Math.min(editor.getLength(), hit.getInsertionIndex())));
            }
        });
        reader.focusedProperty().addListener((o, was, focused) -> {
            if (focused) {
                // Reached by Tab: edit, keeping the caret where it was. A click focuses the reader
                // before its press arrives, so wait: by then a click has placed the caret itself.
                Platform.runLater(() -> {
                    if (!editing.get() && reader.isFocused()) {
                        edit(-1);
                    }
                });
            }
        });
        // Page Up and Down move between lessons, not through the code.
        editor.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.PAGE_UP || e.getCode() == KeyCode.PAGE_DOWN) {
                fireEvent(e.copyFor(this, this));
                e.consume();
            }
        });
        // Recolour when the theme changes, listening only while on screen so a closed view can go.
        sceneProperty().addListener((o, was, scene) -> {
            if (scene == null) {
                FxThemeManager.removeThemeListener(themeListener);
            } else if (was == null) {
                FxThemeManager.addThemeListener(themeListener);
            }
        });
        setFontSize(13);
    }

    /** The code as it stands, edits included. */
    String getCode() {
        return editor.getText();
    }

    /** Replaces the code, scrolled to the top, and leaves editing. */
    void setCode(String code) {
        boolean wasEditing = editing.get();
        editing.set(false);
        editor.setText(code);
        editor.positionCaret(0);
        editor.setScrollTop(0);
        highlight();
        reader.setVvalue(0);
        reader.setHvalue(0);
        if (wasEditing) {
            showReader();
        }
    }

    /** True while the plain text area is showing for editing. */
    ReadOnlyBooleanProperty editingProperty() {
        return editing.getReadOnlyProperty();
    }

    boolean isEditing() {
        return editing.get();
    }

    /** Swaps in the text area, with the caret at {@code caret} (or where it was, if negative). */
    void edit(int caret) {
        editing.set(true);
        editor.setVisible(true);
        reader.setVisible(false);
        if (caret >= 0) {
            editor.positionCaret(caret);
        }
        editor.requestFocus();
    }

    private void showReader() {
        editing.set(false);
        highlight();
        reader.setVisible(true);
        editor.setVisible(false);
    }

    /** The text area, so the view can add its keys. */
    TextArea editor() {
        return editor;
    }

    /** The coloured pieces showing, for tests. */
    List<Text> pieces() {
        return flow.getChildren().stream().map(Text.class::cast).toList();
    }

    void setFontSize(double size) {
        fontSize = size;
        editor.setStyle("-fx-font-family: monospace; -fx-font-size: " + size + "px;");
        highlight();
    }

    private void highlight() {
        String text = editor.getText() == null ? "" : editor.getText();
        boolean dark = FxThemeManager.current().map(FxTheme::isDark).orElse(false);
        Color plain = dark ? Color.web("#D4D4D4") : Color.web("#1F2328");
        List<Text> pieces = new ArrayList<>();
        int at = 0;
        for (JavaSyntax.Span span : JavaSyntax.spans(text)) {
            if (span.start() > at) {
                pieces.add(piece(text.substring(at, span.start()), plain, false, false));
            }
            String part = text.substring(span.start(), span.start() + span.length());
            pieces.add(switch (span.kind()) {
                case KEYWORD -> piece(part, Color.web(dark ? "#CC7832" : "#0033B3"), true, false);
                case TYPE -> piece(part, Color.web(dark ? "#6FAFBD" : "#0E7C86"), false, false);
                case STRING -> piece(part, Color.web(dark ? "#6A8759" : "#067D17"), false, false);
                case NUMBER -> piece(part, Color.web(dark ? "#6897BB" : "#1750EB"), false, false);
                case COMMENT -> piece(part, Color.web(dark ? "#808080" : "#8C8C8C"), false, true);
            });
            at = span.start() + span.length();
        }
        if (at < text.length()) {
            pieces.add(piece(text.substring(at), plain, false, false));
        }
        flow.getChildren().setAll(pieces);
    }

    private Text piece(String text, Color colour, boolean bold, boolean italic) {
        Text t = new Text(text);
        t.setFill(colour);
        t.setFont(Font.font("monospace", bold ? FontWeight.BOLD : FontWeight.NORMAL,
                italic ? FontPosture.ITALIC : FontPosture.REGULAR, fontSize));
        return t;
    }
}

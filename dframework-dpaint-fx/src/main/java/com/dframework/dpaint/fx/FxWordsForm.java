package com.dframework.dpaint.fx;

import com.dframework.dpaint.Colours;
import com.dframework.dpaint.Words;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;

/** Words to put on the picture, and how they look. */
final class FxWordsForm extends VBox {

    final TextArea text = new TextArea();
    final ComboBox<String> font = new ComboBox<>();
    final Spinner<Integer> size;
    final CheckBox bold = new CheckBox("Bold");
    final CheckBox italic = new CheckBox("Italic");

    final Spinner<Integer> outline;
    final ColorPicker outlineColour;
    /** The picture shows them once the typing rests. */
    private final PauseTransition soon = new PauseTransition(Duration.millis(40));

    FxWordsForm(Words last, Consumer<Words> show) {
        super(8);
        soon.setOnFinished(e -> show.accept(words()));
        outline = new Spinner<>(0, Words.THICKEST_OUTLINE, last.outline());
        outline.setEditable(true);
        outline.setPrefWidth(74);
        outline.setAccessibleText("Outline, in pixels");
        outline.setTooltip(new Tooltip("How thick a line to draw round each letter, or 0 for none"));
        outlineColour = new ColorPicker(Color.web(Colours.hex(last.outlineColour())));
        outlineColour.setAccessibleText("The outline's colour");
        font.getItems().setAll(Words.fonts());
        font.setValue(last.font());
        font.setPrefWidth(190);
        font.setAccessibleText("Font");
        size = new Spinner<>(Words.SMALLEST, Words.LARGEST, last.size());
        size.setEditable(true);
        size.setPrefWidth(84);
        size.setAccessibleText("Size, in pixels");
        bold.setSelected(last.bold());
        italic.setSelected(last.italic());
        text.setPrefRowCount(4);
        text.setPrefColumnCount(26);
        text.setAccessibleText("Words");
        // Tab goes on to the next thing, as Ctrl+Tab does in any text area, rather than into the words.
        text.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.TAB && !e.isControlDown()) {
                e.consume();
                text.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB, e.isShiftDown(), true, false, false));
            }
        });
        HBox look = new HBox(6, font, size, new Label("pixels"), bold, italic);
        look.setAlignment(Pos.CENTER_LEFT);
        HBox line = new HBox(6, new Label("Outline"), outline, new Label("pixels"), outlineColour);
        line.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(look, line, text, new Label("They're in the chosen colour. You can drag them into place."));
        font.setOnAction(e -> look());
        bold.setOnAction(e -> look());
        italic.setOnAction(e -> look());
        text.textProperty().addListener((o, was, now) -> soon.playFromStart());
        size.valueProperty().addListener((o, was, now) -> soon.playFromStart());
        outline.valueProperty().addListener((o, was, now) -> soon.playFromStart());
        outlineColour.valueProperty().addListener((o, was, now) -> soon.playFromStart());
        look();
        soon.stop();
    }

    void stop() {
        soon.stop();
    }

    /** The words are typed in the font they'll have, at a size that's easy to read. */
    private void look() {
        text.setFont(Font.font(font.getValue(), bold.isSelected() ? FontWeight.BOLD : FontWeight.NORMAL,
                italic.isSelected() ? FontPosture.ITALIC : FontPosture.REGULAR, 18));
        soon.playFromStart();
    }

    /** Takes what's typed in the boxes, even if they haven't been left yet. */
    Words finish() {
        size.commitValue();
        outline.commitValue();
        stop();
        return words();
    }

    Words words() {
        return new Words(text.getText(), font.getValue(), size.getValue(), bold.isSelected(), italic.isSelected(),
                outline.getValue(), FxPaintView.rgb(outlineColour.getValue()));
    }
}

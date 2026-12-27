package com.dframework.dpaint.fx;

import com.dframework.dpaint.Words;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;

/** Words to put on the picture, and how they look. */
final class FxWordsForm extends VBox {

    final TextArea text = new TextArea();
    final ComboBox<String> font = new ComboBox<>();
    final Spinner<Integer> size;
    final CheckBox bold = new CheckBox("Bold");
    final CheckBox italic = new CheckBox("Italic");

    FxWordsForm(Words last) {
        super(8);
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
        getChildren().addAll(look, text, new Label("They're in the chosen colour. You can drag them into place."));
        font.setOnAction(e -> look());
        bold.setOnAction(e -> look());
        italic.setOnAction(e -> look());
        look();
    }

    /** The words are typed in the font they'll have, at a size that's easy to read. */
    private void look() {
        text.setFont(Font.font(font.getValue(), bold.isSelected() ? FontWeight.BOLD : FontWeight.NORMAL,
                italic.isSelected() ? FontPosture.ITALIC : FontPosture.REGULAR, 18));
    }

    Words words() {
        size.commitValue();
        return new Words(text.getText(), font.getValue(), size.getValue(), bold.isSelected(), italic.isSelected());
    }
}

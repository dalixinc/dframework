package com.dframework.time.fx;

import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.geometry.Orientation;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.time.Lesson;
import com.dframework.time.SnippetRunner;
import com.dframework.time.TimeReport;

/**
 * One example: its heading, Run, Reset and Whole file, the code, and what it
 * printed below. Red for the old way, green for the new, as in Swing.
 */
final class SnippetPane extends BorderPane {

    private static final KeyCombination RUN = new KeyCodeCombination(KeyCode.ENTER, KeyCombination.SHORTCUT_DOWN);

    private final Label heading = new Label();
    private final CodeView code = new CodeView();
    private final TextFlow output = new TextFlow();
    private final ScrollPane outputScroll = new ScrollPane(output);
    private final Button run = new Button("Run");
    private final Button reset = new Button("Reset");
    private final Button wholeFile = new Button("Whole file…");
    private final SplitPane split = new SplitPane(code, outputScroll);
    private double fontSize = 13;

    SnippetPane(boolean before, Runnable onRun, Runnable onReset, Runnable onWholeFile) {
        getStyleClass().addAll("d-example", before ? "d-pitfall" : "d-fix");
        heading.getStyleClass().add("d-example-heading");
        heading.setMinWidth(0);

        run.setTooltip(new Tooltip("Compile and run this code (Ctrl+Enter)"));
        reset.setTooltip(new Tooltip("Put back the original code"));
        wholeFile.setTooltip(new Tooltip("Show the whole source file that is compiled"));
        run.setOnAction(e -> onRun.run());
        reset.setOnAction(e -> onReset.run());
        wholeFile.setOnAction(e -> onWholeFile.run());
        reset.setVisible(false);
        reset.setManaged(false);
        for (Button b : List.of(reset, wholeFile)) {
            b.getStyleClass().add("flat");   // AtlantaFX's borderless button; plain elsewhere
        }
        code.editor().setOnKeyPressed(e -> {
            if (RUN.match(e)) {
                onRun.run();
                e.consume();
            }
        });

        HBox buttons = new HBox(4, wholeFile, reset, run);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        for (Region r : List.of(run, reset, wholeFile)) {
            r.setMinWidth(Region.USE_PREF_SIZE);
        }
        HBox top = new HBox(8, heading, buttons);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(heading, Priority.ALWAYS);
        heading.setMaxWidth(Double.MAX_VALUE);
        BorderPane.setMargin(top, new Insets(0, 0, 4, 0));

        output.getStyleClass().add("d-output");
        outputScroll.setFitToWidth(true);
        outputScroll.getStyleClass().addAll("text-input", "d-code-reader");
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.55);
        setTop(top);
        setCenter(split);
    }

    void show(Lesson.Snippet snippet, String currentCode) {
        heading.setText(snippet.heading());
        code.setCode(currentCode);
        clearOutput();
    }

    String code() {
        return code.getCode();
    }

    void setCode(String text) {
        code.setCode(text);
    }

    CodeView codeView() {
        return code;
    }

    void setRunning(boolean running) {
        run.setDisable(running);
        run.setText(running ? "Running…" : "Run");
    }

    void setEdited(boolean edited) {
        reset.setVisible(edited);
        reset.setManaged(edited);
    }

    boolean isEdited() {
        return reset.isVisible();
    }

    void setRunEnabled(boolean enabled) {
        run.setDisable(!enabled);
    }

    boolean isRunEnabled() {
        return !run.isDisabled();
    }

    /** The monospaced size of the code and output, for presenting. */
    void setCodeFontSize(double size) {
        fontSize = size;
        code.setFontSize(size);
        for (javafx.scene.Node n : output.getChildren()) {
            Text t = (Text) n;
            t.setFont(Font.font("monospace", Boolean.TRUE.equals(t.getUserData()) ? FontWeight.BOLD
                    : FontWeight.NORMAL, size));
        }
    }

    void clearOutput() {
        output.getChildren().clear();
        split.setDividerPositions(0.55);
    }

    /** What the output shows, as plain text, for tests. */
    String outputText() {
        StringBuilder text = new StringBuilder();
        output.getChildren().forEach(n -> text.append(((Text) n).getText()));
        return text.toString();
    }

    /** Shows a result: output, then warnings and errors, then timings, each in its own style. */
    void showResult(SnippetRunner.Result result) {
        boolean dark = FxThemeManager.current().map(FxTheme::isDark).orElse(false);
        Color plain = dark ? Color.web("#D4D4D4") : Color.web("#1F2328");
        Color warn = dark ? Color.web("#E5B567") : Color.web("#9A6700");
        Color error = dark ? Color.web("#FF7B72") : Color.web("#CF222E");
        Color dim = dark ? Color.web("#8B949E") : Color.web("#6E7781");
        List<Text> pieces = new ArrayList<>();
        for (String line : result.output()) {
            pieces.add(piece(line + "\n", plain, false));
        }
        for (String w : result.warnings()) {
            pieces.add(piece("compiler warning, " + w + "\n", warn, false));
        }
        for (String e : result.errors()) {
            pieces.add(piece(TimeReport.errorLabel(result.status()) + e + "\n", error, true));
        }
        pieces.add(piece(TimeReport.timing(result), dim, false));
        output.getChildren().setAll(pieces);
        outputScroll.setVvalue(0);
        fitOutput(result.output().size() + result.warnings().size() + result.errors().size() + 1);
    }

    /** Moves the divider so the output shows in full, giving it at most 60% of the space. */
    private void fitOutput(int lines) {
        double total = split.getHeight();
        if (total <= 0) {
            return;
        }
        double needed = lines * fontSize * 1.35 + 20;
        double share = Math.max(0.45, Math.min(needed / total, 0.6));
        split.setDividerPositions(1 - share);
    }

    private Text piece(String text, Color colour, boolean bold) {
        Text t = new Text(text);
        t.setFill(colour);
        t.setFont(Font.font("monospace", bold ? FontWeight.BOLD : FontWeight.NORMAL, fontSize));
        t.setUserData(bold);   // so a new size keeps it bold
        return t;
    }
}

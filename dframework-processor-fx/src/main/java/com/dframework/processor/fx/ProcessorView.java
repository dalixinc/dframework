package com.dframework.processor.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.processor.Processor;
import com.dframework.processor.ProcessorBackground;
import com.dframework.processor.ProcessorDrawings;
import com.dframework.processor.ProcessorPlace;
import com.dframework.processor.ProcessorText;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;

/**
 * How a Processor Works' screen, for JavaFX: the same as Swing's. At the top the choices: the whole program, or one
 * instruction; in the middle the processor and memory, with the stage shown lit; under it what just happened, all
 * on one screen with no scrolling. Each choice keeps its step, so moving between them never loses the place.
 */
final class ProcessorView extends BorderPane {

    private final ProcessorPlace place = new ProcessorPlace();
    private final List<ToggleButton> choiceButtons = new ArrayList<>();
    private final ToggleGroup group = new ToggleGroup();
    private final FxDrawing picture;
    private final Label heading = new Label();
    private final Label says = new Label();
    private final Button back = new Button(ProcessorText.BACK);
    private final Button next = new Button(ProcessorText.NEXT);
    private final Button startAgain = new Button(ProcessorText.START_AGAIN);
    private final Button howItWorks = new Button(ProcessorBackground.BUTTON);
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::redraw);
    /** How many words the picture last had to cut short or leave out. */
    private int cutShort;
    private BackgroundWindow background;

    ProcessorView() {
        setPadding(new Insets(10, 12, 10, 12));

        Label intro = new Label(ProcessorText.INTRO);
        intro.setWrapText(true);

        Label choicesLabel = new Label(ProcessorText.CHOICES_LABEL + ":");
        choicesLabel.setMinWidth(Region.USE_PREF_SIZE);
        FlowPane choices = new FlowPane(6, 4, choicesLabel);
        choices.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < place.choices().size(); i++) {
            int index = i;
            Processor.Choice choice = place.choices().get(i);
            ToggleButton button = new ToggleButton(ProcessorText.choiceButton(choice));
            button.setToggleGroup(group);
            button.setMinWidth(Region.USE_PREF_SIZE);
            button.setTooltip(new Tooltip(choice.help() + ". " + ProcessorText.CHOICES_HELP));
            button.setOnAction(e -> choose(index));
            choiceButtons.add(button);
            choices.getChildren().add(button);
        }
        HBox.setHgrow(choices, Priority.ALWAYS);
        howItWorks.setMinWidth(Region.USE_PREF_SIZE);
        howItWorks.setTooltip(new Tooltip(ProcessorBackground.TITLE + ", and where you are"));
        HBox choicesRow = new HBox(8, choices, howItWorks);
        choicesRow.setAlignment(Pos.CENTER_LEFT);

        picture = new FxDrawing((pen, w, h) -> cutShort = ProcessorDrawings.picture(pen, w, h, place.step()));

        heading.setStyle("-fx-font-weight: bold;");
        heading.setWrapText(true);
        heading.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(heading, Priority.ALWAYS);
        for (Button button : new Button[] {back, next, startAgain}) {
            button.setMinWidth(Region.USE_PREF_SIZE);
        }
        startAgain.setTooltip(new Tooltip(ProcessorText.START_AGAIN_HELP));
        // Above the picture, so Back and Next stay where they are, however long a step's words.
        HBox headingRow = new HBox(6, heading, back, next, startAgain);
        headingRow.setAlignment(Pos.CENTER_LEFT);

        VBox top = new VBox(6, intro, choicesRow, headingRow);
        top.setPadding(new Insets(0, 0, 8, 0));

        says.setWrapText(true);
        VBox bottom = new VBox(4, says);
        bottom.setPadding(new Insets(8, 0, 0, 0));
        // As tall as the longest step's words at this width, so the picture keeps its size. Measured with the label
        // itself, in the font its style gives it, so it's right whatever the system's fonts; again when the width or
        // the font changes.
        Runnable fit = () -> bottom.setMinHeight(room(bottom.getWidth() - bottom.getInsets().getLeft()
                - bottom.getInsets().getRight()) + bottom.getInsets().getTop() + bottom.getInsets().getBottom());
        bottom.widthProperty().addListener((o, was, now) -> fit.run());
        says.fontProperty().addListener((o, was, now) -> fit.run());

        setTop(top);
        setCenter(picture);
        setBottom(bottom);

        back.setOnAction(e -> back());
        next.setOnAction(e -> next());
        startAgain.setOnAction(e -> startAgain());
        howItWorks.setOnAction(e -> showBackground());
        FxThemeManager.addThemeListener(themeListener);
        show(0);
    }

    /**
     * The height the longest step's words take at {@code width}: each step's put in the label in turn and its own
     * preferred height taken, then the step shown put back.
     */
    private double room(double width) {
        if (width <= 0) {
            return 0;
        }
        String saying = says.getText();
        double most = 0;
        for (Processor.Choice choice : place.choices()) {
            for (Processor.Step step : choice.steps()) {
                says.setText(step.says());
                most = Math.max(most, says.prefHeight(width));
            }
        }
        says.setText(saying);
        return Math.ceil(most) + 1;
    }

    private void redraw() {
        picture.draw();
    }

    /** Shows choice {@code index}, at the step it was left at. */
    void choose(int index) {
        place.choose(index);
        show(index);
    }

    void next() {
        place.next();
        showStep();
    }

    void back() {
        place.back();
        showStep();
    }

    void startAgain() {
        place.startAgain();
        showStep();
    }

    private void show(int index) {
        group.selectToggle(choiceButtons.get(index));
        showStep();
    }

    private void showStep() {
        heading.setText(ProcessorText.stepHeading(place));
        says.setText(place.step().says());
        back.setDisable(!place.hasBack());
        next.setDisable(!place.hasNext());
        startAgain.setDisable(!place.hasBack());
        picture.setAccessibleText(ProcessorText.pictureLabel(place));
        if (background != null && background.isShowing()) {
            background.show(ProcessorBackground.sections(place));
        }
        redraw();
    }

    /** Opens How it works, or brings it to the front, for where the user is. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(getScene() == null ? null : getScene().getWindow(),
                    ProcessorBackground.TITLE);
        }
        background.show(ProcessorBackground.sections(place));
        background.open();
    }

    void dispose() {
        FxThemeManager.removeThemeListener(themeListener);
        if (background != null) {
            background.close();
            background = null;
        }
    }

    BackgroundWindow background() {
        return background;
    }

    ProcessorPlace place() {
        return place;
    }

    List<ToggleButton> choiceButtons() {
        return choiceButtons;
    }

    Button backButton() {
        return back;
    }

    Button nextButton() {
        return next;
    }

    Button startAgainButton() {
        return startAgain;
    }

    Button howItWorksButton() {
        return howItWorks;
    }

    FxDrawing picture() {
        return picture;
    }

    String headingText() {
        return heading.getText();
    }

    String saysText() {
        return says.getText();
    }

    /** How many words the picture last had to cut short or leave out: 0 when everything fitted. */
    int cutShort() {
        return cutShort;
    }
}

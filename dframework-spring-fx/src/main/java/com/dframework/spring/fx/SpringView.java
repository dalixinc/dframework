package com.dframework.spring.fx;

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
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;
import com.dframework.spring.SpringBackground;
import com.dframework.spring.SpringDrawings;
import com.dframework.spring.SpringPlace;
import com.dframework.spring.SpringText;
import com.dframework.spring.SpringTour;

/**
 * Spring and Spring Boot's screen, for JavaFX: the same as Swing's. At the top the four parts; in the middle the
 * part's picture; under it the step, what it says and its line of code, with Back, Next and Start again, all on one
 * screen with no scrolling. Each part keeps its step, so moving between parts never loses the place in the picture.
 */
final class SpringView extends BorderPane {

    private final SpringPlace place = new SpringPlace();
    private final List<ToggleButton> partButtons = new ArrayList<>();
    private final ToggleGroup group = new ToggleGroup();
    private final Label summary = new Label();
    private final FxDrawing picture;
    private final Label heading = new Label();
    private final Label says = new Label();
    private final Label code = new Label();
    private final Button back = new Button(SpringText.BACK);
    private final Button next = new Button(SpringText.NEXT);
    private final Button startAgain = new Button(SpringText.START_AGAIN);
    private final Button howItWorks = new Button(SpringBackground.BUTTON);
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::redraw);
    /** How many words the picture last had to cut short or leave out. */
    private int cutShort;
    private BackgroundWindow background;

    SpringView() {
        setPadding(new Insets(10, 12, 10, 12));

        Label intro = new Label(SpringText.INTRO);
        intro.setWrapText(true);

        Label partsLabel = new Label(SpringText.PARTS_LABEL + ":");
        partsLabel.setMinWidth(Region.USE_PREF_SIZE);
        HBox parts = new HBox(6, partsLabel);
        parts.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < place.parts().size(); i++) {
            int index = i;
            ToggleButton button = new ToggleButton(SpringText.partButton(i, place.parts().get(i)));
            button.setToggleGroup(group);
            button.setMinWidth(Region.USE_PREF_SIZE);
            button.setTooltip(new Tooltip(SpringText.PARTS_HELP));
            button.setOnAction(e -> choose(index));
            partButtons.add(button);
            parts.getChildren().add(button);
        }
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        howItWorks.setMinWidth(Region.USE_PREF_SIZE);
        howItWorks.setTooltip(new Tooltip(SpringBackground.TITLE + ", and where you are"));
        parts.getChildren().addAll(gap, howItWorks);

        summary.setWrapText(true);
        summary.setOpacity(0.7);

        picture = new FxDrawing((pen, w, h) -> cutShort = SpringDrawings.picture(pen, w, h, place.part(), place.step()));

        heading.setStyle("-fx-font-weight: bold;");
        heading.setWrapText(true);
        heading.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(heading, Priority.ALWAYS);
        for (Button button : new Button[] {back, next, startAgain}) {
            button.setMinWidth(Region.USE_PREF_SIZE);
        }
        startAgain.setTooltip(new Tooltip(SpringText.START_AGAIN_HELP));
        // Above the picture, so Back and Next stay where they are, however long a step's words.
        HBox headingRow = new HBox(6, heading, back, next, startAgain);
        headingRow.setAlignment(Pos.CENTER_LEFT);

        VBox top = new VBox(6, intro, parts, summary, headingRow);
        top.setPadding(new Insets(0, 0, 8, 0));

        says.setWrapText(true);
        code.setWrapText(true);
        code.setStyle("-fx-font-family: monospace;");
        code.setOpacity(0.8);

        VBox bottom = new VBox(4, says, code);
        bottom.setPadding(new Insets(8, 0, 0, 0));
        // As tall as the longest step's words and code at this width, so the picture keeps its size.
        // Measured with the labels themselves, in the fonts their style gives them, so it's right whatever the
        // system's fonts; again when the width or a font changes.
        Runnable fit = () -> bottom.setMinHeight(room(bottom.getWidth() - bottom.getInsets().getLeft()
                - bottom.getInsets().getRight()) + bottom.getInsets().getTop() + bottom.getInsets().getBottom());
        bottom.widthProperty().addListener((o, was, now) -> fit.run());
        says.fontProperty().addListener((o, was, now) -> fit.run());
        code.fontProperty().addListener((o, was, now) -> fit.run());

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
     * The height the longest step's words and code take at {@code width}, with the gap between them: each step's put
     * in the labels in turn and their own preferred heights taken, then the step shown put back.
     */
    private double room(double width) {
        if (width <= 0) {
            return 0;
        }
        String saying = says.getText();
        String coding = code.getText();
        double most = 0;
        for (SpringTour.Part part : place.parts()) {
            for (SpringTour.Step step : part.steps()) {
                says.setText(step.text());
                code.setText(codeLine(step));
                most = Math.max(most, says.prefHeight(width) + code.prefHeight(width));
            }
        }
        says.setText(saying);
        code.setText(coding);
        return Math.ceil(most) + 4 + 1;
    }

    /** The step's line of code as shown, or a space, so a step without one keeps its line. */
    private static String codeLine(SpringTour.Step step) {
        return step.code().map(c -> SpringText.IN_CODE + ": " + c).orElse(" ");
    }

    private void redraw() {
        picture.draw();
    }

    /** Shows part {@code index}, at the step it was left at. */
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
        group.selectToggle(partButtons.get(index));
        summary.setText(place.part().summary());
        showStep();
    }

    private void showStep() {
        SpringTour.Step step = place.step();
        heading.setText(SpringText.stepHeading(place));
        says.setText(step.text());
        code.setText(codeLine(step));
        back.setDisable(!place.hasBack());
        next.setDisable(!place.hasNext());
        startAgain.setDisable(!place.hasBack());
        picture.setAccessibleText(SpringText.pictureLabel(place));
        if (background != null && background.isShowing()) {
            background.show(SpringBackground.sections(place));
        }
        redraw();
    }

    /** Opens How it works, or brings it to the front, for where the user is. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(getScene() == null ? null : getScene().getWindow(), SpringBackground.TITLE);
        }
        background.show(SpringBackground.sections(place));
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

    SpringPlace place() {
        return place;
    }

    List<ToggleButton> partButtons() {
        return partButtons;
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

    String codeText() {
        return code.getText();
    }

    /** How many words the picture last had to cut short or leave out: 0 when everything fitted. */
    int cutShort() {
        return cutShort;
    }
}

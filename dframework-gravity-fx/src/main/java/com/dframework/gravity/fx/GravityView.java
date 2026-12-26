package com.dframework.gravity.fx;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import com.dframework.fx.field.DTextField;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.gravity.Body;
import com.dframework.gravity.GravityBackground;
import com.dframework.gravity.GravityDrawings;
import com.dframework.gravity.GravityPlace;
import com.dframework.gravity.GravityPlace.Part;
import com.dframework.gravity.GravityRayInput;
import com.dframework.gravity.GravityText;
import com.dframework.gravity.Lift;
import com.dframework.orbits.OrbitHeightInput;
import com.dframework.orbits.OrbitText;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;

/**
 * General Relativity's screen, for JavaFX: the same as Swing's. At the top the four parts and How it works; under
 * them the part's own choice, its numbers in bold and what it shows; then its two pictures side by side, and its
 * note or formula at the foot, all on one screen with no scrolling. Each part keeps its choice, and the room for the
 * words is the same in every part, so the pictures keep their size moving between them.
 */
final class GravityView extends BorderPane {

    /** The starlight slider moves in hundredths of a Sun radius. */
    static final double CLOSEST_STEP = 0.01;

    /** The clock's slider moves in steps of 100 kilometres. */
    static final double HEIGHT_STEP = 100_000;

    /** How far the clock's slider goes: 40,000 kilometres, past satellite navigation's satellites. */
    static final double HEIGHT_SLIDER_MOST = 40_000_000;

    private static final String ERROR_STYLE = "-fx-text-fill: #D9534F;";

    private final GravityPlace place = new GravityPlace();
    private final Map<Part, ToggleButton> partButtons = new EnumMap<>(Part.class);
    private final Map<Part, Node> controls = new EnumMap<>(Part.class);
    private final ToggleButton onEarth = new ToggleButton(GravityText.ON_EARTH);
    private final ToggleButton inRocket = new ToggleButton(GravityText.IN_ROCKET);
    private final ComboBox<Body> body = new ComboBox<>();
    private final DTextField closestField = new DTextField("1");
    private final Slider closestSlider = new Slider();
    private final Button toEdge = new Button(GravityText.TO_EDGE);
    private final DTextField heightField = new DTextField("20,200");
    private final Slider heightSlider = new Slider();
    private final Button toSatnav = new Button(GravityText.TO_SATNAV);
    private final Button howItWorks = new Button(GravityBackground.BUTTON);
    private final Label numbers = new Label();
    private final Label explain = new Label();
    private final Label note = new Label();
    private final FxDrawing left;
    private final FxDrawing right;
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::redraw);
    private BackgroundWindow background;

    /** Why what's typed in the part shown isn't a distance or a height, or empty while it is. */
    private String problem = "";
    private boolean updating;

    GravityView() {
        setPadding(new Insets(10, 12, 10, 12));

        Label intro = new Label(GravityText.INTRO);
        intro.setWrapText(true);

        FlowPane parts = new FlowPane(6, 4);
        parts.setAlignment(Pos.CENTER_LEFT);
        Label partsLabel = new Label(GravityText.PARTS_LABEL + ":");
        partsLabel.setMinWidth(Label.USE_PREF_SIZE);
        parts.getChildren().add(partsLabel);
        ToggleGroup partGroup = new ToggleGroup();
        for (Part part : Part.values()) {
            ToggleButton button = new ToggleButton(GravityText.partButton(part));
            button.setToggleGroup(partGroup);
            button.setMinWidth(Button.USE_PREF_SIZE);
            button.setTooltip(new Tooltip(GravityText.partTitle(part) + ". " + GravityText.PARTS_HELP));
            button.setOnAction(e -> choose(part));
            partButtons.put(part, button);
            parts.getChildren().add(button);
        }
        // A part button pressed again stays pressed: one part is always shown.
        partGroup.selectedToggleProperty().addListener((o, was, now) -> {
            if (now == null && was != null) {
                was.setSelected(true);
            }
        });
        howItWorks.setMinWidth(Button.USE_PREF_SIZE);
        howItWorks.setTooltip(new Tooltip(GravityBackground.TITLE + ", with the numbers for the part you're on"));
        HBox.setHgrow(parts, Priority.ALWAYS);
        HBox partsRow = new HBox(8, parts, howItWorks);
        partsRow.setAlignment(Pos.CENTER_LEFT);

        controls.put(Part.EQUIVALENCE, liftControls());
        controls.put(Part.CURVED_SPACETIME, massControls());
        controls.put(Part.LIGHT_BENDING, lightControls());
        controls.put(Part.TIME_DILATION, clockControls());
        // All four in one place, only the part's shown, so the row is as tall as the tallest and nothing moves.
        StackPane controlRow = new StackPane();
        controlRow.setAlignment(Pos.CENTER_LEFT);
        controlRow.getChildren().addAll(controls.values());

        numbers.setStyle("-fx-font-weight: bold; -fx-font-size: 1.1em;");
        numbers.setWrapText(true);
        explain.setWrapText(true);
        VBox words = new VBox(4, numbers, explain);
        // As tall as the longest choice's numbers and words at this width, so the pictures keep their size.
        // Measured with the labels themselves, in the fonts their style gives them; again when the width or a font
        // changes.
        Runnable fitWords = () -> words.setMinHeight(wordsRoom(words.getWidth()) + 4);
        words.widthProperty().addListener((o, was, now) -> fitWords.run());
        numbers.fontProperty().addListener((o, was, now) -> fitWords.run());
        explain.fontProperty().addListener((o, was, now) -> fitWords.run());

        VBox top = new VBox(6, intro, partsRow, controlRow, words);
        top.setPadding(new Insets(0, 0, 8, 0));

        left = new FxDrawing((pen, w, h) -> GravityDrawings.left(pen, w, h, place));
        right = new FxDrawing((pen, w, h) -> GravityDrawings.right(pen, w, h, place));
        GridPane pictures = new GridPane();
        pictures.setHgap(18);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            pictures.getColumnConstraints().add(column);
        }
        RowConstraints row = new RowConstraints();
        row.setPercentHeight(100);
        row.setVgrow(Priority.ALWAYS);
        pictures.getRowConstraints().add(row);
        pictures.add(left, 0, 0);
        pictures.add(right, 1, 0);

        note.setWrapText(true);
        note.setOpacity(0.7);
        VBox foot = new VBox(note);
        foot.setPadding(new Insets(8, 0, 0, 0));
        Runnable fitNote = () -> foot.setMinHeight(noteRoom(foot.getWidth()) + 8);
        foot.widthProperty().addListener((o, was, now) -> fitNote.run());
        note.fontProperty().addListener((o, was, now) -> fitNote.run());

        setTop(top);
        setCenter(pictures);
        setBottom(foot);

        howItWorks.setOnAction(e -> showBackground());
        FxThemeManager.addThemeListener(themeListener);
        fitSliders();
        choose(Part.EQUIVALENCE);
    }

    private Node liftControls() {
        ToggleGroup group = new ToggleGroup();
        onEarth.setToggleGroup(group);
        inRocket.setToggleGroup(group);
        onEarth.setSelected(true);
        group.selectedToggleProperty().addListener((o, was, now) -> {
            if (now == null && was != null) {
                was.setSelected(true);
            }
        });
        onEarth.setOnAction(e -> chooseLift(Lift.ON_EARTH));
        inRocket.setOnAction(e -> chooseLift(Lift.IN_ROCKET));
        HBox row = new HBox(6, label(GravityText.LIFT_LABEL, onEarth), onEarth, inRocket);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private Node massControls() {
        body.getItems().setAll(Body.values());
        body.setValue(place.body());
        body.setAccessibleText(GravityText.MASS_LABEL);
        body.valueProperty().addListener((o, was, now) -> chooseBody(now));
        HBox row = new HBox(6, label(GravityText.MASS_LABEL, body), body);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private Node lightControls() {
        closestField.setValidator(GravityRayInput.validator());
        closestField.setPromptText(GravityText.CLOSEST_PROMPT);
        closestField.setPrefColumnCount(5);
        closestField.setAccessibleText(GravityText.CLOSEST_LABEL);
        closestField.setTooltip(new Tooltip(GravityText.CLOSEST_HELP));
        closestSlider.setMin(GravityPlace.CLOSEST);
        closestSlider.setMax(GravityPlace.FURTHEST);
        closestSlider.setAccessibleText(GravityText.CLOSEST_LABEL);
        closestSlider.setTooltip(new Tooltip(GravityText.CLOSEST_HELP));
        toEdge.setMinWidth(Button.USE_PREF_SIZE);
        toEdge.setTooltip(new Tooltip(GravityText.TO_EDGE_HELP));
        closestField.textProperty().addListener((o, was, now) -> typedClosest());
        closestSlider.valueProperty().addListener((o, was, now) -> draggedClosest());
        toEdge.setOnAction(e -> toSunsEdge());
        return sliderRow(label(GravityText.CLOSEST_LABEL, closestField), closestField, closestSlider, toEdge);
    }

    private Node clockControls() {
        heightField.setValidator(OrbitHeightInput.validator());
        heightField.setPromptText(GravityText.HEIGHT_PROMPT);
        heightField.setPrefColumnCount(7);
        heightField.setAccessibleText(GravityText.HEIGHT_LABEL);
        heightField.setTooltip(new Tooltip(GravityText.HEIGHT_HELP));
        heightSlider.setMin(0);
        heightSlider.setMax(HEIGHT_SLIDER_MOST / HEIGHT_STEP);
        heightSlider.setAccessibleText(GravityText.HEIGHT_LABEL);
        heightSlider.setTooltip(new Tooltip(GravityText.HEIGHT_HELP));
        toSatnav.setMinWidth(Button.USE_PREF_SIZE);
        toSatnav.setTooltip(new Tooltip(GravityText.TO_SATNAV_HELP));
        heightField.textProperty().addListener((o, was, now) -> typedHeight());
        heightSlider.valueProperty().addListener((o, was, now) -> draggedHeight());
        toSatnav.setOnAction(e -> toSatnavHeight());
        return sliderRow(label(GravityText.HEIGHT_LABEL, heightField), heightField, heightSlider, toSatnav);
    }

    private static HBox sliderRow(Label label, DTextField field, Slider slider, Button button) {
        HBox.setHgrow(slider, Priority.ALWAYS);
        slider.setMinWidth(60);
        HBox row = new HBox(8, label, field, slider, button);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Label label(String words, Node field) {
        Label label = new Label(words + ":");
        label.setLabelFor(field);
        label.setMinWidth(Label.USE_PREF_SIZE);
        return label;
    }

    /** The height the longest choice's numbers and words take at {@code width}, measured with the labels themselves. */
    private double wordsRoom(double width) {
        if (width <= 0) {
            return 0;
        }
        String saying = numbers.getText();
        String explaining = explain.getText();
        String style = explain.getStyle();
        explain.setStyle("");
        double most = 0;
        for (GravityPlace each : GravityText.everyChoice()) {
            numbers.setText(GravityText.numbers(each));
            explain.setText(GravityText.explain(each));
            most = Math.max(most, numbers.prefHeight(width) + explain.prefHeight(width));
        }
        numbers.setText(saying);
        explain.setText(explaining);
        explain.setStyle(style);
        return Math.ceil(most) + 1;
    }

    /** The height the longest note takes at {@code width}. */
    private double noteRoom(double width) {
        if (width <= 0) {
            return 0;
        }
        String noting = note.getText();
        double most = 0;
        for (Part part : Part.values()) {
            note.setText(GravityText.note(part));
            most = Math.max(most, note.prefHeight(width));
        }
        note.setText(noting);
        return Math.ceil(most) + 1;
    }

    private void redraw() {
        left.draw();
        right.draw();
    }

    // ---------------------------------------------------------------- moving and choosing

    /** Shows {@code part}, with what was last chosen in it. */
    void choose(Part part) {
        place.choose(part);
        partButtons.get(part).setSelected(true);
        controls.forEach((each, node) -> node.setVisible(each == part));
        problem = switch (part) {
            case LIGHT_BENDING -> GravityRayInput.read(closestField.getText()).problem();
            case TIME_DILATION -> OrbitHeightInput.read(heightField.getText()).problem();
            default -> "";
        };
        refresh();
    }

    /** The next part, or the first after the last. */
    void nextPart() {
        Part[] all = Part.values();
        choose(all[(place.part().ordinal() + 1) % all.length]);
    }

    private void chooseLift(Lift lift) {
        place.lift(lift);
        (lift == Lift.ON_EARTH ? onEarth : inRocket).setSelected(true);
        refresh();
    }

    private void chooseBody(Body chosen) {
        if (chosen != null) {
            place.body(chosen);
            refresh();
        }
    }

    private void typedClosest() {
        if (updating) {
            return;
        }
        GravityRayInput.Result typed = GravityRayInput.read(closestField.getText());
        problem = typed.problem();
        if (typed.isOk()) {
            place.closest(typed.sunRadii().orElseThrow());
            fitSliders();
        }
        refresh();
    }

    private void draggedClosest() {
        if (updating) {
            return;
        }
        double radii = Math.round(closestSlider.getValue() / CLOSEST_STEP) * CLOSEST_STEP;
        radii = Math.max(GravityPlace.CLOSEST, Math.min(GravityPlace.FURTHEST, radii));
        setText(closestField, String.format(Locale.UK, "%.2f", radii));
        place.closest(radii);
        problem = "";
        refresh();
    }

    private void typedHeight() {
        if (updating) {
            return;
        }
        OrbitHeightInput.Result typed = OrbitHeightInput.read(heightField.getText());
        problem = typed.problem();
        if (typed.isOk()) {
            place.height(typed.metres().orElseThrow());
            fitSliders();
        }
        refresh();
    }

    private void draggedHeight() {
        if (updating) {
            return;
        }
        double metres = Math.round(heightSlider.getValue()) * HEIGHT_STEP;
        setText(heightField, OrbitText.kilometres(metres));
        place.height(metres);
        problem = "";
        refresh();
    }

    /** Starlight grazing the Sun's edge, on the light bending part. */
    void toSunsEdge() {
        choose(Part.LIGHT_BENDING);
        place.closest(GravityPlace.CLOSEST);
        setText(closestField, "1");
        problem = "";
        fitSliders();
        refresh();
    }

    /** The higher clock at satellite navigation's height, on the time dilation part. */
    void toSatnavHeight() {
        choose(Part.TIME_DILATION);
        place.height(GravityPlace.SATNAV_HEIGHT);
        setText(heightField, OrbitText.kilometres(GravityPlace.SATNAV_HEIGHT));
        problem = "";
        fitSliders();
        refresh();
    }

    private void fitSliders() {
        updating = true;
        try {
            closestSlider.setValue(place.closest());
            heightSlider.setValue(Math.min(heightSlider.getMax(), Math.round(place.height() / HEIGHT_STEP)));
        } finally {
            updating = false;
        }
    }

    private void setText(DTextField field, String text) {
        updating = true;
        try {
            field.setText(text);
        } finally {
            updating = false;
        }
    }

    private void refresh() {
        numbers.setText(GravityText.numbers(place));
        if (problem.isEmpty()) {
            explain.setStyle("");
            explain.setText(GravityText.explain(place));
        } else {
            explain.setStyle(ERROR_STYLE);
            explain.setText(problem);
        }
        note.setText(GravityText.note(place.part()));
        if (background != null && background.isShowing()) {
            background.show(GravityBackground.sections(place));
        }
        redraw();
    }

    /** Opens How it works, or brings it to the front, for the part shown. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(getScene() == null ? null : getScene().getWindow(),
                    GravityBackground.TITLE);
        }
        background.show(GravityBackground.sections(place));
        background.open();
    }

    /** Closes How it works and stops following the theme, when the screen goes. */
    void dispose() {
        FxThemeManager.removeThemeListener(themeListener);
        if (background != null) {
            background.close();
            background = null;
        }
    }

    // ---------------------------------------------------------------- for the tests

    BackgroundWindow background() {
        return background;
    }

    GravityPlace place() {
        return place;
    }

    Map<Part, ToggleButton> partButtons() {
        return partButtons;
    }

    ToggleButton inRocketButton() {
        return inRocket;
    }

    ComboBox<Body> bodyBox() {
        return body;
    }

    DTextField closestField() {
        return closestField;
    }

    Slider closestSlider() {
        return closestSlider;
    }

    Button toEdgeButton() {
        return toEdge;
    }

    DTextField heightField() {
        return heightField;
    }

    Slider heightSlider() {
        return heightSlider;
    }

    Button toSatnavButton() {
        return toSatnav;
    }

    Button howItWorksButton() {
        return howItWorks;
    }

    List<FxDrawing> drawings() {
        return List.of(left, right);
    }

    List<Region> sentences() {
        return List.of(numbers, explain, note);
    }

    String numbersText() {
        return numbers.getText();
    }

    String explainText() {
        return explain.getText();
    }

    String noteText() {
        return note.getText();
    }

    String problemText() {
        return problem;
    }
}

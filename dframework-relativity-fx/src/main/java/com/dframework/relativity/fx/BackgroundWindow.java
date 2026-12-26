package com.dframework.relativity.fx;

import java.util.List;
import java.util.stream.Collectors;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.relativity.Relativity;
import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

/**
 * The How it works window, for JavaFX: how special relativity works, its equations and the Lorentz factor, ending
 * with the equations at the speed chosen. It doesn't block the screen behind it, so the speed can change while
 * it's open, and its last section follows. It takes the theme of the window it opens from. Escape Velocity uses it
 * too.
 */
public final class BackgroundWindow {

    private final Stage stage = new Stage();
    private final VBox sections = new VBox(4);
    private final ScrollPane scroll = new ScrollPane(sections);
    private final Button close = new Button("Close");

    /** Special Relativity's. */
    BackgroundWindow(Window owner) {
        this(owner, RelativityBackground.TITLE);
    }

    /** A window called {@code title}, over {@code owner}. */
    public BackgroundWindow(Window owner, String title) {
        stage.setTitle(title);
        stage.initModality(Modality.NONE);
        if (owner != null) {
            stage.initOwner(owner);
        }
        sections.setPadding(new Insets(8, 14, 8, 14));
        sections.setFillWidth(true);
        scroll.setFitToWidth(true);
        scroll.setAccessibleText(title);
        close.setOnAction(e -> stage.hide());
        close.setDefaultButton(true);
        close.setCancelButton(true);
        HBox buttons = new HBox(close);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        buttons.setPadding(new Insets(8, 12, 10, 12));
        BorderPane content = new BorderPane(scroll);
        content.setBottom(buttons);
        // Smaller than a 1000 × 640 window, so it opens over the screen without hiding all of it.
        Scene scene = new Scene(content, 620, 520);
        if (owner != null && owner.getScene() != null) {
            scene.getStylesheets().setAll(owner.getScene().getStylesheets());
            if (owner.getScene().getRoot() != null) {
                content.getStyleClass().addAll(owner.getScene().getRoot().getStyleClass());
                content.setStyle(owner.getScene().getRoot().getStyle());
            }
        }
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                stage.hide();
            }
        });
        stage.setScene(scene);
    }

    /** Shows the background, with its last section at {@code at}, keeping the place it was scrolled to. */
    void show(Relativity at) {
        show(RelativityBackground.sections(at));
    }

    /** Shows {@code shown}, keeping the place it was scrolled to. */
    public void show(List<Section> shown) {
        double scrolled = scroll.getVvalue();
        sections.getChildren().setAll(nodes(shown));
        scroll.setVvalue(scrolled);
    }

    public void open() {
        stage.show();
        stage.toFront();
    }

    public boolean isShowing() {
        return stage.isShowing();
    }

    public void hide() {
        stage.hide();
    }

    public void close() {
        stage.close();
    }

    public Stage stage() {
        return stage;
    }

    public Button closeButton() {
        return close;
    }

    /** Every word it shows, a line each. */
    public String text() {
        return sections.getChildren().stream().filter(Label.class::isInstance).map(n -> ((Label) n).getText())
                .collect(Collectors.joining("\n"));
    }

    private static List<Node> nodes(List<Section> sections) {
        List<Node> nodes = new java.util.ArrayList<>();
        for (Section section : sections) {
            Label heading = new Label(section.heading());
            heading.setWrapText(true);
            heading.setStyle("-fx-font-weight: bold; -fx-font-size: 1.3em;");
            VBox.setMargin(heading, new Insets(nodes.isEmpty() ? 0 : 12, 0, 2, 0));
            nodes.add(heading);
            for (Part part : section.parts()) {
                Label label = new Label(switch (part.kind()) {
                    case ITEM -> "•  " + part.text();
                    case EQUATION, PARAGRAPH -> part.text();
                });
                label.setWrapText(true);
                label.setMinHeight(Label.USE_PREF_SIZE);
                switch (part.kind()) {
                    case EQUATION -> {
                        label.setStyle("-fx-font-weight: bold; -fx-font-size: 1.2em;");
                        FxThemeManager.current().map(FxTheme::accent).ifPresent(label::setTextFill);
                        VBox.setMargin(label, new Insets(4, 0, 4, 24));
                    }
                    case ITEM -> VBox.setMargin(label, new Insets(0, 0, 0, 14));
                    case PARAGRAPH -> VBox.setMargin(label, new Insets(2, 0, 2, 0));
                }
                nodes.add(label);
            }
        }
        return nodes;
    }
}

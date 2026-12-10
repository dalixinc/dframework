package com.dframework.time.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.geometry.Pos;

import com.dframework.time.Lesson.Era;

/**
 * The tour's eras as stations on a line: 1996, 1997, 2005, 2014, then GPS.
 * Eras already covered are filled, the current one is highlighted, and
 * clicking a station jumps to it. The JavaFX twin of the Swing timeline.
 */
final class EraTimeline extends Region {

    static final Color ACCENT = Color.web("#3B82F6");
    private static final Color MUTED = Color.gray(0.5, 0.7);
    private static final Era[] ERAS = Era.values();

    /** The line between each pair of stations, stopping at the dots so hollow ones stay hollow. */
    private final List<Line> segments = new ArrayList<>();
    private final List<Station> stations = new ArrayList<>();
    private Era current = Era.DATE;
    private Consumer<Era> onChoose = era -> { };
    private double scale = 1;

    /** One era: its year above a dot, its name below. */
    private final class Station extends VBox {

        final Era era;
        final Label year = new Label();
        final Circle dot = new Circle();
        final Label name = new Label();

        Station(Era era) {
            this.era = era;
            year.setText(era.year());
            year.getStyleClass().add("d-era-year");
            name.setText(era.label());
            name.getStyleClass().add("d-era-label");
            setAlignment(Pos.CENTER);
            setSpacing(3);
            getChildren().addAll(year, dot, name);
            getStyleClass().add("d-era-station");
            Tooltip.install(this, new Tooltip(era.year() + ", " + era.label() + ": " + era.summary()));
            setOnMouseClicked(e -> onChoose.accept(era));
        }
    }

    EraTimeline() {
        getStyleClass().add("d-era-timeline");
        for (int i = 0; i < ERAS.length - 1; i++) {
            Line segment = new Line();
            segments.add(segment);
            getChildren().add(segment);
        }
        for (Era era : ERAS) {
            Station station = new Station(era);
            stations.add(station);
            getChildren().add(station);
        }
        setScale(1);
    }

    void setOnChoose(Consumer<Era> onChoose) {
        this.onChoose = onChoose;
    }

    void setCurrent(Era era) {
        current = era;
        restyle();
        requestLayout();
    }

    Era getCurrent() {
        return current;
    }

    /** Larger for presenting. The text scales with the view's font size. */
    void setScale(double scale) {
        this.scale = scale;
        restyle();
        requestLayout();
    }

    private void restyle() {
        for (int i = 0; i < segments.size(); i++) {
            segments.get(i).setStroke(i < current.ordinal() ? ACCENT : MUTED);
            segments.get(i).setStrokeWidth(2 * scale);
        }
        for (Station s : stations) {
            boolean isCurrent = s.era == current;
            boolean done = s.era.ordinal() <= current.ordinal();
            s.dot.setRadius((isCurrent ? 8 : 6) * scale);
            s.dot.setFill(done ? ACCENT : Color.TRANSPARENT);
            s.dot.setStroke(done ? ACCENT : MUTED);
            s.dot.setStrokeWidth(2 * scale);
            s.getStyleClass().removeAll("d-era-current", "d-era-later");
            if (isCurrent) {
                s.getStyleClass().add("d-era-current");
            } else if (!done) {
                s.getStyleClass().add("d-era-later");
            }
            s.name.setOpacity(isCurrent ? 1 : 0.65);
        }
    }

    private double xOf(int i) {
        double margin = 70 * scale;
        return margin + (getWidth() - 2 * margin) * i / (ERAS.length - 1);
    }

    @Override
    protected double computePrefHeight(double width) {
        double tallest = 0;
        for (Station s : stations) {
            tallest = Math.max(tallest, s.prefHeight(-1));
        }
        return snappedTopInset() + tallest + snappedBottomInset();
    }

    @Override
    protected double computePrefWidth(double height) {
        return 400;
    }

    @Override
    protected double computeMinWidth(double height) {
        return 0;
    }

    @Override
    protected void layoutChildren() {
        double top = snappedTopInset();
        for (int i = 0; i < ERAS.length; i++) {
            Station s = stations.get(i);
            double w = s.prefWidth(-1);
            s.resizeRelocate(xOf(i) - w / 2, top, w, s.prefHeight(-1));
        }
        // Every dot centres on one line: a station's dot sits below its year label.
        Station plain = stations.get(current == ERAS[0] ? 1 : 0);
        double lineY = top + plain.year.prefHeight(-1) + plain.getSpacing() + plain.dot.getRadius();
        for (Station s : stations) {
            s.setTranslateY(plain.dot.getRadius() - s.dot.getRadius());   // the larger current dot stays centred
        }
        for (int i = 0; i < segments.size(); i++) {
            Line segment = segments.get(i);
            double gap = 2 * scale;
            segment.setStartX(xOf(i) + stations.get(i).dot.getRadius() + gap);
            segment.setEndX(xOf(i + 1) - stations.get(i + 1).dot.getRadius() - gap);
            segment.setStartY(lineY);
            segment.setEndY(lineY);
        }
    }

    /** Clicks a station, as the user would, for tests. */
    void choose(Era era) {
        onChoose.accept(era);
    }
}

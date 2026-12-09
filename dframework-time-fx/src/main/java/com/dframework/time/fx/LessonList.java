package com.dframework.time.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;

import com.dframework.time.Lesson;
import com.dframework.time.TimeReport;

/**
 * The lessons, one row each, with the era as a small heading above each
 * era's first lesson. A plain column in a scroll pane rather than a
 * {@code ListView}: there are only a few lessons, and a list view reuses
 * rows and their heights, so rows after an era heading came out too tall.
 */
final class LessonList extends ScrollPane {

    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");

    private final List<Label> rows = new ArrayList<>();
    private final VBox column = new VBox();
    private int selected = -1;

    /**
     * @param onChoose called with a lesson's index when its row is clicked,
     *                 or Up or Down is pressed
     */
    LessonList(List<Lesson> lessons, IntConsumer onChoose) {
        getStyleClass().add("d-lesson-list");
        column.getStyleClass().add("d-lesson-column");
        setContent(column);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        for (int i = 0; i < lessons.size(); i++) {
            Lesson lesson = lessons.get(i);
            if (TimeReport.startsEra(lessons, i)) {
                Label era = new Label(lesson.era().year() + "  " + lesson.era().label());
                era.getStyleClass().add("d-era-heading");
                column.getChildren().add(era);
            }
            Label row = new Label((i + 1) + ". " + lesson.title());
            row.getStyleClass().add("d-lesson-row");
            row.setMaxWidth(Double.MAX_VALUE);
            row.setMinWidth(0);
            row.setAccessibleRole(AccessibleRole.LIST_ITEM);
            Tooltip tip = new Tooltip(TimeReport.title(i, lesson) + "\n\n" + lesson.story());
            tip.setWrapText(true);
            tip.setMaxWidth(420);
            row.setTooltip(tip);
            int index = i;
            row.setOnMouseClicked(e -> {
                requestFocus();
                onChoose.accept(index);
            });
            rows.add(row);
            column.getChildren().add(row);
        }
        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN && selected < rows.size() - 1) {
                onChoose.accept(selected + 1);
                e.consume();
            } else if (e.getCode() == KeyCode.UP && selected > 0) {
                onChoose.accept(selected - 1);
                e.consume();
            }
        });
    }

    /** Marks lesson {@code index} as the one showing, and scrolls it into view. */
    void select(int index) {
        if (selected >= 0) {
            rows.get(selected).pseudoClassStateChanged(SELECTED, false);
        }
        selected = index;
        rows.get(index).pseudoClassStateChanged(SELECTED, true);
        scrollIntoView(index);
    }

    int getSelected() {
        return selected;
    }

    /** Scrolls so lesson {@code index} shows, with its era heading if it has one. */
    void scrollIntoView(int index) {
        applyCss();
        layout();
        double contentHeight = column.getHeight();
        double viewport = getViewportBounds().getHeight();
        if (contentHeight <= viewport || viewport <= 0) {
            return;
        }
        Label row = rows.get(index);
        int at = column.getChildren().indexOf(row);
        Bounds rowBounds = row.getBoundsInParent();
        double top = at > 0 && column.getChildren().get(at - 1).getStyleClass().contains("d-era-heading")
                ? column.getChildren().get(at - 1).getBoundsInParent().getMinY() : rowBounds.getMinY();
        double shownTop = getVvalue() * (contentHeight - viewport);
        if (top < shownTop) {
            setVvalue(top / (contentHeight - viewport));
        } else if (rowBounds.getMaxY() > shownTop + viewport) {
            setVvalue((rowBounds.getMaxY() - viewport) / (contentHeight - viewport));
        }
    }

    /** The rows, for tests. */
    List<Label> rows() {
        return List.copyOf(rows);
    }
}

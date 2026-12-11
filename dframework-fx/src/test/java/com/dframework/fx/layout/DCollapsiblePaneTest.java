package com.dframework.fx.layout;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.fx.FxToolkit;

class DCollapsiblePaneTest {

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @Test
    void startsAsAskedAndSaysWhatAClickWillDo() throws Exception {
        onFx(() -> {
            DCollapsiblePane open = new DCollapsiblePane("Under the hood", new Label("commands"));
            assertThat(open.isExpanded()).isTrue();
            assertThat(open.getHeaderTooltip().getText()).isEqualTo("Hide under the hood");
            assertThat(open.getStyleClass()).contains("titled-pane", "d-collapsible-pane");

            DCollapsiblePane closed = new DCollapsiblePane("Sent", new Label("prompt"), false);
            assertThat(closed.isExpanded()).isFalse();
            assertThat(closed.getHeaderTooltip().getText()).isEqualTo("Show sent");
            assertThat(closed.getAccessibleHelp()).isEqualTo("Collapsed");

            closed.setExpanded(true);
            assertThat(closed.getHeaderTooltip().getText()).isEqualTo("Hide sent");
            assertThat(closed.getAccessibleHelp()).isEqualTo("Expanded");
            closed.setText("What was sent");
            assertThat(closed.getHeaderTooltip().getText()).isEqualTo("Hide what was sent");
        });
    }

    @Test
    void firesExpandedChanges() throws Exception {
        onFx(() -> {
            DCollapsiblePane pane = new DCollapsiblePane("Details", new Label("x"));
            List<Boolean> seen = new ArrayList<>();
            pane.expandedProperty().addListener((o, was, now) -> seen.add(now));
            pane.setExpanded(false);
            pane.setExpanded(true);
            assertThat(seen).containsExactly(false, true);
        });
    }

    @Test
    void remembersStateBetweenRuns() throws Exception {
        Preferences node = Preferences.userRoot().node("dframework-test/fx-collapsible-" + System.nanoTime());
        try {
            onFx(() -> {
                DCollapsiblePane pane = new DCollapsiblePane("Details", new Label("x"));
                pane.rememberState(node, "open");
                assertThat(pane.isExpanded()).isTrue();   // nothing saved yet: keeps its own state
                pane.setExpanded(false);

                DCollapsiblePane later = new DCollapsiblePane("Details", new Label("x"));
                later.rememberState(node, "open");
                assertThat(later.isExpanded()).isFalse();
            });
        } finally {
            node.removeNode();
        }
    }

    @Test
    void theTooltipIsOnTheHeaderNotTheContent() throws Exception {
        onFx(() -> {
            Label content = new Label("commands");
            DCollapsiblePane pane = new DCollapsiblePane("Under the hood", content);
            new Scene(new StackPane(pane), 400, 300);
            pane.applyCss();
            pane.layout();
            Node header = pane.getChildrenUnmodifiable().stream()
                    .filter(n -> n.getStyleClass().contains("title")).findFirst().orElseThrow();
            assertThat(header.getProperties().get("javafx.scene.control.Tooltip")).isSameAs(pane.getHeaderTooltip());
            assertThat(pane.getTooltip()).isNull();
            assertThat(content.getProperties().get("javafx.scene.control.Tooltip")).isNull();
        });
    }

    @Test
    void splitBelowCapsTheDetailsAtAThirdAndGivesTheRoomBackWhenClosed() throws Exception {
        onFx(() -> {
            StackPane main = new StackPane(new Label("results"));
            StackPane tall = new StackPane(new Label("lots of commands"));
            tall.setPrefHeight(500);
            DCollapsiblePane details = new DCollapsiblePane("Under the hood", tall);
            SplitPane split = DCollapsiblePane.splitBelow(main, details);
            new Scene(split, 600, 600);
            split.applyCss();
            split.layout();
            Splits.fit(split, details, DCollapsiblePane.DETAILS_SHARE);
            assertThat(split.getDividerPositions()[0]).isCloseTo(2.0 / 3, offset(0.02));

            details.setExpanded(false);
            split.applyCss();
            split.layout();
            Splits.fit(split, details, DCollapsiblePane.DETAILS_SHARE);
            assertThat(split.getDividerPositions()[0]).isGreaterThan(0.9);
        });
    }

    @Test
    void splitBelowNeverSqueezesTheDetailsBelowTheirMinimum() throws Exception {
        onFx(() -> {
            // Like App Manager's "Under the hood" in a tall window: a third isn't enough.
            StackPane main = new StackPane(new Label("results"));
            StackPane needy = new StackPane(new Label("commands, history and the audit-log note"));
            needy.setMinHeight(300);
            needy.setPrefHeight(320);
            DCollapsiblePane details = new DCollapsiblePane("Under the hood", needy);
            SplitPane split = DCollapsiblePane.splitBelow(main, details);
            new Scene(split, 600, 600);
            split.applyCss();
            split.layout();
            Splits.fit(split, details, DCollapsiblePane.DETAILS_SHARE);
            split.layout();

            assertThat(needy.getHeight()).as("the content gets its minimum").isGreaterThanOrEqualTo(300);
            assertThat(split.getDividerPositions()[0]).isLessThan(0.5);

            details.setExpanded(false);
            split.applyCss();
            split.layout();
            Splits.fit(split, details, DCollapsiblePane.DETAILS_SHARE);
            assertThat(split.getDividerPositions()[0]).as("closing still gives the room back").isGreaterThan(0.9);
        });
    }
}

package com.dframework.fx.graph;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.graph.GraphCommit;
import com.dframework.core.graph.GraphCommit.Kind;
import com.dframework.core.graph.GraphCommit.Ref;
import com.dframework.fx.FxToolkit;

class DCommitGraphTest {

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    private static GraphCommit commit(String id, List<Ref> refs, String... parents) {
        return new GraphCommit(id + "0000000000", List.of(parents).stream().map(p -> p + "0000000000").toList(),
                refs, "Subject " + id, "Ann", Instant.parse("2026-12-01T10:00:00Z"));
    }

    /** A feature branch merged into main: m merges f (on the side) into b. */
    private static List<GraphCommit> history() {
        return List.of(
                commit("m", List.of(new Ref("main", Kind.HEAD), new Ref("v2", Kind.TAG)), "b", "f"),
                commit("f", List.of(new Ref("feature", Kind.BRANCH)), "a"),
                commit("b", List.of(), "a"),
                commit("a", List.of()));
    }

    @Test
    void laysOutTheHistoryAndWidensTheGraphColumnForItsLanes() throws Exception {
        onFx(() -> {
            DCommitGraph graph = new DCommitGraph();
            assertThat(graph.graphColumn().getPrefWidth()).as("room for the heading").isEqualTo(60);
            graph.setCommits(history());

            assertThat(graph.getCommits()).hasSize(4);
            assertThat(graph.rows()).hasSize(4);
            assertThat(graph.rows().get(0).lines()).anyMatch(l -> l.from() != l.to());   // the merge bends
            assertThat(graph.rows()).extracting(r -> r.width()).contains(2);
            assertThat(graph.graphColumn().getPrefWidth()).as("two lanes still fit the heading").isEqualTo(60);

            List<GraphCommit> wide = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                wide.add(commit("t" + i, List.of(), "p" + i));   // six branches side by side...
            }
            for (int i = 0; i < 6; i++) {
                wide.add(commit("p" + i, List.of(), "base"));    // ...that only meet at the base
            }
            wide.add(commit("base", List.of()));
            graph.setCommits(wide);
            assertThat(graph.graphColumn().getPrefWidth()).isEqualTo(6 * DCommitGraph.LANE_WIDTH + 12);
            assertThat(graph.getColumns()).noneMatch(TableColumn::isSortable);
        });
    }

    @Test
    void drawsEachRowsLinesAndDotInItsLaneColour() throws Exception {
        onFx(() -> {
            DCommitGraph graph = new DCommitGraph();
            graph.setCommits(history());
            new Scene(graph, 900, 300);
            graph.applyCss();
            graph.layout();

            List<DCommitGraph.Lanes> drawn = graph.lookupAll(".d-graph-lanes").stream()
                    .map(DCommitGraph.Lanes.class::cast).filter(l -> !l.shapes().isEmpty()).toList();
            assertThat(drawn).hasSizeGreaterThanOrEqualTo(4);
            List<Node> top = drawn.stream().filter(l -> l.shapes().stream()
                    .anyMatch(n -> n instanceof Circle c && c.getFill().equals(graph.laneColour(0)))).findFirst()
                    .orElseThrow().shapes();
            assertThat(top).filteredOn(Path.class::isInstance).isNotEmpty();
            assertThat(top).filteredOn(Circle.class::isInstance).hasSize(1);

            graph.setLaneColours(List.of(Color.BLACK));
            assertThat(graph.laneColour(5)).isEqualTo(Color.BLACK);
            assertThatThrownBy(() -> graph.setLaneColours(List.of())).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void showsABadgeForEachRefBeforeTheSubject() throws Exception {
        onFx(() -> {
            DCommitGraph graph = new DCommitGraph();
            graph.setCommits(history());
            new Scene(graph, 900, 300);
            graph.applyCss();
            graph.layout();

            List<String> badges = graph.lookupAll(".d-ref-badge").stream().map(n -> ((Label) n).getText()).toList();
            assertThat(badges).contains("main", "v2", "feature");
            assertThat(graph.lookupAll(".d-ref-head")).allMatch(n -> ((Label) n).getText().equals("main"));
            assertThat(DCommitGraph.badgeClass(Kind.TAG)).isEqualTo("d-ref-tag");
        });
    }

    @Test
    void enterOpensTheSelectedCommit() throws Exception {
        onFx(() -> {
            DCommitGraph graph = new DCommitGraph();
            graph.setCommits(history());
            List<GraphCommit> opened = new ArrayList<>();
            graph.addOpenListener(opened::add);

            graph.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
            assertThat(opened).as("nothing selected").isEmpty();

            graph.getSelectionModel().select(1);
            graph.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
            assertThat(opened).extracting(GraphCommit::subject).containsExactly("Subject f");
            assertThat(graph.getSelectedCommit()).contains(opened.get(0));
        });
    }

    @Test
    void theTooltipGivesTheFullIdAndRefs() {
        String tip = DCommitGraph.tooltip(history().get(0));
        assertThat(tip).startsWith("Subject m\nAnn, ").contains("m0000000000", "main, v2", "Double-click");
    }
}

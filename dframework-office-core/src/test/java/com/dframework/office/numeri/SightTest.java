package com.dframework.office.numeri;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.dframework.office.numeri.Sight.Hit;
import com.dframework.office.numeri.Sight.On;
import org.junit.jupiter.api.Test;

/** Where cells are on a screen, and what's under the pointer. */
class SightTest {

    private static Sight sight(Sheet sheet, double left, double top) {
        return Sight.of(sheet, 2, 800, 600, left, top);
    }

    @Test
    void cellsHeadingsAndEdges() {
        Sight sight = sight(Sheet.empty("a"), 0, 0);
        assertThat(sight.at(5, 5).on()).isEqualTo(On.CORNER);
        assertThat(sight.at(76 + 10, 32 + 10)).isEqualTo(new Hit(On.CELL, 0, 0));
        assertThat(sight.at(76 + 128 + 10, 32 + 30 + 10)).isEqualTo(new Hit(On.CELL, 1, 1));
        assertThat(sight.at(76 + 60, 5)).isEqualTo(new Hit(On.COLUMN, 0, 0));
        assertThat(sight.at(76 + 127, 5)).isEqualTo(new Hit(On.COLUMN_EDGE, 0, 0));
        assertThat(sight.at(76 + 129, 5)).isEqualTo(new Hit(On.COLUMN_EDGE, 0, 0));
        assertThat(sight.at(5, 32 + 29)).isEqualTo(new Hit(On.ROW_EDGE, 0, 0));
        assertThat(sight.nearest(-50, 5000).column()).isZero();
        assertThat(sight.cell(1, 1)).isEqualTo(new Sight.Box(76 + 128, 32 + 30, 128, 30));
        assertThat(sight.cell(500, 1)).isNull();
    }

    @Test
    void whatStaysAndWhatScrolls() {
        Sheet sheet = Sheet.empty("a").frozen(1, 1);
        Sight sight = sight(sheet, 64 * 3, 15 * 10);
        assertThat(sight.panes()).hasSize(4);
        assertThat(sight.at(80, 40)).isEqualTo(new Hit(On.CELL, 0, 0));
        assertThat(sight.at(76 + 128 + 10, 40)).isEqualTo(new Hit(On.CELL, 0, 4));
        assertThat(sight.at(76 + 128 + 10, 32 + 30 + 10)).isEqualTo(new Hit(On.CELL, 11, 4));
        assertThat(sight.cell(5, 5)).as("scrolled past").isNull();
        assertThat(sight.cell(0, 5)).isNotNull();
    }

    @Test
    void showingACellScrollsNoFurtherThanItHasTo() {
        Sight sight = sight(Sheet.empty("a"), 0, 0);
        assertThat(sight.showing(3, 2)).isEqualTo(sight);
        Sight far = sight.showing(1000, 100);
        Sight.Box box = far.cell(1000, 100);
        assertThat(box.x() + box.wide()).isEqualTo(800, within(0.01));
        assertThat(box.y() + box.high()).isEqualTo(600, within(0.01));
        assertThat(far.showing(1000, 100)).isEqualTo(far);
        Sight back = far.showing(5, 5);
        assertThat(back.cell(5, 5)).isEqualTo(new Sight.Box(76, 32, 128, 30));
        Sight end = sight.showing(Area.ROWS - 1, Area.COLUMNS - 1);
        assertThat(end.cell(Area.ROWS - 1, Area.COLUMNS - 1)).isNotNull();
        assertThat(end.longest(true)).isEqualTo(Area.ROWS * 15.0);
    }

    @Test
    void frozenPartsLeaveRoomForTheRest() {
        Sight sight = sight(Sheet.empty("a").frozen(500, 50), 0, 0).showing(700, 70);
        assertThat(sight.cell(700, 70)).isNotNull();
    }

    @Test
    void pointingPutsNamesInAFormula() {
        Pointing pointing = new Pointing();
        assertThat(pointing.start(new Pointing.Text("hello", 5), null, 0, 0)).isNull();
        assertThat(pointing.start(new Pointing.Text("=A1", 3), null, 0, 0)).isNull();
        assertThat(pointing.start(new Pointing.Text("=\"a+", 4), null, 0, 0)).isNull();
        Pointing.Text one = pointing.start(new Pointing.Text("=SUM()", 5), null, 1, 1);
        assertThat(one).isEqualTo(new Pointing.Text("=SUM(B2)", 7));
        assertThat(pointing.drag(4, 2)).isEqualTo(new Pointing.Text("=SUM(B2:C5)", 10));
        assertThat(pointing.start(new Pointing.Text("=SUM(B2:C5)", 10), null, 8, 0)).isEqualTo(new Pointing.Text("=SUM(A9)", 7));
        assertThat(pointing.start(new Pointing.Text("=SUM(A9)", 8), null, 8, 0)).isNull();
    }
}

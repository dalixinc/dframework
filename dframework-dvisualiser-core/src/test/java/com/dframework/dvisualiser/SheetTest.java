package com.dframework.dvisualiser;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The equations, letters and range on the screen. */
class SheetTest {

    private final Sheet sheet = new Sheet();

    @Test
    void anEquationThatCantBeReadSaysSoAndTheOthersAreStillDrawn() {
        Sheet.Line good = sheet.add("y = x^2");
        Sheet.Line bad = sheet.add("y = x +");
        sheet.add("");
        assertThat(sheet.graph().curves()).extracting(Curve::text).containsExactly("y = x^2");
        assertThat(good.problem()).isEmpty();
        assertThat(bad.problem()).contains("missing after +");
        bad.setText("y = x + 1");
        assertThat(sheet.graph().curves()).hasSize(2);
        assertThat(bad.problem()).isEmpty();
    }

    @Test
    void changingALetterChangesEveryEquationThatHasIt() {
        sheet.add("y = mx + c");
        sheet.add("y = c");
        assertThat(sheet.letters()).containsExactly("c", "m");
        assertThat(sheet.letterText("c")).isEqualTo("1");
        sheet.setLetter("c", "4");
        assertThat(sheet.graph().curves().get(1).pieces().get(0).ys()[0]).isEqualTo(4);
        sheet.setLetter("c", "4 +");
        assertThat(sheet.letterProblem("c")).isNotEmpty();
        assertThat(sheet.graph().curves().get(1).pieces().get(0).ys()[0]).as("the last good value").isEqualTo(4);
        sheet.setLetter("c", "-1/2");
        assertThat(sheet.letterProblem("c")).isEmpty();
        assertThat(sheet.graph().curves().get(1).pieces().get(0).ys()[0]).isEqualTo(-0.5);
    }

    @Test
    void hiddenEquationsKeepTheirPlaceTheirColourAndTheirLetters() {
        Sheet.Line first = sheet.add("y = ax");
        Sheet.Line second = sheet.add("y = x");
        first.setShown(false);
        assertThat(sheet.graph().curves()).extracting(Curve::colour).containsExactly(second.colour());
        assertThat(sheet.letters()).containsExactly("a");
        first.setShown(true);
        assertThat(sheet.graph().curves()).hasSize(2);
    }

    @Test
    void eachEquationHasItsOwnColourAndARemovedOnesIsUsedAgain() {
        for (int i = 0; i < Palette.size(); i++) {
            sheet.add("y = x + " + i);
        }
        assertThat(sheet.lines()).extracting(Sheet.Line::colour).doesNotHaveDuplicates();
        Sheet.Line third = sheet.lines().get(2);
        sheet.remove(third);
        assertThat(sheet.lines()).hasSize(Palette.size() - 1).doesNotContain(third);
        assertThat(sheet.add("y = 0").colour()).isEqualTo(third.colour());
        assertThat(sheet.add("y = 0").colour()).isBetween(0, Palette.size() - 1);
    }

    @Test
    void theRangeIsTheOneTypedOrElseChosen() {
        sheet.add("y = x^2");
        Range chosen = sheet.graph().x();
        sheet.x().set("-pi", "2pi");
        assertThat(sheet.graph().x()).isEqualTo(new Range(-Math.PI, 2 * Math.PI));
        for (String[] bad : new String[][] {{"1", ""}, {"5", "2"}, {"3", "3"}, {"a", "2"}, {"0", "10^12"}, {"1", "1+10^-12"}}) {
            sheet.x().set(bad[0], bad[1]);
            assertThat(sheet.x().problem()).as(bad[0] + " to " + bad[1]).isNotEmpty();
            assertThat(sheet.graph().x()).isEqualTo(chosen);
        }
        sheet.x().set("", " ");
        assertThat(sheet.x().problem()).isEmpty();
        assertThat(sheet.graph().x()).isEqualTo(chosen);
    }

    @Test
    void saysWhenThereIsNothingToSeeInTheRange() {
        Sheet.Line line = sheet.add("y = sqrt(x)");
        sheet.x().set("-5", "-1");
        sheet.graph();
        assertThat(line.problem()).contains("no value");
        sheet.x().set("", "");
        sheet.graph();
        assertThat(line.problem()).isEmpty();
    }

    @Test
    void theRangeOfYIsTheOneTypedOrElseChosenAndCutsTheCurvesOff() {
        Sheet.Line cube = sheet.add("y = x^3");
        sheet.x().set("-100", "100");
        Range chosen = sheet.graph().y();
        assertThat(chosen.to()).isGreaterThan(100_000);
        sheet.y().set("-50", "50");
        Graph cut = sheet.graph();
        assertThat(cut.y()).isEqualTo(new Range(-50, 50));
        assertThat(cut.x()).isEqualTo(new Range(-100, 100));
        assertThat(cut.curves().get(0).pieces()).as("still one curve").hasSize(1);
        assertThat(cube.problem()).isEmpty();
        for (String[] bad : new String[][] {{"1", ""}, {"", "1"}, {"5", "2"}, {"3", "3"}, {"b", "2"}}) {
            sheet.y().set(bad[0], bad[1]);
            assertThat(sheet.y().problem()).as(bad[0] + " to " + bad[1]).isNotEmpty();
            assertThat(sheet.graph().y()).isEqualTo(chosen);
        }
        sheet.y().set("2000000", "3000000");
        sheet.graph();
        assertThat(cube.problem()).contains("above or below");
        sheet.y().set("", "");
        assertThat(sheet.graph().y()).isEqualTo(chosen);
        assertThat(cube.problem()).isEmpty();
    }

    @Test
    void anArrowMovesAnEndAndTheFirstPressStartsFromTheGraph() {
        sheet.add("y = x^2");
        sheet.x().press(false, true, sheet.graph().x());
        assertThat(sheet.x().from() + " to " + sheet.x().to()).isEqualTo("-10 to 11");
        sheet.x().set("", "");
        sheet.y().press(true, false, sheet.graph().y());
        assertThat(sheet.y().from() + " to " + sheet.y().to()).isEqualTo("-10 to 110");
        assertThat(sheet.graph().y()).isEqualTo(new Range(-10, 110));

        Range tenths = new Range(0, 1);
        sheet.x().set("0", "1");
        for (int i = 0; i < 3; i++) {
            sheet.x().press(true, true, tenths);
        }
        assertThat(sheet.x().from()).isEqualTo("0.15");
        sheet.x().set("2pi", "20");
        sheet.x().press(true, true, new Range(2 * Math.PI, 20));
        assertThat(sheet.x().from()).as("on to a round number").isEqualTo("7");
        sheet.x().set("1", "words");
        sheet.x().press(false, true, new Range(-10, 10));
        assertThat(sheet.x().to()).as("from the graph's, if it isn't a number").isEqualTo("11");

        sheet.x().set("0", "10");
        for (int i = 0; i < 200; i++) {
            sheet.x().press(false, false, sheet.graph().x());
            assertThat(Double.parseDouble(sheet.x().to())).as("never past the other end").isPositive();
        }
    }

    @Test
    void yHasToBeOnItsOwnOnTheLeft() {
        assertThat(sheet.add("Sy = 200sin(x)").problem()).contains("Write it as y = ", "on its own on the left");
    }

    @Test
    void theAppDeckAndAboutComeWithIt() throws Exception {
        assertThat(DVisualiserInfo.deck(null).items()).extracting(item -> item.plugin())
                .containsExactly(DVisualiserInfo.EQUATIONS_ID, DVisualiserInfo.FOURIER_ID);
        assertThat(DVisualiserInfo.about()).contains("DVisualiser", "Built by Image 7 Synthetics");
        assertThat(DVisualiserInfo.class.getResource(DVisualiserInfo.LOGO)).isNotNull();
    }
}

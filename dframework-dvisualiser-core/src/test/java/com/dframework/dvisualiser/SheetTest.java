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
        sheet.setRange("-pi", "2pi");
        assertThat(sheet.graph().x()).isEqualTo(new Range(-Math.PI, 2 * Math.PI));
        for (String[] bad : new String[][] {{"1", ""}, {"5", "2"}, {"3", "3"}, {"a", "2"}, {"0", "10^12"}, {"1", "1+10^-12"}}) {
            sheet.setRange(bad[0], bad[1]);
            assertThat(sheet.rangeProblem()).as(bad[0] + " to " + bad[1]).isNotEmpty();
            assertThat(sheet.graph().x()).isEqualTo(chosen);
        }
        sheet.setRange("", " ");
        assertThat(sheet.rangeProblem()).isEmpty();
        assertThat(sheet.graph().x()).isEqualTo(chosen);
    }

    @Test
    void saysWhenThereIsNothingToSeeInTheRange() {
        Sheet.Line line = sheet.add("y = sqrt(x)");
        sheet.setRange("-5", "-1");
        sheet.graph();
        assertThat(line.problem()).contains("no value");
        sheet.setRange("", "");
        sheet.graph();
        assertThat(line.problem()).isEmpty();
    }

    @Test
    void theAppDeckAndAboutComeWithIt() throws Exception {
        assertThat(DVisualiserInfo.deck(null).items()).singleElement()
                .satisfies(item -> assertThat(item.plugin()).isEqualTo(DVisualiserInfo.EQUATIONS_ID));
        assertThat(DVisualiserInfo.about()).contains("DVisualiser", "Built by Image 7 Synthetics");
        assertThat(DVisualiserInfo.class.getResource(DVisualiserInfo.LOGO)).isNotNull();
    }
}

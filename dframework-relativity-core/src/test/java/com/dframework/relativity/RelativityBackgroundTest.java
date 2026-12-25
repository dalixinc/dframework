package com.dframework.relativity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.dframework.relativity.RelativityBackground.Kind;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

class RelativityBackgroundTest {

    private static String all(List<Section> sections) {
        return sections.stream()
                .map(s -> s.heading() + "\n" + s.parts().stream().map(Part::text).collect(Collectors.joining("\n")))
                .collect(Collectors.joining("\n"));
    }

    @Test
    void theBackgroundHasItsSectionsThenTheSpeedChosen() {
        List<Section> sections = RelativityBackground.sections(new Relativity(0.8));
        assertThat(sections).extracting(Section::heading).containsExactly("What special relativity says",
                "Why a moving clock runs slow", "The Lorentz factor", "Time slows down", "Length shortens",
                "It works both ways", "Seen in real life", RelativityBackground.AT_YOUR_SPEED);
        assertThat(sections).allSatisfy(section -> assertThat(section.parts()).isNotEmpty());
    }

    @Test
    void theEquationsAreThereAndEveryLetterInThemIsSaidInWords() {
        List<Section> sections = RelativityBackground.sections(new Relativity(0.8));
        Section factor = sections.get(2);
        assertThat(factor.parts()).contains(new Part(Kind.EQUATION, "γ = 1 ÷ √(1 − v² ÷ c²)"));
        assertThat(factor.parts()).filteredOn(p -> p.kind() == Kind.ITEM).extracting(Part::text)
                .anySatisfy(t -> assertThat(t).startsWith("γ, gamma, is the Lorentz factor"))
                .anySatisfy(t -> assertThat(t).startsWith("v is the speed"))
                .anySatisfy(t -> assertThat(t).startsWith("c is the speed of light"));
        assertThat(sections.get(3).parts()).contains(new Part(Kind.EQUATION, "time on the moving clock = time at rest ÷ γ"));
        assertThat(sections.get(4).parts()).contains(new Part(Kind.EQUATION, "length moving = length at rest ÷ γ"));
    }

    @Test
    void theNumbersInTheWordsAreTheEnginesOwn() {
        String text = RelativityBackground.read();
        for (double speed : new double[] {0.1, 0.5, 0.8, 0.99}) {
            assertThat(text).contains(RelativityText.factor(new Relativity(speed).lorentzFactor()) + " at "
                    + RelativityText.fraction(speed));
        }
        assertThat(String.format("%.7f", new Relativity(0.001).lorentzFactor())).isEqualTo("1.0000005");
        assertThat(text).contains("1.0000005");
        assertThat(Math.round(new Relativity(0.998).lorentzFactor())).isEqualTo(16);
        assertThat(text).contains("0.998 of the speed of light their Lorentz factor is about 16");
        assertThat(text).contains("299,792,458 metres a second");
    }

    @Test
    void theEquationsAreWorkedAtTheSpeedChosen() {
        assertThat(RelativityBackground.atYourSpeed(new Relativity(0.8)).parts())
                .filteredOn(p -> p.kind() == Kind.EQUATION).extracting(Part::text)
                .containsExactly("v ÷ c = 0.8", "1 − v² ÷ c² = 1 − 0.8² = 0.36", "√0.36 = 0.6", "γ = 1 ÷ 0.6 = 1.6667");
        assertThat(all(List.of(RelativityBackground.atYourSpeed(new Relativity(0.8)))))
                .contains(RelativityText.length(new Relativity(0.8)), RelativityText.time(new Relativity(0.8)));
        assertThat(RelativityBackground.atYourSpeed(new Relativity(0)).parts()).extracting(Part::text)
                .contains("1 − v² ÷ c² = 1 − 0.0² = 1", "√1 = 1", "γ = 1 ÷ 1 = 1.0000");
        assertThat(RelativityBackground.atYourSpeed(new Relativity(0.999999)).parts()).extracting(Part::text)
                .contains("1 − v² ÷ c² = 1 − 0.999999² = 0.000002", "√0.000002 = 0.001414",
                        "γ = 1 ÷ 0.001414 = 707.11");
    }

    @Test
    void numbersAreWrittenOutToFourFigures() {
        assertThat(RelativityBackground.number(0.36000000000000004)).isEqualTo("0.36");
        assertThat(RelativityBackground.number(0.19)).isEqualTo("0.19");
        assertThat(RelativityBackground.number(0.4358898943540674)).isEqualTo("0.4359");
        assertThat(RelativityBackground.number(1)).isEqualTo("1");
        assertThat(RelativityBackground.number(0)).isEqualTo("0");
    }

    @Test
    void theFileIsReadLineByLine() {
        List<Section> sections = RelativityBackground.parse("# One\nA paragraph.\n\n= a = b\n- an item\n# Two\nMore.\n");
        assertThat(sections).containsExactly(
                new Section("One", List.of(new Part(Kind.PARAGRAPH, "A paragraph."), new Part(Kind.EQUATION, "a = b"),
                        new Part(Kind.ITEM, "an item"))),
                new Section("Two", List.of(new Part(Kind.PARAGRAPH, "More."))));
        assertThatThrownBy(() -> RelativityBackground.parse("No heading first.")).isInstanceOf(IllegalArgumentException.class);
    }
}

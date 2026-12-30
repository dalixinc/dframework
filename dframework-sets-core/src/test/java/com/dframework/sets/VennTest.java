package com.dframework.sets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Every way to colour two rings and three: all 272 of them. */
class VennTest {

    @Test
    void everyColouringHasANameThatMeansExactlyThat() {
        for (int circles = 1; circles <= 3; circles++) {
            Set<String> names = new HashSet<>();
            for (int colours = 0; colours <= Venn.all(circles); colours++) {
                Venn.Name name = Venn.name(colours, circles);
                assertThat(name.colours()).isEqualTo(colours);
                assertThat(meaning(name.text(), circles)).as(name.text()).isEqualTo(colours);
                assertThat(Venn.read(name.text(), circles)).as(name.text()).isEqualTo(colours);
                names.add(name.text());
            }
            assertThat(names).hasSize(1 << (1 << circles));
        }
    }

    /** What a name means, worked out one part at a time from true and false, and not with the bits that made it. */
    private static int meaning(String name, int circles) {
        int colours = 0;
        for (int part = 0; part < 1 << circles; part++) {
            String logic = name.replace(" ", "").replace("∅", "0").replace("U", "1");
            for (int i = 0; i < circles; i++) {
                logic = logic.replace((char) ('A' + i), (part >> i & 1) == 1 ? '1' : '0');
            }
            for (String was = ""; !was.equals(logic); ) {
                was = logic;
                logic = logic.replace("0′", "1").replace("1′", "0").replace("(0)", "0").replace("(1)", "1");
                logic = logic.replaceFirst("(?<![01∩∪∖])1∩1(?!′)", "1").replaceFirst("(?<![01∩∪∖])(0∩[01]|1∩0)(?!′)", "0")
                        .replaceFirst("(?<![01∩∪∖])0∪0(?!′)", "0").replaceFirst("(?<![01∩∪∖])(1∪[01]|0∪1)(?!′)", "1")
                        .replaceFirst("(?<![01∩∪∖])1∖0(?!′)", "1").replaceFirst("(?<![01∩∪∖])(0∖[01]|1∖1)(?!′)", "0");
            }
            assertThat(logic).as(name).isIn("0", "1");
            colours |= Integer.parseInt(logic) << part;
        }
        return colours;
    }

    @Test
    void usesTheNamesThatPeopleKnow() {
        for (String known : new String[] {"∅", "U", "A", "B", "A′", "B′", "A ∩ B", "A ∪ B", "A ∖ B", "B ∖ A", "(A ∪ B)′", "(A ∩ B)′", "(A ∖ B) ∪ (B ∖ A)"}) {
            assertThat(Venn.name(Venn.read(known, 2), 2).text()).isEqualTo(known);
        }
        for (String known : new String[] {"A ∩ B ∩ C", "A ∪ B ∪ C", "(A ∪ B ∪ C)′", "A ∩ (B ∪ C)"}) {
            assertThat(Venn.name(Venn.read(known, 3), 3).text()).isEqualTo(known);
        }
    }

    @Test
    void theRulesInTheLessonHold() {
        for (String[] same : new String[][] {{"(A ∪ B)′", "A′ ∩ B′"}, {"(A ∩ B)′", "A′ ∪ B′"}, {"A ∩ (B ∪ C)", "(A ∩ B) ∪ (A ∩ C)"},
            {"A ∪ (B ∩ C)", "(A ∪ B) ∩ (A ∪ C)"}, {"A ∖ B", "A ∩ B′"}}) {
            assertThat(Venn.read(same[0], 3)).as(same[0]).isEqualTo(Venn.read(same[1], 3));
        }
        assertThat(Venn.read("A ∖ B", 2)).isNotEqualTo(Venn.read("B ∖ A", 2));
    }

    @Test
    void theWordsMeanExactlyWhatIsColoured() {
        for (int circles = 2; circles <= 3; circles++) {
            for (int colours = 0; colours <= Venn.all(circles); colours++) {
                int said = 0;
                for (Venn.Term term : Venn.terms(colours, circles)) {
                    for (int part = 0; part < Venn.parts(circles); part++) {
                        if ((part & term.about()) == term.in()) {
                            said |= 1 << part;
                        }
                    }
                }
                assertThat(said).isEqualTo(colours);
                assertThat(Venn.terms(colours, circles)).hasSizeLessThanOrEqualTo(4);
            }
        }
    }

    @Test
    void refusesWhatItCannotRead() {
        for (String bad : new String[] {"", "A ∪", "(A", "A B", "D", "C", "A)"}) {
            assertThatThrownBy(() -> Venn.read(bad, 2)).as(bad).isInstanceOf(IllegalArgumentException.class);
        }
    }
}

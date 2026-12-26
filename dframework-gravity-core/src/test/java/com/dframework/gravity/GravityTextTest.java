package com.dframework.gravity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.gravity.GravityPlace.Part;
import com.dframework.relativity.RelativityBackground.Kind;
import com.dframework.relativity.RelativityBackground.Section;

/** General Relativity's words: each part's numbers, what's typed, and How it works. */
class GravityTextTest {

    @Test
    void eachPartSaysItsNumbers() {
        GravityPlace place = new GravityPlace();
        assertThat(GravityText.numbers(place))
                .isEqualTo("Let go 1.5 metres above the floor, the ball reaches it after 0.55 seconds, in both.");
        place.choose(Part.CURVED_SPACETIME);
        assertThat(GravityText.numbers(place)).isEqualTo("Earth: 5.972 × 10²⁴ kilograms. At its surface, clocks run "
                + "slow by 0.70 parts in a billion.");
        place.body(Body.SUN);
        assertThat(GravityText.numbers(place)).isEqualTo("The Sun: 1.988 × 10³⁰ kilograms, 333,000 times Earth's "
                + "mass. At its surface, clocks run slow by 2.1 parts in a million.");
        place.body(Body.MOON);
        assertThat(GravityText.numbers(place)).contains("0.0123 of Earth's mass");
        place.choose(Part.LIGHT_BENDING);
        assertThat(GravityText.numbers(place)).isEqualTo("Passing 1 Sun radius from its centre, at the Sun's edge, "
                + "starlight bends by 1.75 seconds of arc.");
        place.closest(2.5);
        assertThat(GravityText.numbers(place)).isEqualTo("Passing 2.50 Sun radii from its centre, starlight bends by "
                + "0.70 seconds of arc.");
        place.choose(Part.TIME_DILATION);
        assertThat(GravityText.numbers(place)).isEqualTo("At 20,200 kilometres up, a clock runs faster than one at "
                + "Earth's surface by 0.53 parts in a billion: 45.7 microseconds a day.");
        place.height(0);
        assertThat(GravityText.numbers(place)).contains("same rate");
        for (Part part : Part.values()) {
            place.choose(part);
            assertThat(GravityText.explain(place)).isNotBlank();
            assertThat(GravityText.note(part)).isNotBlank();
            assertThat(GravityText.partButton(part)).startsWith((part.ordinal() + 1) + ". ");
        }
    }

    @Test
    void theFormulasSayEveryLetterInWords() {
        assertThat(GravityText.CLOCK_NOTE).contains("√(1 − 2 × G × M ÷ (r × c × c))", "G is the gravitational constant",
                "M is Earth's mass", "r is the distance from Earth's centre", "radius plus the height",
                "c is the speed of light");
        assertThat(GravityText.LIGHT_NOTE).contains("4 × G × M ÷ (c × c × b)", "b is how close", "1919");
    }

    @Test
    void readsHowCloseTheLightPasses() {
        assertThat(GravityRayInput.read("1").sunRadii()).contains(1.0);
        assertThat(GravityRayInput.read("2,5").sunRadii()).contains(2.5);
        assertThat(GravityRayInput.read(" 3.25 Sun radii ").sunRadii()).contains(3.25);
        assertThat(GravityRayInput.read("1 sun radius").sunRadii()).contains(1.0);
        assertThat(GravityRayInput.read("").problem()).isEqualTo(GravityText.NO_DISTANCE);
        assertThat(GravityRayInput.read("near").problem())
                .isEqualTo("\"near\" isn't a distance. Type a number of Sun radii, such as 1 or 2.5.");
        assertThat(GravityRayInput.read("0.5").problem()).isEqualTo(GravityText.TOO_CLOSE);
        assertThat(GravityRayInput.read("11").problem()).isEqualTo(GravityText.TOO_FAR);
        assertThat(GravityRayInput.validator().validate("2")).isEmpty();
        assertThat(GravityRayInput.validator().validate("x")).isPresent();
    }

    @Test
    void howItWorksCoversWhatTheBriefAsksAndEndsWhereYouAre() {
        GravityPlace place = new GravityPlace();
        List<Section> sections = GravityBackground.sections(place);
        assertThat(sections).extracting(Section::heading).containsExactly(
                "What general relativity adds to special relativity", "The equivalence principle",
                "Why gravity is curved spacetime", "Why light bends", "Why a clock lower down runs slower",
                "What the tutorial leaves out", "Where you are: the equivalence principle");
        String all = String.join(" ", sections.stream().flatMap(s -> s.parts().stream()).map(p -> p.text()).toList());
        assertThat(all).contains("1.75 seconds of arc", "1919", "20,200 kilometres", "c is the speed of light");

        place.choose(Part.LIGHT_BENDING);
        Section light = GravityBackground.whereYouAre(place);
        assertThat(light.heading()).isEqualTo("Where you are: light bending");
        assertThat(light.parts()).filteredOn(p -> p.kind() == Kind.EQUATION).extracting(p -> p.text())
                .anyMatch(t -> t.endsWith("radians = 1.75 seconds of arc"));

        place.choose(Part.TIME_DILATION);
        Section clocks = GravityBackground.whereYouAre(place);
        assertThat(clocks.parts()).last().satisfies(p -> assertThat(p.text()).contains("45.7 microseconds a day"));
        assertThat(clocks.parts()).anySatisfy(p -> assertThat(p.text()).contains("26,571,000 metres"));

        place.choose(Part.CURVED_SPACETIME);
        place.body(Body.JUPITER);
        assertThat(GravityBackground.whereYouAre(place).parts().get(0).text()).startsWith("Jupiter: ");
    }

    @Test
    void smallNumbersInWords() {
        assertThat(GravityText.parts(6.96e-10)).isEqualTo("0.70 parts in a billion");
        assertThat(GravityText.parts(2.12e-6)).isEqualTo("2.1 parts in a million");
        assertThat(GravityText.parts(2.0e-8)).isEqualTo("20 parts in a billion");
        assertThat(GravityText.microseconds(45.73)).isEqualTo("45.7 microseconds");
        assertThat(GravityText.microseconds(3.214)).isEqualTo("3.21 microseconds");
    }
}

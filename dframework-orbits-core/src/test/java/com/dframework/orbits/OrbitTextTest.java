package com.dframework.orbits;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.escape.Planet;
import com.dframework.relativity.RelativityBackground.Section;

/** The words, the height typed, and How it works. */
class OrbitTextTest {

    @Test
    void namesBothSpeedsForThePlanetAndHeight() {
        Orbit orbit = new Orbit(Planet.EARTH, 400_000, 7_000);
        assertThat(OrbitText.speeds(orbit)).isEqualTo("400 kilometres above Earth: circular orbital speed 7.67, "
                + "escape velocity 10.85 kilometres a second");
        assertThat(OrbitText.speeds(new Orbit(Planet.MOON, 0, 0))).startsWith("At the Moon's surface: ");
    }

    @Test
    void saysWhichPathTheSpeedGives() {
        Orbit at400 = new Orbit(Planet.EARTH, 400_000, 0);
        assertThat(OrbitText.verdict(at400.withSpeed(7_000))).contains("below the circular orbital speed")
                .contains("falls back");
        assertThat(OrbitText.verdict(at400.withSpeed(at400.circularSpeed()))).contains("is the circular orbital speed")
                .contains("circle");
        assertThat(OrbitText.verdict(at400.withSpeed(9_000))).contains("ellipse").contains("comes back");
        assertThat(OrbitText.verdict(at400.withSpeed(at400.escapeVelocity()))).contains("parabola")
                .contains("never comes back");
        assertThat(OrbitText.verdict(at400.withSpeed(12_000))).contains("hyperbola").contains("leaves faster");
        assertThat(OrbitText.verdict(new Orbit(Planet.EARTH, 35_786_000, 2_900))).contains("high enough to miss");
        assertThat(OrbitText.path(at400.withSpeed(7_000))).startsWith("It lands ").contains(" round the planet, ");
        assertThat(OrbitText.path(at400.withSpeed(9_000))).startsWith("Its highest point, on the far side, is ");
        assertThat(OrbitText.path(at400.withSpeed(0))).startsWith("With no sideways speed, it falls straight down");
        assertThat(OrbitText.path(new Orbit(Planet.EARTH, 0, 0))).isEqualTo(
                "With no speed, the rocket doesn't leave the ground.");
        assertThat(OrbitText.kindShort(at400.withSpeed(12_000))).isEqualTo("Hyperbola");
    }

    @Test
    void readsAHeightAsTyped() {
        assertThat(OrbitHeightInput.read("400").metres()).contains(400_000.0);
        assertThat(OrbitHeightInput.read(" 35,786 km").metres()).contains(35_786_000.0);
        assertThat(OrbitHeightInput.read("35 786 kilometres").metres()).contains(35_786_000.0);
        assertThat(OrbitHeightInput.read("0,5").metres()).contains(500.0);
        assertThat(OrbitHeightInput.read("100000").metres()).contains(100_000_000.0);
        assertThat(OrbitHeightInput.read("").problem()).isEqualTo("Type a height, such as 400.");
        assertThat(OrbitHeightInput.read("high").problem()).isEqualTo(
                "\"high\" isn't a height. Type a number of kilometres, such as 400 or 35,786.");
        assertThat(OrbitHeightInput.read("-3").problem()).isEqualTo("A height can't be less than 0.");
        assertThat(OrbitHeightInput.read("100001").problem()).startsWith("The tutorial goes up to 100,000 kilometres.");
        assertThat(OrbitHeightInput.validator().validate("400")).isEmpty();
        assertThat(OrbitHeightInput.validator().validate("x")).isPresent();
        // As the box shows a height, it reads back.
        assertThat(OrbitHeightInput.read(OrbitText.kilometres(35_786_000)).metres()).contains(35_786_000.0);
    }

    @Test
    void howItWorksExplainsAndWorksTheFormulasThrough() {
        List<Section> sections = OrbitBackground.sections(new Orbit(Planet.EARTH, 400_000, 7_000));
        assertThat(sections).extracting(Section::heading).containsExactly("An orbit is falling",
                "What circular orbital speed is", "Why a slower rocket falls back",
                "Why a faster rocket's path is an ellipse",
                "Why escape velocity is about 1.414 times circular orbital speed", "What the tutorial leaves out",
                OrbitBackground.FOR_YOUR_ORBIT);
        String all = sections.toString();
        assertThat(all).contains("circular orbital speed = √(G × M ÷ r)", "√2 × circular orbital speed",
                "G is the gravitational constant", "7.8 kilometres a second", "11.2 kilometres a second",
                "= 7,673 metres a second", "= 10,851 metres a second");
        assertThat(OrbitBackground.forYourOrbit(new Orbit(Planet.MOON, 0, 1_000)).toString())
                .contains("1,737,400 metres");
    }

    @Test
    void everyLetterIsSaidInWords() {
        assertThat(OrbitText.FORMULA).contains("G is the gravitational constant", "M is the planet's mass",
                "r is the distance from the planet's centre", "ignores air resistance", "1.414");
    }
}

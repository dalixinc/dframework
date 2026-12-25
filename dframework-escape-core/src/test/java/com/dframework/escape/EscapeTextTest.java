package com.dframework.escape;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.dframework.relativity.RelativityBackground.Kind;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

class EscapeTextTest {

    @Test
    void readsSpeedsInKilometresASecond() {
        assertThat(EscapeSpeedInput.read("8").metresPerSecond()).contains(8_000.0);
        assertThat(EscapeSpeedInput.read(" 11.2 ").metresPerSecond()).contains(11_200.0);
        assertThat(EscapeSpeedInput.read("11,19").metresPerSecond()).contains(11_190.0);
        assertThat(EscapeSpeedInput.read("2.4 km/s").metresPerSecond()).contains(2_400.0);
        assertThat(EscapeSpeedInput.read("5 kilometres a second").metresPerSecond()).contains(5_000.0);
        assertThat(EscapeSpeedInput.read(".5").metresPerSecond()).contains(500.0);
        assertThat(EscapeSpeedInput.read("0").metresPerSecond()).contains(0.0);
        assertThat(EscapeSpeedInput.read("100").metresPerSecond()).contains(100_000.0);
    }

    @Test
    void saysWhatToTypeInstead() {
        assertThat(EscapeSpeedInput.read("").problem()).isEqualTo("Type a speed, such as 8.");
        assertThat(EscapeSpeedInput.read("fast").problem()).startsWith("\"fast\" isn't a speed.");
        assertThat(EscapeSpeedInput.read("-3").problem()).isEqualTo("A speed can't be less than 0.");
        assertThat(EscapeSpeedInput.read("100.1").problem()).contains("up to 100 kilometres a second");
        assertThat(EscapeSpeedInput.validator().validate("8")).isEmpty();
        assertThat(EscapeSpeedInput.validator().validate("x")).isPresent();
    }

    @Test
    void sentencesInPlainWords() {
        assertThat(EscapeText.escapeVelocity(Planet.EARTH)).isEqualTo("Escape velocity from Earth: 11.19 kilometres a second");
        assertThat(EscapeText.escapeVelocity(Planet.MOON)).isEqualTo("Escape velocity from the Moon: 2.38 kilometres a second");
        assertThat(EscapeText.verdict(new Launch(Planet.EARTH, 8_000)))
                .isEqualTo("8.00 kilometres a second is below escape velocity, so gravity brings the rocket back.");
        assertThat(EscapeText.verdict(new Launch(Planet.EARTH, 20_000))).contains("above escape velocity");
        assertThat(EscapeText.verdict(new Launch(Planet.EARTH, Planet.EARTH.escapeVelocity())))
                .contains("is escape velocity");
        assertThat(EscapeText.path(new Launch(Planet.EARTH, 8_000))).startsWith("It rises 6,670 kilometres").contains("kilometres");
        assertThat(EscapeText.path(new Launch(Planet.EARTH, 0))).contains("doesn't leave the ground");
        assertThat(EscapeText.FORMULA).contains("G is the gravitational constant").contains("M is the planet's mass")
                .contains("r is the distance from the planet's centre").contains("ignores air resistance");
    }

    @Test
    void numbers() {
        assertThat(EscapeText.distance(850)).isEqualTo("850 metres");
        assertThat(EscapeText.distance(1)).isEqualTo("1 metre");
        assertThat(EscapeText.distance(13_245_000)).isEqualTo("13,245 kilometres");
        assertThat(EscapeText.duration(45)).isEqualTo("45 seconds");
        assertThat(EscapeText.duration(1)).isEqualTo("1 second");
        assertThat(EscapeText.duration(720)).isEqualTo("12 minutes");
        assertThat(EscapeText.duration(2 * 3600 + 41 * 60)).isEqualTo("2 hours 41 minutes");
        assertThat(EscapeText.duration(3 * 3600)).isEqualTo("3 hours");
        assertThat(EscapeText.duration(3.4 * 86_400)).isEqualTo("3.4 days");
        assertThat(EscapeText.scientific(5.9722e24)).isEqualTo("5.972 × 10²⁴");
        assertThat(EscapeText.scientific(6.6743e-11)).isEqualTo("6.674 × 10⁻¹¹");
        assertThat(EscapeText.tick(12_000)).isEqualTo("12,000");
        assertThat(EscapeText.tick(2.5)).isEqualTo("2.5");
        assertThat(EscapeText.step(100)).isEqualTo(20);
        assertThat(EscapeText.step(7)).isEqualTo(2);
        assertThat(EscapeText.step(0.4)).isCloseTo(0.1, within(1e-12));
        assertThat(EscapeText.TimeUnit.forSpan(60)).isEqualTo(EscapeText.TimeUnit.SECONDS);
        assertThat(EscapeText.TimeUnit.forSpan(3000)).isEqualTo(EscapeText.TimeUnit.MINUTES);
        assertThat(EscapeText.TimeUnit.forSpan(40_000)).isEqualTo(EscapeText.TimeUnit.HOURS);
    }

    @Test
    void theBackgroundCoversWhatTheBriefAsks() {
        List<Section> sections = EscapeBackground.sections(new Launch(Planet.MOON, 3_000));
        assertThat(sections).extracting(Section::heading).containsExactly("Speed, not engines", "What escape velocity is",
                "Why a slower rocket falls back", "Why it's lower from the Moon", "What the tutorial leaves out",
                EscapeBackground.FOR_YOUR_LAUNCH);
        String all = sections.stream().flatMap(s -> s.parts().stream()).map(Part::text).collect(Collectors.joining("\n"));
        assertThat(all).contains("G is the gravitational constant").contains("M is the planet's mass")
                .contains("r is the distance from the planet's centre").contains("11.2 kilometres a second")
                .contains("Air");
        assertThat(sections.get(1).parts()).extracting(Part::kind).contains(Kind.EQUATION, Kind.ITEM);
    }

    @Test
    void theLastSectionWorksTheFormulaForThePlanetChosen() {
        Section moon = EscapeBackground.forYourLaunch(new Launch(Planet.MOON, 3_000));
        String text = moon.parts().stream().map(Part::text).collect(Collectors.joining("\n"));
        assertThat(text).contains("the Moon").contains("7.342 × 10²²").contains("1,737,400")
                .contains("= 2,375 metres a second").contains("above escape velocity");
        Section earth = EscapeBackground.forYourLaunch(new Launch(Planet.EARTH, 3_000));
        assertThat(earth.parts().get(2).text()).endsWith("= 11,186 metres a second");
    }
}

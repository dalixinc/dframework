package com.dframework.spring;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/** The tour's file: its four parts, what they cover, and the checks on the file. */
class SpringTourTest {

    private static String words(SpringTour.Part part) {
        return part.steps().stream().map(s -> s.title() + " " + s.text() + " " + s.code().orElse(""))
                .collect(Collectors.joining(" ")).toLowerCase(Locale.ROOT);
    }

    @Test
    void hasSpringSpringBootAStreamAndATask() {
        List<SpringTour.Part> parts = SpringTour.parts();
        assertThat(parts).extracting(SpringTour.Part::id).containsExactly("spring", "boot", "stream", "task");
        assertThat(parts).extracting(SpringTour.Part::title)
                .containsExactly("Spring", "Spring Boot", "Data Flow: stream", "Data Flow: task");
        assertThat(parts).extracting(p -> p.steps().size()).containsExactly(10, 8, 10, 8);
    }

    @Test
    void springCoversWhatTheBriefAsks() {
        assertThat(words(SpringTour.part("spring"))).contains("dependency injection", "application context", "bean",
                "@configuration", "spring mvc", "data access", "transaction");
    }

    @Test
    void springBootCoversWhatTheBriefAsks() {
        assertThat(words(SpringTour.part("boot"))).contains("starter", "auto-configuration", "tomcat",
                "application.properties", "actuator", "one jar", "java -jar");
    }

    @Test
    void dataFlowHasAStreamFromSourceToSinkAndATaskThatFinishes() {
        String stream = words(SpringTour.part("stream"));
        assertThat(stream).contains("source", "processor", "sink", "spring boot", "broker", "keeps running");
        String task = words(SpringTour.part("task"));
        assertThat(task).contains("spring boot", "spring cloud task", "exit code", "finishes", "nothing is left running");
    }

    @Test
    void everyBoxLightsUpInSomeStep() {
        for (SpringTour.Part part : SpringTour.parts()) {
            Set<String> lit = new HashSet<>();
            part.steps().forEach(s -> lit.addAll(s.lit()));
            assertThat(lit).as(part.id()).containsAll(part.boxes().stream().map(SpringTour.Box::id).toList());
        }
    }

    @Test
    void aRequestMovesThroughSpringAndBack() {
        SpringTour.Part spring = SpringTour.part("spring");
        assertThat(spring.step(3).move().orElseThrow())
                .isEqualTo(new SpringTour.Move("browser", "dispatcher", "GET /orders/42"));
        assertThat(spring.step(9).move().orElseThrow().to()).isEqualTo("browser");
        assertThat(spring.step(9).code()).hasValueSatisfying(c -> assertThat(c).contains("200 OK"));
    }

    @Test
    void keepsWordsWithBarsInThem() {
        SpringTour.Move move = SpringTour.part("stream").step(1).move().orElseThrow();
        assertThat(move.what()).isEqualTo("orders = http | transform | jdbc");
    }

    private static final String GOOD = """
            part p | A part | About it.
            grid 2 1
            box a 0 0 | A | a
            box b 1 0 outside | B | b
            link a b
            step First
            lit a
            move a b | something
            code a line
            say Hello
            say there.
            """;

    @Test
    void readsAPart() {
        SpringTour.Part part = SpringTour.parse(GOOD).get(0);
        assertThat(part.box("b").outside()).isTrue();
        SpringTour.Step step = part.step(0);
        assertThat(step.text()).isEqualTo("Hello there.");
        assertThat(step.code()).hasValue("a line");
        assertThat(step.lights("a")).isTrue();
    }

    @Test
    void namesTheLineOfAMistake() {
        assertThatThrownBy(() -> SpringTour.parse(GOOD.replace("move a b", "move a a")))
                .hasMessageContaining("line 8").hasMessageContaining("no link between a and a");
        assertThatThrownBy(() -> SpringTour.parse(GOOD.replace("box b 1 0", "box b 0 0")))
                .hasMessageContaining("line 4").hasMessageContaining("same cell as a");
        assertThatThrownBy(() -> SpringTour.parse(GOOD.replace("box b 1 0", "box b 2 0")))
                .hasMessageContaining("off the grid");
        assertThatThrownBy(() -> SpringTour.parse(GOOD.replace("lit a", "lit c")))
                .hasMessageContaining("nothing called c");
        assertThatThrownBy(() -> SpringTour.parse(GOOD.replace("say Hello\nsay there.\n", "")))
                .hasMessageContaining("says nothing");
        assertThatThrownBy(() -> SpringTour.parse(GOOD + "colour red\n")).hasMessageContaining("line 12");
    }
}

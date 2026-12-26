package com.dframework.spring;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.dframework.relativity.RelativityBackground.Section;
import org.junit.jupiter.api.Test;

/** What the screens say, and How it works. */
class SpringTextTest {

    @Test
    void saysWhereYouAre() {
        SpringPlace place = new SpringPlace();
        place.next();
        place.next();
        place.next();
        assertThat(SpringText.stepHeading(place)).isEqualTo("Step 4 of 10: A request arrives");
        assertThat(SpringText.moving(place.step())).isEqualTo("Moving now: GET /orders/42");
        assertThat(SpringText.partButton(1, SpringTour.part("boot"))).isEqualTo("2. Spring Boot");
        assertThat(SpringText.pictureLabel(place)).startsWith("Spring. Step 4 of 10");
    }

    @Test
    void aStepWithNothingMovingSaysNothingUnderThePicture() {
        SpringPlace place = new SpringPlace();
        place.next();
        assertThat(SpringText.moving(place.step())).isEmpty();
    }

    @Test
    void howItWorksCoversSpringSpringBootAndDataFlow() {
        SpringPlace place = new SpringPlace();
        place.choose(2);
        place.next();
        List<Section> sections = SpringBackground.sections(place);
        assertThat(sections).extracting(Section::heading).containsExactly("What Spring is", "What Spring Boot adds",
                "What Spring Cloud Data Flow adds", "Streams", "Tasks", "What the tutorial leaves out",
                SpringBackground.WHERE_YOU_ARE);
        String all = String.join(" ", sections.stream().flatMap(s -> s.parts().stream()).map(p -> p.text()).toList());
        assertThat(all).contains("SCDF", "task and stream", "source", "sink", "Spring Cloud Task", "starters",
                "auto-configuration", "Actuator", "dependency injection");
        Section where = sections.get(sections.size() - 1);
        assertThat(where.parts().get(0).text()).startsWith("You're on part 3, Data Flow: stream");
        assertThat(where.parts()).filteredOn(p -> p.text().endsWith("(you're here)")).singleElement()
                .satisfies(p -> assertThat(p.text()).isEqualTo("2. Define the stream (you're here)"));
    }
}

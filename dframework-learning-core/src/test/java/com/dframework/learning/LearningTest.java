package com.dframework.learning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.learning.Exercise.Level;
import com.dframework.learning.Lesson.Subject;
import com.dframework.learning.Practice.Verdict;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What every lesson shares. */
class LearningTest {

    private static final String FILE = """
            # a remark
            hello: Hello {0}, from {1}: again

            exercise: 1 start
            ask: One?
            answer: number 1
            yes: Yes.
            hint: Think.
            why: It's one.
            wrong 2: Two is too many.

            exercise: 1 start
            setup: in apple
            ask: Two?
            answer: set
            yes: Yes.
            hint: Think.
            why: Because.
            ---
            after: Not part of the exercise
            """;

    @Test
    void lessonsComeInOrderOfSubjectAndThenPlace() {
        List<Lesson> order = Stream.of(new Lesson(Subject.PHYSICS, 1), new Lesson(Subject.MATHEMATICS, 12), new Lesson(Subject.MATHEMATICS, 2))
                .sorted(java.util.Comparator.comparingInt(Lesson::order)).toList();
        assertThat(order).extracting(Lesson::label).containsExactly("Mathematics, lesson 2", "Mathematics, lesson 12", "Physics, lesson 1");
        assertThatThrownBy(() -> new Lesson(Subject.PHYSICS, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void readsWordsAndExercises() {
        LessonFile file = LessonFile.parse(FILE);
        assertThat(file.say("hello", "Ana", 3)).isEqualTo("Hello Ana, from 3: again");
        assertThat(file.exercises(1)).hasSize(2);
        assertThat(file.exercises(2)).isEmpty();
        assertThat(file.say("after")).startsWith("Not part");
        assertThat(file.exercises(1).get(0).wrong()).containsEntry("2", "Two is too many.");
        assertThat(file.exercises(1).get(1).wanted()).isEmpty();
        assertThatThrownBy(() -> file.say("goodbye")).hasMessageContaining("goodbye");
        assertThatThrownBy(() -> LessonFile.parse("a: 1\na: 2")).hasMessageContaining("Twice");
        assertThatThrownBy(() -> LessonFile.parse("exercise: 1 start\nask: One?")).hasMessageContaining("no answer");
    }

    @Test
    void givesAHintFirstAndThenTheReason() {
        Practice practice = new Practice(LessonFile.parse(FILE).exercises(1));
        Exercise one = practice.pick(Level.START);
        assertThat(practice.count()).isEqualTo("1 of 2");
        practice.check(Practice.number(one, "two", "Type a number."));
        assertThat(practice.reply()).as("not an answer, so not counted").isEqualTo("Type a number.");
        practice.check(Practice.number(one, "2", ""));
        assertThat(practice.reply()).isEqualTo("Not yet. Think.");
        practice.type("2 ");
        assertThat(practice.reply()).isEmpty();
        practice.check(Practice.number(one, "2", ""));
        assertThat(practice.reply()).isEqualTo("Two is too many. It's one.");
        practice.check(Practice.number(one, " 1", ""));
        assertThat(practice.reply()).isEqualTo("Yes.");
        assertThat(practice.pick(Level.START).ask()).isEqualTo("Two?");
        assertThat(practice.typed()).isEmpty();
        assertThat(practice.pick(Level.START).ask()).as("round again").isEqualTo("One?");
        practice.stop();
        assertThat(practice.now()).isEmpty();
    }

    @Test
    void numbersAreComparedExactly() {
        Exercise big = new Exercise(1, Level.START, "", "", "number 9007199254740993", "", "", "", java.util.Map.of());
        assertThat(Practice.number(big, "9007199254740993", "")).isEqualTo(Verdict.RIGHT);
        assertThat(Practice.number(big, "9,007,199,254,740,993", "").right()).isTrue();
        assertThat(Practice.number(big, "9007199254740992", "").right()).as("one less, which a rounded decimal can't tell apart").isFalse();
    }
}

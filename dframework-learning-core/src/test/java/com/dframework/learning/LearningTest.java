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
        practice.check(Answer.judge(one, "two"));
        assertThat(practice.reply()).as("not an answer, so not counted").startsWith("Type a number");
        practice.check(Answer.judge(one, "2"));
        assertThat(practice.reply()).isEqualTo("Not yet. Think.");
        practice.type("2 ");
        assertThat(practice.reply()).isEmpty();
        practice.check(Answer.judge(one, "2"));
        assertThat(practice.reply()).isEqualTo("Two is too many. It's one.");
        practice.check(Answer.judge(one, " 1"));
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
        assertThat(Answer.judge(big, "9007199254740993")).isEqualTo(Verdict.RIGHT);
        assertThat(Answer.judge(big, "9,007,199,254,740,993").right()).isTrue();
        assertThat(Answer.judge(big, "9007199254740992").right()).as("one less, which a rounded decimal can't tell apart").isFalse();
    }

    private static Fraction read(String typed) {
        return Fraction.read(typed).orElseThrow(() -> new AssertionError(typed));
    }

    @Test
    void readsANumberHoweverItIsWritten() {
        String[][] same = {{"1/2", "2/4", "0.5", ".5", "0.50", "-1/-2", "0.4(9)", "0.4999\u2026"}, {"1", "0.999...", "0.(9)", "7/7", "1.", "+1"},
            {"-3", "\u22123", "-6/2", "3/-1"}, {"2/11", "0.1818...", "0.(18)", "0.181818\u2026"}, {"1/6", "0.1666...", "0.1(6)"},
            {"100/999", "0.100100..."}, {"1/7", "0.142857142857\u2026"}, {"1234567", "1,234,567"}, {"0", "0/5", "-0"}};
        for (String[] each : same) {
            for (String one : each) {
                assertThat(read(one)).as(one).isEqualTo(read(each[0]));
            }
        }
        for (String bad : new String[] {"", "x", "1/0", "1/2/3", "0.3...", "0.142857...", ".", "1,5", "1.2.3", "--1", "1 2", "0.()", "\u2026"}) {
            assertThat(Fraction.read(bad)).as(bad).isEmpty();
        }
        assertThat(read("-6/4")).hasToString("\u22123/2");
        assertThat(read("-1/2").floor()).isEqualTo(-1);
        assertThat(read("0.33")).isNotEqualTo(read("1/3"));
    }

    private static Verdict judge(String answer, String typed) {
        return Answer.judge(new Exercise(1, Level.START, "", "", answer, "", "", "", java.util.Map.of("0.4", "Too small.")), typed);
    }

    @Test
    void judgesEachKindOfAnswer() {
        assertThat(judge("number 1", "0.999...").right()).isTrue();
        assertThat(judge("number 1/2", "2/5").because()).as("known by its value, not how it's written").isEqualTo("Too small.");
        assertThat(judge("number 1/3", "0.3...").because()).contains("twice");
        assertThat(judge("number 1/3", "a third").because()).startsWith("Type a number");
        assertThat(judge("ratio 3/4", "6/8").right()).isTrue();
        assertThat(judge("ratio 3/4", "0.75").counts()).isFalse();
        assertThat(judge("decimal 5/8", "0.625").right()).isTrue();
        assertThat(judge("decimal 5/8", "5/8").counts()).isFalse();
        assertThat(judge("name 2/3", "4/6").right()).isTrue();
        assertThat(judge("name 2/3", "2 / 3").because()).contains("already");
        assertThat(judge("name 2/3", "3/4").because()).contains("different");
        for (String inside : new String[] {"5/12", "0.4", "0.3334", "0.49999"}) {
            assertThat(judge("between 1/3 1/2", inside).right()).as(inside).isTrue();
        }
        for (String outside : new String[] {"1/3", "0.333...", "0.5", "0.4999...", "0.33", "-1"}) {
            assertThat(judge("between 1/3 1/2", outside).right()).as(outside).isFalse();
        }
    }

    @Test
    void putsNumbersOnALine() {
        NumberLine line = new NumberLine(Fraction.of(-2), Fraction.of(3), 10, 510);
        assertThat(line.x(Fraction.of(1, 2))).isEqualTo(260);
        assertThat(line.nearest(262, Fraction.of(1, 3))).isIn(Fraction.of(1, 3), Fraction.of(2, 3));
        assertThat(line.nearest(-50, Fraction.of(1, 3))).isEqualTo(Fraction.of(-2));
        assertThat(line.nearest(900, Fraction.of(2))).isEqualTo(Fraction.of(2));
        Fraction tiny = read("1/1000000000000000000000000000000");
        NumberLine zoomed = new NumberLine(Fraction.of(1, 3), Fraction.of(1, 3).plus(tiny), 0, 100);
        assertThat(zoomed.nearest(50, tiny.times(Fraction.of(1, 10))).minus(Fraction.of(1, 3)).over(tiny).roughly()).as("still exact when zoomed right in").isBetween(0.44, 0.56);
        assertThat(line.ticks(Fraction.of(1, 4))).hasSize(21).startsWith(Fraction.of(-2)).endsWith(Fraction.of(3));
        assertThat(new NumberLine(Fraction.of(1, 3), Fraction.of(3, 2), 0, 1).ticks(Fraction.of(1, 2))).containsExactly(Fraction.of(1, 2), Fraction.of(1), Fraction.of(3, 2));
    }
}

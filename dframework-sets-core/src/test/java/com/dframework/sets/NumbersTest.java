package com.dframework.sets;

import com.dframework.learning.LessonBoard;
import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.learning.Answer;
import com.dframework.learning.Exercise;
import com.dframework.learning.Exercise.Level;
import com.dframework.learning.Fraction;
import com.dframework.learning.LessonBoard.Key;
import com.dframework.sets.BoardTest.Recorder;
import com.dframework.sets.NumberMap.Kind;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Parts 3 and 4: the walks, the fractions, and whether what they say is true. */
class NumbersTest {

    private static Recorder paint(LessonBoard board, double width, double height) {
        Recorder pen = new Recorder(width, height);
        board.paint(pen, width, height);
        return pen;
    }

    private static Recorder paint(LessonBoard board) {
        return paint(board, 490, 260);
    }

    // ---- part 3 -----------------------------------------------------------------------------

    @Test
    void everyWalkLandsWhereTheSumSays() {
        CountBoard board = new CountBoard();
        for (int numbers = 1; numbers <= 3; numbers++) {
            int least = numbers == 1 ? 1 : numbers == 2 ? 0 : CountBoard.LEAST;
            for (int start = least; start <= CountBoard.MOST; start++) {
                for (int end = CountBoard.LEAST; end <= CountBoard.MOST; end++) {
                    board.arrange("numbers " + numbers + " | walk " + start + " " + (end - start));
                    String said = board.describe();
                    boolean there = end > 0 || end == 0 && numbers > 1 || numbers == 3;
                    assertThat(board.exists(end)).isEqualTo(there);
                    assertThat(said.contains("no answer yet")).as(said).isEqualTo(!there);
                    assertThat(said).contains(there ? " = " + CountBoard.signed(end) + " " : " = ? ");
                    if (there) {
                        assertThat(said).contains(end > 0 ? "is a counting number" : end == 0 ? "0 is an integer, but" : "but not a counting number");
                    }
                    int steps = Math.abs(end - start);
                    assertThat(said).contains(steps == 0 ? "stay there" : steps + (steps == 1 ? " step " : " steps ") + (end < start ? "left" : "right"));
                    paint(board);
                }
            }
        }
    }

    @Test
    void walksByDraggingEitherEndAndByKeys() {
        CountBoard board = new CountBoard();
        board.arrange("numbers 3 | walk 3 -5");
        paint(board);
        double[] start = board.at(3);
        board.press(start[0], start[1]);
        board.drag(board.at(5)[0] + 3, start[1]);
        board.release(0, 0);
        assertThat(List.of(board.start(), board.end())).containsExactly(5, -2);
        board.press(board.at(-2)[0], start[1]);
        board.drag(board.at(8)[0], start[1]);
        board.drag(9999, start[1]);
        board.release(9999, start[1]);
        board.drag(board.at(0)[0], start[1]);
        assertThat(List.of(board.start(), board.end())).as("not held any more").containsExactly(5, 10);
        board.key(Key.LEFT);
        board.key(Key.DOWN);
        assertThat(List.of(board.start(), board.end())).containsExactly(4, 9);
        board.arrange("numbers 3 | walk -2 0");
        board.key(Key.MOVE);
        assertThat(board.start()).as("a walk can't start where there's no number").isEqualTo(1);
        board.key(Key.LEFT);
        board.key(Key.LEFT);
        board.key(Key.LEFT);
        assertThat(board.describe()).startsWith("1 − 6 = ?").contains("no counting number there");
        board.commands().get(1).run().run();
        board.walk(1, 0);
        assertThat(board.describe()).contains("1 − 1 = 0");
    }

    @Test
    void theMapSaysWhatIsInABoxThatIsPressed() {
        CountBoard board = new CountBoard();
        board.arrange("numbers 1 | walk 1 4");
        paint(board);
        board.press(480, 200);
        assertThat(board.describe()).contains("ℕ, the natural numbers");
        board.press(480, 200);
        assertThat(board.describe()).as("pressed again").doesNotContain("ℕ, the natural numbers");
        board.arrange("numbers 3 | walk 1 0");
        paint(board);
        board.press(20, 200);
        assertThat(board.describe()).contains("ℤ, the integers");
        FractionBoard fractions = new FractionBoard();
        paint(fractions);
        fractions.press(20, 200);
        assertThat(fractions.describe()).contains("ℚ, the rational numbers");
    }

    @Test
    void eachNumberIsInTheRightSets() {
        for (int bottom = 1; bottom <= 12; bottom++) {
            for (int top = -40; top <= 40; top++) {
                Fraction number = Fraction.of(top, bottom);
                boolean whole = top % bottom == 0;
                assertThat(Kind.INTEGERS.has(number)).isEqualTo(whole);
                assertThat(Kind.NATURALS.has(number)).isEqualTo(whole && top > 0);
                assertThat(Kind.smallest(number)).isEqualTo(!whole ? Kind.RATIONALS : top > 0 ? Kind.NATURALS : Kind.INTEGERS);
            }
        }
    }

    // ---- part 4 -----------------------------------------------------------------------------

    @Test
    void everyDecimalStopsOrRepeatsAndIsExactlyTheFraction() {
        for (int bottom = 1; bottom <= 100; bottom++) {
            for (int top = -2 * bottom; top <= 3 * bottom; top += bottom > 12 ? 7 : 1) {
                Division division = Division.of(top, bottom);
                String decimal = division.decimal();
                assertThat(Fraction.read(decimal)).as(top + "/" + bottom + " = " + decimal).contains(Fraction.of(top, bottom));
                int left = Fraction.of(top, bottom).bottom().intValue();
                while (left % 2 == 0) {
                    left /= 2;
                }
                while (left % 5 == 0) {
                    left /= 5;
                }
                assertThat(division.stops()).as("it stops when the bottom has only twos and fives in it").isEqualTo(left == 1);
                assertThat(division.block().length()).as("fewer than the bottom").isLessThan(Math.max(2, bottom));
                String digits = decimal.replaceAll("[−…]", "");
                BigDecimal exact = new BigDecimal(Math.abs(top)).divide(new BigDecimal(bottom), new MathContext(300, RoundingMode.DOWN));
                assertThat(exact.toPlainString()).startsWith(digits);
                assertThat(new HashSet<>(division.loop())).hasSize(division.loop().size()).doesNotContain(0);
            }
        }
        assertThat(Division.of(1, 17).block()).as("what the last exercise says of 1/17").hasSize(16);
        assertThat(Division.of(1, 7).block()).hasSize(6);
        assertThat(Division.of(5, 8).remainders()).containsExactly(5, 2, 4, 0);
    }

    @Test
    void everyFractionFitsInEachViewAndSaysWhatIsTrue() {
        FractionBoard board = new FractionBoard();
        for (int bottom = 1; bottom <= FractionBoard.BIGGEST; bottom++) {
            for (int top = FractionBoard.LEAST * bottom; top <= FractionBoard.MOST * bottom; top++) {
                board.arrange("fraction " + top + "/" + bottom);
                paint(board);
                String said = board.describe();
                String names = said.substring(said.indexOf("The same point: ") + 16, said.indexOf(", …"));
                for (String name : names.split(", ")) {
                    assertThat(Fraction.read(name)).contains(Fraction.of(top, bottom));
                }
                assertThat(said).contains(top % bottom != 0 ? "is rational, but not an integer" : top > 0 ? "is a counting number" : "is an integer, so");
                board.arrange("view decimal | fraction " + top + "/" + bottom);
                Recorder pen = paint(board);
                paint(board, 330, 200);
                assertThat(String.join(" ", pen.texts).contains("again")).isEqualTo(!Division.of(top, bottom).stops());
            }
        }
    }

    @Test
    void thereIsAlwaysAnotherBetweenAndTheLineZoomsToIt() {
        FractionBoard board = new FractionBoard();
        board.arrange("view between");
        Set<Fraction> all = new HashSet<>();
        Fraction[] before = board.window();
        for (int i = 0; i <= FractionBoard.FURTHEST; i++) {
            board.find();
            Fraction[] found = board.found();
            assertThat(found[0]).isLessThan(found[1]);
            assertThat(found[1]).isLessThan(found[2]);
            assertThat(found[1].minus(found[0])).as("halfway").isEqualTo(found[2].minus(found[1]));
            assertThat(all.add(found[1])).as("never one it has found already").isTrue();
            Fraction[] now = board.window();
            assertThat(now[0]).isBetween(before[0], found[0]);
            assertThat(now[1]).isBetween(found[2], before[1]);
            before = now;
            paint(board);
            paint(board, 420, 200);
        }
        assertThat(board.describe()).contains("the numbers never stop");
        Fraction last = board.found()[1];
        board.find();
        assertThat(board.found()[1]).isEqualTo(last);
        board.commands().get(4).run().run();
        assertThat(board.describe()).contains("1/3 < ? < 1/2");
    }

    @Test
    void theEndsMoveButNeverPastEachOther() {
        FractionBoard board = new FractionBoard();
        board.arrange("view between");
        paint(board);
        board.press(board.at(Fraction.of(1, 3)), 130);
        assertThat(board.found()[0]).as("pressed, but not moved").isEqualTo(Fraction.of(1, 3));
        board.drag(board.at(Fraction.of(1, 6)), 130);
        assertThat(board.found()[0]).isEqualTo(Fraction.of(1, 6));
        board.drag(board.at(Fraction.of(3, 4)), 130);
        assertThat(board.found()[0]).isLessThan(board.found()[2]);
        board.release(0, 0);
        board.key(Key.DOWN);
        for (int i = 0; i < 30; i++) {
            board.key(Key.RIGHT);
        }
        assertThat(board.found()[2]).isEqualTo(Fraction.of(1));
        for (int i = 0; i < 30; i++) {
            board.key(Key.LEFT);
        }
        assertThat(board.found()[0]).isLessThan(board.found()[2]);
        board.key(Key.COLOUR);
        assertThat(board.found()[1]).isBetween(board.found()[0], board.found()[2]);
    }

    @Test
    void thePointMovesByDraggingButtonsAndKeys() {
        FractionBoard board = new FractionBoard();
        board.arrange("fraction 1/4");
        paint(board);
        board.press(board.at(Fraction.of(7, 4)), 60);
        assertThat(board.value()).isEqualTo(Fraction.of(7, 4));
        board.drag(-500, 60);
        board.release(-500, 60);
        assertThat(board.value()).isEqualTo(Fraction.of(-2));
        board.key(Key.RIGHT);
        board.key(Key.UP);
        assertThat(board.value()).isEqualTo(Fraction.of(-7, 5));
        board.commands().get(4).run().run();
        board.commands().get(5).run().run();
        assertThat(board.value()).isEqualTo(Fraction.of(-6, 4));
        board.key(Key.MOVE);
        board.key(Key.MOVE);
        assertThat(board.view()).isEqualTo(FractionBoard.View.DECIMAL);
        assertThat(board.describe()).contains("−6/4 = −1.5");
        for (int i = 0; i < 20; i++) {
            board.key(Key.DOWN);
        }
        assertThat(board.describe()).contains("−2/1 = −2");
    }

    // ---- the exercises ----------------------------------------------------------------------

    @Test
    void theNumbersInTheExercisesAreRight() {
        assertThat(wanted(3, "What is 4 − 6")).isEqualTo(Fraction.of(4 - 6));
        assertThat(wanted(3, "It's 3 degrees")).isEqualTo(Fraction.of(3 - 7));
        assertThat(wanted(3, "How many steps is it from −3")).isEqualTo(Fraction.of(4 - -3));
        assertThat(wanted(3, "What is −2 − 4")).isEqualTo(Fraction.of(-2 - 4));
        assertThat(wanted(3, "What do you add to −4")).isEqualTo(Fraction.of(3 - -4));
        assertThat(wanted(4, "Five people share 2")).isEqualTo(Fraction.of(2).over(Fraction.of(5)));
        assertThat(wanted(4, "Write 5/8")).isEqualTo(Fraction.of(5, 8));
        assertThat(wanted(4, "Write 0.777")).isEqualTo(Fraction.of(1, 9).times(Fraction.of(7)));
        assertThat(wanted(4, "Write 0.1818")).isEqualTo(Fraction.of(18, 99));
        assertThat(wanted(4, "Which whole number")).isEqualTo(Fraction.read("0.4999…").orElseThrow().times(Fraction.of(2)));
        int closed = 0;
        for (java.util.function.IntBinaryOperator sum : List.<java.util.function.IntBinaryOperator>of(Integer::sum, (a, b) -> a - b, (a, b) -> a * b)) {
            boolean always = true;
            for (int a = 1; a < 30; a++) {
                for (int b = 1; b < 30; b++) {
                    always &= sum.applyAsInt(a, b) > 0;
                }
            }
            closed += always ? 1 : 0;
        }
        assertThat(wanted(3, "How many of adding, taking away")).isEqualTo(Fraction.of(closed));
    }

    private static Fraction wanted(int part, String ask) {
        return Fraction.read(Board.WORDS.exercises(part).stream().filter(each -> each.ask().startsWith(ask)).findFirst().orElseThrow().wanted()).orElseThrow();
    }

    @Test
    void whatEachWrongAnswerIsToldIsAboutAWrongAnswer() {
        for (int part = 3; part <= 8; part++) {
            for (Exercise each : Board.WORDS.exercises(part)) {
                (each.typed() ? each.wrong() : java.util.Map.<String, String>of()).forEach((given, why) -> {
                    var verdict = Answer.judge(each, given);
                    assertThat(verdict.right()).as(each.ask() + " " + given).isFalse();
                    if (verdict.counts()) {
                        assertThat(verdict.because()).isEqualTo(why);
                    }
                });
            }
        }
    }

    @Test
    void whatIsBesideThePictureFits() {
        CountBoard count = new CountBoard();
        for (int numbers = 1; numbers <= 3; numbers++) {
            for (String map : new String[] {"", " | map naturals"}) {
                count.arrange("numbers " + numbers + " | walk 3 -5" + map);
                assertThat(tall(count)).isLessThanOrEqualTo(260);
            }
        }
        FractionBoard board = new FractionBoard();
        for (String setup : new String[] {"fraction 7/4", "view decimal | fraction 1/7", "view decimal | fraction -5/12", "view between"}) {
            board.arrange(setup);
            assertThat(tall(board)).as(setup).isLessThanOrEqualTo(260);
        }
    }

    private static double tall(LessonBoard board) {
        return board.paintSide(new Recorder(300, 5000), 300, 5000);
    }

    @Test
    void eachIdeaShowsWhatItTalksAbout() {
        CountBoard count = new CountBoard();
        String[] sums = {"1 + 4 = 5", "3 + 5 = 8", "3 − 5 = ?", "3 − 3 = 0", "3 − 5 = −2", "−2 − 3 = −5", "0 + 6 = 6"};
        for (int i = 0; i < sums.length; i++) {
            count.show(i + 1);
            assertThat(count.describe()).startsWith(sums[i]);
        }
        FractionBoard board = new FractionBoard();
        String[] starts = {"1/4", "7/4", "2/4 = 1/2", "1/3 < ? < 1/2", "1/3 < ? < 1/2", "3/8 = 0.375", "1/7 = 0.142857142857…", "1/3 = 0.333…", "3/1 = 3"};
        for (int i = 0; i < starts.length; i++) {
            board.show(i + 1);
            assertThat(board.describe()).startsWith(starts[i]);
        }
        board.pick(Level.START);
        board.reset();
        assertThat(board.describe()).startsWith("1/4");
    }
}

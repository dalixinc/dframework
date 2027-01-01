package com.dframework.towers;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.learning.Exercise;
import com.dframework.learning.Exercise.Level;
import com.dframework.learning.Fraction;
import com.dframework.learning.LessonBoard;
import com.dframework.learning.LessonBoard.Command;
import com.dframework.learning.LessonBoard.Key;
import com.dframework.learning.SharedIdeas;
import com.dframework.relativity.Pen;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Adding to Towers, played with as a person would, with every sum it shows worked out again, and every exercise answered. */
class TowersTest {

    /** A pen that keeps what was written, and checks that everything stays inside. */
    static final class Recorder implements Pen {

        final double width;
        final double height;
        final List<String> texts = new ArrayList<>();
        final List<double[]> places = new ArrayList<>();
        int shapes;

        Recorder(double width, double height) {
            this.width = width;
            this.height = height;
        }

        private void inside(double x, double y) {
            assertThat(x).as("x").isBetween(-0.5, width + 0.5);
            assertThat(y).as("y").isBetween(-0.5, height + 0.5);
        }

        @Override
        public void ink(Ink ink) {
        }

        @Override
        public void line(double x1, double y1, double x2, double y2, double thick, boolean dashed) {
            inside(x1, y1);
            inside(x2, y2);
        }

        @Override
        public void polyline(double[] xs, double[] ys, double thick) {
            for (int i = 0; i < xs.length; i++) {
                inside(xs[i], ys[i]);
            }
        }

        @Override
        public void polygon(double[] xs, double[] ys, boolean fill) {
            polyline(xs, ys, 1);
        }

        @Override
        public void oval(double x, double y, double w, double h, boolean fill) {
            inside(x, y);
            inside(x + w, y + h);
            shapes++;
        }

        @Override
        public void text(String text, double x, double y, boolean bold) {
            inside(x, y);
            inside(x + textWidth(text, bold), y);
            if (!text.isBlank()) {
                for (int i = 0; i < places.size(); i++) {
                    double[] other = places.get(i);
                    boolean apart = x >= other[1] - 0.5 || other[0] >= x + textWidth(text, bold) - 0.5 || Math.abs(y - other[2]) >= 15;
                    assertThat(apart).as(text + " is over " + texts.get(i) + " at " + width + " × " + height).isTrue();
                }
                texts.add(text);
                places.add(new double[] {x, x + textWidth(text, bold), y});
            }
        }

        @Override
        public double textWidth(String text, boolean bold) {
            return text.length() * (bold ? 9 : 8.4);
        }

        @Override
        public double lineHeight() {
            return 20;
        }

        @Override
        public double ascent() {
            return 15;
        }
    }

    private static List<LessonBoard> boards() {
        return TowersInfo.LESSON.boards().get();
    }

    private static Recorder draw(LessonBoard board) {
        return draw(board, 510, 250);
    }

    private static Recorder draw(LessonBoard board, double width, double height) {
        Recorder pen = new Recorder(width, height);
        board.paint(pen, width, height);
        return pen;
    }

    private static void drag(LessonBoard board, double[] from, double[] to) {
        board.press(from[0], from[1]);
        board.drag((from[0] + to[0]) / 2, (from[1] + to[1]) / 2);
        board.drag(to[0], to[1]);
        board.release(to[0], to[1]);
    }

    private static void command(LessonBoard board, String label) {
        board.commands().stream().filter(each -> each.label().equals(label)).findFirst().orElseThrow().run().run();
    }

    /** Opens the first idea whose heading this is. */
    private static <T> T at(LessonBoard board, int step, Class<T> type) {
        board.show(step);
        draw(board);
        return type.cast(board);
    }

    // ---- working its sums out again ---------------------------------------------------------

    /** A little calculator that knows + − × ↑, powers and brackets, and nothing of the lesson. */
    private static final class Sum {

        private final List<String> parts;
        private int at;

        Sum(String text) {
            parts = Pattern.compile("(?<![\\d)" + SMALL + "] )(?<!\\d)−?" + NUMBER + "|[" + SMALL + "]+|↑+|[-+−×()]").matcher(text).results().map(MatchResult::group).toList();
        }

        static Fraction of(String text) {
            Sum sum = new Sum(text);
            Fraction value = sum.adding();
            assertThat(sum.at).as(text).isEqualTo(sum.parts.size());
            return value;
        }

        private boolean take(String sign) {
            boolean next = at < parts.size() && parts.get(at).equals(sign);
            at += next ? 1 : 0;
            return next;
        }

        private Fraction adding() {
            Fraction value = multiplying();
            while (true) {
                if (take("+")) {
                    value = value.plus(multiplying());
                } else if (take("−")) {
                    value = value.minus(multiplying());
                } else {
                    return value;
                }
            }
        }

        private Fraction multiplying() {
            Fraction value = arrows();
            while (take("×")) {
                value = value.times(arrows());
            }
            return value;
        }

        /** From the right, as they're always worked out. */
        private Fraction arrows() {
            Fraction value = raised();
            if (at < parts.size() && parts.get(at).startsWith("↑")) {
                int many = parts.get(at++).length();
                return new Fraction(arrow(many, value.top(), arrows().top()), BigInteger.ONE);
            }
            return value;
        }

        /** Knuth's own rule, and nothing else. */
        static BigInteger arrow(int many, BigInteger one, BigInteger two) {
            if (many == 1) {
                return one.pow(two.intValueExact());
            }
            return two.equals(BigInteger.ONE) ? one : arrow(many - 1, one, arrow(many, one, two.subtract(BigInteger.ONE)));
        }

        private Fraction raised() {
            Fraction value = one();
            if (at < parts.size() && SMALL.indexOf(parts.get(at).charAt(0)) >= 0) {
                int power = 0;
                for (char each : parts.get(at++).toCharArray()) {
                    power = power * 10 + SMALL.indexOf(each);
                }
                return new Fraction(value.top().pow(power), value.bottom().pow(power));
            }
            return value;
        }

        private Fraction one() {
            if (take("(")) {
                Fraction value = adding();
                assertThat(take(")")).isTrue();
                return value;
            }
            return Fraction.read(parts.get(at++)).orElseThrow();
        }
    }

    private static final String SMALL = "⁰¹²³⁴⁵⁶⁷⁸⁹";
    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:/\\d+)?";

    private static final String TERM = "\\(*−?" + NUMBER + "[" + SMALL + "]*\\)*";
    private static final String SIDE = TERM + "(?: (?:[+−×]|↑+) " + TERM + ")*";
    private static final Pattern EQUATION = Pattern.compile("(?<![\\d/,])(?:" + SIDE + "(?: = " + SIDE + ")+|" + TERM + "(?: (?:[+−×]|↑+) " + TERM + ")+ is " + SIDE + "|" + NUMBER + "[" + SMALL + "]+ is " + SIDE + ")(?![\\d/])");

    /** Checks every equation in this, and says how many there were. */
    private static int sums(String text) {
        List<String> found = EQUATION.matcher(text).results().map(MatchResult::group).toList();
        for (String each : found) {
            String[] sides = each.strip().split(" = | is ");
            for (String side : sides) {
                assertThat(Sum.of(side)).as(each + " in: " + text).isEqualTo(Sum.of(sides[0]));
            }
        }
        return found.size();
    }

    @Test
    void theCalculatorWorks() {
        assertThat(Sum.of("3 + 3 − 1")).isEqualTo(Fraction.of(5));
        assertThat(Sum.of("3 × (4 + 2)")).isEqualTo(Fraction.of(18));
        assertThat(Sum.of("−3 × −2")).isEqualTo(Fraction.of(6));
        assertThat(Sum.of("2/3 × 3/4")).isEqualTo(Fraction.of(1, 2));
        assertThat(Sum.of("3 × 4 + 3 × 2")).isEqualTo(Fraction.of(18));
        assertThat(Sum.of("2³ × 2²")).isEqualTo(Fraction.of(32));
        assertThat(Sum.of("2 ↑↑ (2 ↑↑ 2)")).isEqualTo(Fraction.of(65_536));
        assertThat(Sum.of("3 ↑ 3 ↑ 3")).isEqualTo(Sum.of("7,625,597,484,987"));
        assertThat(sums("2² = 4, 2⁴ = 16, 2¹⁶ = 65,536, 5⁰ is 1 and 2 ↑ 3 is 2³.")).isEqualTo(5);
    }

    @Test
    void everySumItSaysIsRight() {
        int checked = 0;
        for (LessonBoard board : boards()) {
            for (LessonBoard.Words words : board.everyWords()) {
                checked += sums(words.text());
            }
        }
        for (var section : TowersInfo.LESSON.background().get()) {
            checked += sums(section.toString());
        }
        assertThat(checked).isGreaterThan(70);
    }

    @Test
    void everySumItShowsIsRightWhateverIsPressed() {
        Random random = new Random(4);
        int checked = 0;
        for (LessonBoard board : boards()) {
            for (double[] size : new double[][] {{510, 250}, {395, 112}, {420, 170}, {760, 420}}) {
                for (int i = 0; i < 1500; i++) {
                    double x = random.nextDouble() * size[0];
                    double y = random.nextDouble() * size[1];
                    switch (random.nextInt(8)) {
                        case 0 -> board.show(1 + random.nextInt(board.steps()));
                        case 1, 2 -> {
                            List<Command> all = board.commands();
                            all.get(random.nextInt(all.size())).run().run();
                        }
                        case 3, 4 -> board.key(Key.values()[random.nextInt(6)]);
                        case 5 -> drag(board, new double[] {x, y}, new double[] {random.nextDouble() * size[0], random.nextDouble() * size[1]});
                        case 6 -> board.focus(random.nextBoolean());
                        default -> {
                            board.press(x, y);
                            board.release(x, y);
                        }
                    }
                    draw(board, size[0], size[1]);
                    checked += sums(board.describe());
                    assertThat(board.describe()).doesNotContain("{").doesNotContain("-");
                }
            }
        }
        assertThat(checked).isGreaterThan(30000);
    }

    // ---- part 1 -----------------------------------------------------------------------------

    @Test
    void peopleInBothAreCountedOnce() {
        AddBoard board = at(boards().get(0), 1, AddBoard.class);
        assertThat(board.describe()).startsWith("3 + 2 = 5").contains("Nobody is in both");
        for (int i = 0; i < 4096; i++) {
            int a = 0;
            int b = 0;
            int all = 0;
            for (int person = 0; person < 6; person++) {
                int place = i >> 2 * person & 3;
                board.put(person, place);
                a += place & 1;
                b += place >> 1;
                all += place == 0 ? 0 : 1;
            }
            int both = a + b - all;
            assertThat(board.describe()).startsWith(a + " + " + b + (both == 0 ? "" : " − " + both) + " = " + all + " ");
        }
        for (int place = 0; place < 4; place++) {
            draw(board);
            var box = board.box(2);
            drag(board, new double[] {box.x() + 5, box.y() + 5}, board.place(place));
            assertThat(board.describe()).contains("Cleo is in " + List.of("neither", "A only", "B only", "both").get(place));
        }
    }

    @Test
    void walksCanBeDraggedFromEitherEndAndInEitherOrder() {
        AddBoard board = at(boards().get(0), 3, AddBoard.class);
        assertThat(board.describe()).startsWith("3 + 4 = 7");
        drag(board, new double[] {board.at(7), 200}, new double[] {board.at(5), 200});
        assertThat(board.describe()).as("the second walk").startsWith("3 + 2 = 5");
        drag(board, new double[] {board.at(3), 200}, new double[] {board.at(6), 200});
        assertThat(board.describe()).as("the first walk, and the second keeps its length").startsWith("6 + 2 = 8");
        command(board, "Both orders");
        assertThat(board.describe()).startsWith("6 + 2 = 8 = 2 + 6");
        draw(board);
        drag(board, new double[] {board.at(2), 220}, new double[] {board.at(4), 220});
        assertThat(board.describe()).as("the walk that's first underneath").startsWith("6 + 4 = 10 = 4 + 6");
        board.show(5);
        draw(board);
        assertThat(board.describe()).startsWith("5 + 0 = 5").contains("still at 5");
        drag(board, new double[] {board.at(5) + 2, 200}, new double[] {board.at(7), 200});
        assertThat(board.describe()).startsWith("5 + 2 = 7");
    }

    @Test
    void movingTheBracketsNeverChangesTheSum() {
        AddBoard board = at(boards().get(0), 6, AddBoard.class);
        assertThat(board.describe()).startsWith("(2 + 3) + 4 = 9").contains("2 + 3 = 5").contains("5 + 4 = 9");
        command(board, "Move brackets");
        assertThat(board.describe()).startsWith("2 + (3 + 4) = 9").contains("3 + 4 = 7").contains("2 + 7 = 9");
        board.key(Key.RIGHT);
        board.key(Key.UP);
        assertThat(board.describe()).startsWith("2 + (4 + 4) = 10").contains("second number");
        board.press(3, 3);
        assertThat(board.describe()).as("pressing beside them moves the brackets").startsWith("(2 + 4) + 4 = 10");
    }

    // ---- part 2 -----------------------------------------------------------------------------

    @Test
    void theRectangleIsRowsOfDotsWhicheverWayRound() {
        MultiplyBoard board = at(boards().get(1), 1, MultiplyBoard.class);
        for (int rows = 0; rows <= MultiplyBoard.MOST; rows++) {
            for (int columns = 0; columns <= MultiplyBoard.MOST; columns++) {
                double[] from = board.corner(board.shown()[0], board.shown()[1]);
                drag(board, from, board.corner(rows, columns));
                // All the dots, and the corner to drag.
                assertThat(draw(board).shapes).isEqualTo(rows * columns + 1);
                assertThat(board.describe()).startsWith(rows + " × " + columns + " = " + rows * columns + " ");
                command(board, "Turn it round");
                assertThat(draw(board).shapes).isEqualTo(rows * columns + 1);
                assertThat(board.describe()).startsWith(columns + " × " + rows + " = " + rows * columns + " ").contains("so " + rows + " × " + columns);
            }
        }
        board.show(1);
        assertThat(draw(board).texts).containsExactly("4", "+ 4 = 8", "+ 4 = 12");
        board.show(4);
        assertThat(board.describe()).startsWith("0 × 5 = 0").contains("no rows");
    }

    @Test
    void cuttingNeverChangesTheTotal() {
        MultiplyBoard board = at(boards().get(1), 5, MultiplyBoard.class);
        assertThat(board.describe()).startsWith("3 × (4 + 2) = 18").contains("3 × 4 + 3 × 2 is 12 + 6, which is 18");
        for (int cut = 1; cut < 6; cut++) {
            drag(board, new double[] {board.corner(0, board.shown()[2])[0], 9}, new double[] {board.corner(0, cut)[0], 9});
            assertThat(board.describe()).startsWith("3 × (" + cut + " + " + (6 - cut) + ") = 18");
            assertThat(draw(board).texts).containsExactly("3 × " + cut, "3 × " + (6 - cut));
        }
        for (int i = 0; i < 9; i++) {
            command(board, "− Column");
        }
        assertThat(board.describe()).as("there's always something each side of the cut").startsWith("3 × (1 + 1) = 6");
    }

    // ---- part 3 -----------------------------------------------------------------------------

    @Test
    void partOfAPartIsTheProductOfTheFractions() {
        BeyondBoard board = at(boards().get(2), 1, BeyondBoard.class);
        for (int i = 1; i <= BeyondBoard.PIECES; i++) {
            for (int j = 1; j <= BeyondBoard.PIECES; j++) {
                for (int a = 0; a <= 2 * i; a++) {
                    for (int c = 0; c <= 2 * j; c++) {
                        board.sides(a, i, c, j);
                        Fraction product = Fraction.of(a, i).times(Fraction.of(c, j));
                        String said = board.describe();
                        assertThat(said.substring(0, said.indexOf(" One whole"))).endsWith("= " + product);
                        Fraction other = Fraction.of(c, j);
                        int size = product.compareTo(other);
                        assertThat(said).contains(a * c == 0 ? "always gives 0" : size < 0 ? "It's smaller than" : size > 0 ? "It's bigger than" : "It's still");
                    }
                }
            }
        }
        board.sides(1, 3, 1, 4);
        draw(board);
        drag(board, board.corner(Fraction.of(1, 3), Fraction.of(1, 4)), board.corner(Fraction.of(4, 3), Fraction.of(3, 4)));
        assertThat(board.shown()).startsWith(4, 3, 3, 4);
        assertThat(board.describe()).startsWith("4/3 × 3/4 = 12/12 = 1");
        board.key(Key.RIGHT);
        board.key(Key.DOWN);
        board.key(Key.DOWN);
        assertThat(board.shown()).as("4/1 is more than there's room for").startsWith(2, 1, 3, 4);
        assertThat(board.describe()).contains("2 × 3/4 is 3/4 + 3/4");
    }

    @Test
    void negativesTurnRound() {
        BeyondBoard board = at(boards().get(2), 7, BeyondBoard.class);
        assertThat(board.describe()).startsWith("−3 × −2 = 6 Take 3 steps of −2, and you're at −6. Then turn round, and you're at 6. Both are negative");
        for (int i = -BeyondBoard.TIMES; i <= BeyondBoard.TIMES; i++) {
            for (int j = -BeyondBoard.NUMBER; j <= BeyondBoard.NUMBER; j++) {
                board.multiply(i, j);
                // Worked out with nothing but adding and turning round.
                int walked = 0;
                for (int step = 0; step < Math.abs(i); step++) {
                    walked += j;
                }
                int product = i < 0 ? 0 - walked : walked;
                String said = board.describe();
                assertThat(said).contains(" = " + Fraction.of(product) + " ");
                assertThat(said).contains(product == 0 ? "Anything times 0 is 0." : "the answer is " + (product > 0 ? "positive" : "negative"));
                assertThat(draw(board).texts).contains(Fraction.of(product).toString());
            }
        }
        board.multiply(2, 1);
        draw(board);
        drag(board, new double[] {board.at(1), 200}, new double[] {board.at(-3), 200});
        assertThat(board.describe()).startsWith("2 × −3 = −6");
    }

    @Test
    void thePatternGoesDownInEqualSteps() {
        BeyondBoard board = at(boards().get(2), 8, BeyondBoard.class);
        assertThat(draw(board, 510, 260).texts.stream().filter(each -> each.contains("×"))).containsExactly("3 × −2 = −6", "2 × −2 = −4", "1 × −2 = −2", "0 × −2 = 0",
                "−1 × −2 = 2", "−2 × −2 = 4", "−3 × −2 = 6");
        board.press(100, 260.0 / 7 * 6.5);
        assertThat(board.describe()).startsWith("−3 × −2 = 6").contains("2 more");
        for (int times = -3; times <= 3; times++) {
            board.multiply(times, 3);
            assertThat(draw(board, 400, 100).texts).as("the chosen line is always there").contains(Fraction.of(times) + " × 3 = " + Fraction.of(3 * times));
        }
    }

    // ---- part 4 -----------------------------------------------------------------------------

    private static BigInteger power(int number, int power) {
        BigInteger value = BigInteger.ONE;
        for (int i = 0; i < power; i++) {
            value = value.multiply(BigInteger.valueOf(number));
        }
        return value;
    }

    @Test
    void dotsAreCopiedAgainAndAgain() {
        PowerBoard board = at(boards().get(3), 1, PowerBoard.class);
        for (int number = 0; number <= PowerBoard.BIGGEST; number++) {
            for (int up = number == 0 ? 1 : 0; up <= PowerBoard.HIGHEST[number]; up++) {
                board.raise(number, number == 0 ? 1 : 0);
                draw(board);
                drag(board, board.stop(number == 0 ? 1 : 0), board.stop(up));
                assertThat(board.shown()).startsWith(number, up);
                int many = power(number, up).intValue();
                Recorder pen = draw(board);
                assertThat(pen.shapes).as(number + " to the power " + up).isEqualTo(many);
                assertThat(pen.texts).as("every stop has its number").contains(String.valueOf(many));
                assertThat(board.describe()).contains("= " + many + " ");
                // Swapping always works, and swapping again always puts it back.
                command(board, "Swap");
                assertThat(board.shown()).startsWith(up, number);
                assertThat(board.describe()).contains("= " + power(up, number) + " ");
                command(board, "Swap");
                assertThat(board.shown()).startsWith(number, up);
            }
        }
        board.show(3);
        assertThat(board.describe()).contains("2³ = 8. That's different");
        board.raise(2, 4);
        assertThat(board.describe()).contains("4² = 16 too");
        board.show(7);
        assertThat(board.describe()).startsWith("5⁰ = 1").contains("still 1");
        assertThat(draw(board).shapes).isOne();
        board.raise(0, 0);
        assertThat(board.shown()).as("0 to the power 0 is never shown").startsWith(5, 0);
    }

    @Test
    void powersOfTheSameNumberJoinByAdding() {
        PowerBoard board = at(boards().get(3), 5, PowerBoard.class);
        for (int base = 2; base <= PowerBoard.BIGGEST; base++) {
            for (int one = 0; one <= PowerBoard.JOINED; one++) {
                for (int two = 0; two <= PowerBoard.JOINED; two++) {
                    board.join(base, one, two);
                    assertThat(power(base, one).multiply(power(base, two))).isEqualTo(power(base, one + two));
                    assertThat(sums(board.describe())).isEqualTo(one == 0 || two == 0 ? 3 : 2);
                    assertThat(draw(board).texts.stream().filter(String.valueOf(base)::equals)).as("each half, and then all of them").hasSize(2 * (one + two));
                }
            }
        }
        board.show(5);
        draw(board);
        drag(board, new double[] {board.end(1, 3), 40}, new double[] {board.end(1, 1), 40});
        drag(board, new double[] {board.end(2, 2), 40}, new double[] {board.end(2, 4), 40});
        assertThat(board.describe()).startsWith("2¹ × 2⁴ = 2⁵").contains("Multiply one 2, then four 2s, and that's five 2s");
    }

    @Test
    void theListGoesDownToOne() {
        PowerBoard board = at(boards().get(3), 6, PowerBoard.class);
        for (int number = 1; number <= PowerBoard.BIGGEST; number++) {
            board.raise(number, 0);
            List<String> lines = draw(board, 510, 260).texts;
            assertThat(lines).endsWith(number + "⁰ = 1", "where it starts");
            for (int up = 1; up <= PowerBoard.LISTED; up++) {
                // The line above is this many times the one below.
                assertThat(lines.get(2 * (PowerBoard.LISTED - up)) + " = " + lines.get(2 * (PowerBoard.LISTED - up) + 1)).satisfies(line -> assertThat(sums(line)).isOne());
            }
        }
        board.press(100, 5);
        assertThat(board.describe()).startsWith("6⁵");
        command(board, "Dots");
        draw(board);
        assertThat(board.describe()).as("only as many dots as there's room for").startsWith("6² = 6 × 6 = 36");
    }

    // ---- part 5 -----------------------------------------------------------------------------

    /** Only multiplying, a square at a time, and never the way the lesson does it. */
    private static BigInteger slowly(int number, int power) {
        BigInteger value = BigInteger.ONE;
        for (int bit = 31 - Integer.numberOfLeadingZeros(power); bit >= 0; bit--) {
            value = value.multiply(value);
            if ((power >> bit & 1) == 1) {
                value = value.multiply(BigInteger.valueOf(number));
            }
        }
        return value;
    }

    @Test
    void everyDigitOfFiveTwosIsThere() {
        TowerBoard board = at(boards().get(4), 4, TowerBoard.class);
        String digits = slowly(2, 65_536).toString();
        assertThat(digits).hasSize(19_729).startsWith("20035299304068464649").endsWith("45587895905719156736");
        assertThat(board.digits()).isEqualTo(digits);
        // Read from the screen, a page at a time.
        StringBuilder read = new StringBuilder();
        command(board, "First");
        while (true) {
            Recorder pen = draw(board);
            int from = board.shown()[3];
            read.setLength(from);
            pen.texts.forEach(line -> read.append(line.replace(" ", "")));
            if (read.length() >= digits.length()) {
                break;
            }
            command(board, "On a page");
            assertThat(board.shown()[3]).isGreaterThan(from);
        }
        assertThat(read.toString()).isEqualTo(digits);
        command(board, "Last");
        assertThat(String.join("", draw(board).texts).replace(" ", "")).endsWith("719156736");
        drag(board, new double[] {500, 240}, new double[] {500, 8});
        assertThat(board.describe()).contains("looking from digit 1.");
    }

    @Test
    void towersAreWorkedOutFromTheTop() {
        TowerBoard board = at(boards().get(4), 2, TowerBoard.class);
        assertThat(board.describe()).startsWith("A tower of 2s, 4 high Next, work out 2².");
        for (int i = 0; i < 3; i++) {
            Recorder pen = draw(board);
            assertThat(pen.texts).hasSize(4 - i);
            double[] top = board.top();
            board.press(top[0], top[1]);
            board.release(top[0], top[1]);
        }
        assertThat(draw(board).texts).containsExactly("65,536");
        assertThat(board.describe()).startsWith("A tower of 2s, 4 high = 65,536 From the top: 2² = 4, 2⁴ = 16, 2¹⁶ = 65,536.").contains("Up from the bottom you'd get 256");
        command(board, "Work out the top");
        assertThat(draw(board).texts).as("it starts again").containsExactly("2", "2", "2", "2");
        for (int number = 1; number < TowerBoard.HIGHEST.length; number++) {
            for (int high = 1; high <= TowerBoard.HIGHEST[number]; high++) {
                board.build(number, high);
                for (int i = 1; i < high; i++) {
                    command(board, "Work out the top");
                    draw(board, 395, 112);
                }
                boolean short_ = number == 1 || high < 3 || high == 3 && number < 4 || number == 2 && high == 4;
                if (short_) {
                    BigInteger value = Sum.arrow(2, BigInteger.valueOf(number), BigInteger.valueOf(high));
                    assertThat(board.describe()).startsWith("A tower of " + number + "s, " + high + " high = " + TowersBoard.commas(value));
                }
                boolean beyond = number == 2 && high == 6 || number > 2 && high == 4;
                assertThat(board.digits().isEmpty()).isEqualTo(beyond);
                assertThat(board.describe().contains("too big to write")).isEqualTo(beyond);
            }
        }
        board.build(3, 4);
        command(board, "Every digit");
        draw(board);
        assertThat(board.describe()).contains("3 to the power 7,625,597,484,987");
        board.build(4, 3);
        assertThat(board.digits()).isEqualTo(slowly(4, 256).toString()).hasSize(155);
        board.build(5, 3);
        assertThat(board.digits()).isEqualTo(slowly(5, 3125).toString()).hasSize(2185);
    }

    /** What it says about the numbers that are too big to write. */
    @Test
    void theSizesItSaysAreRight() {
        // log 2 to base 10, cut short, so what's wrong with it is less than 1 in the last place.
        BigDecimal log2 = new BigDecimal("0.30102999566398119521373889472449");
        BigDecimal digits = new BigDecimal(slowly(2, 65_536)).multiply(log2);
        assertThat(digits.toBigInteger().toString()).as("how many digits six 2s have").hasSize(19_728);
        assertThat(digits.multiply(new BigDecimal("1.000001")).toBigInteger().toString()).hasSize(19_728);
        // 1 cm each, in km, and half of the 149.6 million km to the Sun.
        double reach = 7_625_597_484_987.0 / 100_000;
        assertThat(reach / 149_600_000).isBetween(0.5, 0.52);
        int swaps = 0;
        for (int a = 1; a <= 60; a++) {
            for (int b = a + 1; b <= 60; b++) {
                if (power(a, b).equals(power(b, a))) {
                    assertThat(new int[] {a, b}).containsExactly(2, 4);
                    swaps++;
                }
            }
        }
        assertThat(swaps).as("2 and 4 are the only two up to 60").isOne();
        assertThat(power(3, 3).pow(3)).isEqualTo(power(3, 9)).isEqualTo(BigInteger.valueOf(19_683));
        assertThat(wanted(5, "The powers of 2")).isEqualTo(Fraction.of(slowly(2, 65_536).mod(BigInteger.TEN).intValue()));
        assertThat(wanted(5, "A tower of 5s")).isEqualTo(Fraction.of(5 * 5 * 5 * 5 * 5));
        assertThat(wanted(5, "What does a tower of 4s")).isEqualTo(Fraction.of(4 * 4 * 4 * 4));
        assertThat(wanted(6, "3 ↑↑ 4")).isEqualTo(new Fraction(Sum.arrow(2, BigInteger.valueOf(3), BigInteger.valueOf(3)), BigInteger.ONE));
        assertThat(wanted(6, "What is 2 ↑↑↑↑↑↑ 2")).isEqualTo(new Fraction(Sum.arrow(6, BigInteger.TWO, BigInteger.TWO), BigInteger.ONE));
    }

    // ---- part 6 -----------------------------------------------------------------------------

    @Test
    void everyStepIsTheOneBelowAgainAndAgain() {
        LadderBoard board = at(boards().get(5), 1, LadderBoard.class);
        int big = 0;
        for (int one = 1; one <= LadderBoard.FIRST; one++) {
            for (int two = 1; two <= LadderBoard.SECOND; two++) {
                for (int step = 1; step <= LadderBoard.STEPS; step++) {
                    board.climb(one, two, step);
                    draw(board, 395, 112);
                    List<String> lines = board.unfolding();
                    BigInteger value = LadderBoard.value(step, one, BigInteger.valueOf(two));
                    if (value == null) {
                        assertThat(lines).last().isEqualTo("= too big to write");
                        assertThat(board.describe()).contains("too big to write").containsAnyOf("to the power", "It's a tower of");
                        big++;
                        continue;
                    }
                    BigInteger right = step < 3 ? step == 1 ? BigInteger.valueOf(one + two) : BigInteger.valueOf(one * two)
                            : Sum.arrow(step - 2, BigInteger.valueOf(one), BigInteger.valueOf(two));
                    assertThat(value).isEqualTo(right);
                    for (String line : lines) {
                        assertThat(Sum.of(line.replace("= ", ""))).as(line).isEqualTo(new Fraction(right, BigInteger.ONE));
                    }
                }
            }
        }
        // 3 ↑↑ 4, 2 ↑↑↑ 4, 3 ↑↑↑ 3 and 3 ↑↑↑ 4.
        assertThat(big).isEqualTo(4);
        for (int step = 1; step <= LadderBoard.STEPS; step++) {
            assertThat(LadderBoard.value(step, 2, BigInteger.TWO)).as("always 4").isEqualTo(BigInteger.valueOf(4));
        }
    }

    @Test
    void aStepUnfoldsALineAtATime() {
        LadderBoard board = at(boards().get(5), 3, LadderBoard.class);
        assertThat(board.describe()).as("the answer waits until it's worked out").startsWith("3 ↑↑ 3 Step 4: Tetration. Write 3 down 3 times, with ↑ between.");
        String[] lines = {"3 ↑↑ 3", "= 3 ↑ (3 ↑ 3)", "= 3 ↑ 27", "= 7,625,597,484,987"};
        for (int i = 1; i <= 4; i++) {
            assertThat(draw(board).texts).containsExactly(java.util.Arrays.copyOf(lines, i));
            command(board, "One more line");
        }
        assertThat(draw(board).texts).as("it starts again").containsExactly("3 ↑↑ 3");
        board.show(1);
        List<String> ladder = draw(board, 510, 260).texts;
        assertThat(ladder).startsWith("… and so on, for ever", "2 ↑↑↑ 3 = 65,536", "Pentation").endsWith("2 + 3 = 5", "Adding");
        board.press(100, 260.0 / 6 * 1.5);
        assertThat(board.describe()).startsWith("2 ↑↑↑ 3 = 65,536 Step 5: Pentation");
    }

    // ---- steps and exercises ----------------------------------------------------------------

    @Test
    void eachIdeaStartsWithThePictureItTalksAbout() {
        List<LessonBoard> boards = boards();
        assertThat(boards).extracting(LessonBoard::steps).containsExactly(6, 6, 8, 7, 5, 6);
        assertThat(boards).extracting(LessonBoard::title).containsExactly("Adding", "Multiplying", "Beyond counting", "Powers", "Tetration", "The ladder");
        String[][] starts = {{"3 + 2 = 5", "3 + 3 − 1 = 5", "3 + 4 = 7", "3 + 4 = 7 = 4 + 3", "5 + 0 = 5", "(2 + 3) + 4 = 9"},
                {"3 × 4 = 12", "4 × 3 = 12", "1 × 5 = 5", "0 × 5 = 0", "3 × (4 + 2) = 18", "6 × (5 + 2) = 42"},
                {"1/2 × 1/3 = 1/6", "2/3 × 3/4 = 6/12 = 1/2", "1/2 × 3/2 = 3/4", "2 × 3/4 = 6/4 = 3/2", "3 × −2 = −6", "−3 × 2 = −6", "−3 × −2 = 6", "−1 × −2 = 2"},
                {"2³ = 2 × 2 × 2 = 8", "4³ = 4 × 4 × 4 = 64", "3² = 3 × 3 = 9", "2⁶ = 2 × 2 × 2 × 2 × 2 × 2 = 64", "2³ × 2² = 2⁵", "2⁰ = 1", "5⁰ = 1"},
                {"A tower of 2s, 3 high Next, work out 2²", "A tower of 2s, 4 high", "A tower of 3s, 3 high", "A tower of 2s, 5 high It has 19,729 digits", "A tower of 2s, 6 high"},
                {"2 × 3 = 6", "2 ↑↑ 3 = 16", "3 ↑↑ 3", "2 ↑↑↑ 2 = 4", "3 ↑↑↑ 3 = too big to write", "3 ↑↑↑ 4 = too big to write"}};
        for (int part = 0; part < 6; part++) {
            for (String start : starts[part]) {
                assertThat(boards.get(part).describe()).startsWith(start);
                boards.get(part).next();
            }
        }
    }

    @Test
    void everyExerciseCanBeAnsweredAndKeepsItsPicture() {
        for (LessonBoard board : boards()) {
            for (Level level : Level.values()) {
                assertThat(TowersInfo.WORDS.exercises(board.part()).stream().filter(each -> each.level() == level)).hasSize(3);
                for (int i = 0; i < 3; i++) {
                    board.pick(level);
                    Exercise now = board.practice().now().orElseThrow();
                    List<String> buttons = board.commands().stream().map(Command::label).toList();
                    String keys = board.keys();
                    if (!now.typed()) {
                        assertThat(buttons).as("no other view to get lost in: " + now.ask()).doesNotContain("Steps", "Cut it", "Turning round", "List", "Every digit", "Unfold");
                        board.key(Key.MOVE);
                        assertThat(board.keys()).isEqualTo(keys);
                        board.check();
                        assertThat(board.words().text()).as("not already right: " + now.ask()).startsWith("Not yet. ");
                        board.check();
                        assertThat(board.words().text()).isNotEqualTo(now.yes()).endsWith(now.why());
                    }
                    answer(board, now);
                    board.check();
                    assertThat(board.words().text()).as(now.ask()).isEqualTo(now.yes());
                    board.back();
                    assertThat(board.commands()).as("the views are back afterwards").hasSizeGreaterThan(board.part() == 2 ? 6 : 4);
                }
            }
        }
    }

    private static void answer(LessonBoard board, Exercise now) {
        String wanted = now.wanted();
        switch (now.kind()) {
            case "number", "ratio" -> board.practice().type(wanted);
            case "people" -> {
                int[] many = Stream.of(wanted.split(" ")).mapToInt(Integer::parseInt).toArray();
                int both = many[0] + many[1] - many[2];
                for (int i = 0; i < 6; i++) {
                    ((AddBoard) board).put(i, i < both ? 3 : i < many[0] ? 1 : i < many[2] ? 2 : 0);
                }
            }
            case "steps" -> ((AddBoard) board).walk(Integer.parseInt(wanted.split(" ")[0]), Integer.parseInt(wanted.split(" ")[1]));
            case "size" -> ((MultiplyBoard) board).size(5, 3);
            case "dots" -> ((MultiplyBoard) board).size(6, 2);
            case "cut" -> {
                ((MultiplyBoard) board).size(4, 7);
                ((MultiplyBoard) board).cutAfter(5);
            }
            case "sides" -> ((BeyondBoard) board).sides(3, 4, 2, 5);
            case "makes" -> ((BeyondBoard) board).sides(3, 4, 1, 3);
            case "negatives" -> ((BeyondBoard) board).multiply(-2, -3);
            case "power" -> ((PowerBoard) board).raise(3, 3);
            case "another" -> ((PowerBoard) board).raise(4, 2);
            case "joined" -> ((PowerBoard) board).join(4, 2, 1);
            case "tower" -> ((TowerBoard) board).build(Integer.parseInt(wanted.split(" ")[0]), Integer.parseInt(wanted.split(" ")[1]));
            case "climb" -> ((LadderBoard) board).climb(3, 2, 3);
            case "reach" -> ((LadderBoard) board).climb(2, 3, 4);
            default -> throw new IllegalArgumentException(now.answer());
        }
    }

    @Test
    void picturesThatAreNearlyRightArent() {
        LessonBoard multiply = boards().get(1);
        multiply.pick(Level.STRETCH);
        multiply.pick(Level.STRETCH);
        ((MultiplyBoard) multiply).size(4, 3);
        multiply.check();
        assertThat(multiply.words().text()).as("only turned round").startsWith("Not yet");
        LessonBoard beyond = boards().get(2);
        beyond.pick(Level.CHALLENGE);
        ((BeyondBoard) beyond).sides(1, 4, 1, 1);
        beyond.check();
        beyond.check();
        assertThat(beyond.words().text()).contains("Both numbers have to be less than 1");
        ((BeyondBoard) beyond).sides(2, 4, 3, 6);
        beyond.check();
        assertThat(beyond.words().text()).as("2/4 × 3/6 is 1/4 too").startsWith("That's right");
    }

    /** The answers that are typed, worked out again here. */
    @Test
    void theTypedAnswersAreRight() {
        assertThat(wanted(1, "What is 1 + 2")).isEqualTo(Fraction.of(IntStream.rangeClosed(1, 10).sum()));
        assertThat(wanted(1, "9 people")).isEqualTo(Fraction.of(9 + 7 - 4));
        int fewest = IntStream.range(0, 128).filter(a -> Integer.bitCount(a) == 4)
                .flatMap(a -> IntStream.range(0, 128).filter(b -> Integer.bitCount(b) == 3).map(b -> Integer.bitCount(a | b))).min().orElseThrow();
        assertThat(wanted(1, "A has 4")).isEqualTo(Fraction.of(fewest));
        assertThat(wanted(2, "17 × 23")).isEqualTo(Fraction.of(18 * 23));
        assertThat(17 * 23).isEqualTo(391);
        assertThat(wanted(3, "A cake")).isEqualTo(Fraction.of(5, 2).times(Fraction.of(3, 4)));
        int asked = 0;
        for (int part = 1; part <= 6; part++) {
            for (Exercise each : TowersInfo.WORDS.exercises(part)) {
                if (each.typed() && each.ask().matches("What is [\\d/ +−×()↑" + SMALL + "]+\\?.*")) {
                    assertThat(Sum.of(each.ask().substring(8, each.ask().indexOf('?')))).as(each.ask()).isEqualTo(Fraction.read(each.wanted()).orElseThrow());
                    asked++;
                }
                each.wrong().keySet().forEach(wrong -> assertThat(Fraction.read(wrong)).as(each.ask()).isPresent().isNotEqualTo(Fraction.read(each.wanted())));
            }
        }
        assertThat(asked).isGreaterThanOrEqualTo(20);
    }

    private static Fraction wanted(int part, String ask) {
        return Fraction.read(TowersInfo.WORDS.exercises(part).stream().filter(each -> each.ask().startsWith(ask)).findFirst().orElseThrow().wanted()).orElseThrow();
    }

    @Test
    void theRulesHoldForEverythingItCanShow() {
        List<Fraction> numbers = new ArrayList<>();
        for (int bottom = 1; bottom <= 4; bottom++) {
            for (int top = -6; top <= 6; top++) {
                numbers.add(Fraction.of(top, bottom));
            }
        }
        for (Fraction a : numbers) {
            assertThat(a.plus(Fraction.ZERO)).isEqualTo(a);
            assertThat(a.times(Fraction.of(1))).isEqualTo(a);
            assertThat(a.times(Fraction.ZERO)).isEqualTo(Fraction.ZERO);
            for (Fraction b : numbers) {
                assertThat(a.plus(b)).isEqualTo(b.plus(a));
                assertThat(a.times(b)).isEqualTo(b.times(a));
                for (Fraction c : numbers) {
                    assertThat(a.plus(b).plus(c)).isEqualTo(a.plus(b.plus(c)));
                    assertThat(a.times(b).times(c)).isEqualTo(a.times(b.times(c)));
                    assertThat(a.times(b.plus(c))).isEqualTo(a.times(b).plus(a.times(c)));
                }
            }
        }
    }

    @Test
    void theSharedIdeasNameItsPartsRight() {
        for (var idea : SharedIdeas.all().ideas()) {
            for (var place : idea.places()) {
                if (place.lesson().equals(TowersInfo.ID)) {
                    assertThat(place.lessonName()).isEqualTo(TowersInfo.LESSON.name());
                    assertThat(boards().get(place.part() - 1).title()).isEqualTo(place.partName());
                }
            }
        }
        assertThat(TowersInfo.LESSON.iconUrl()).isNotNull();
        assertThat(TowersInfo.LESSON.lesson().label()).isEqualTo("Mathematics, lesson 2");
    }
}

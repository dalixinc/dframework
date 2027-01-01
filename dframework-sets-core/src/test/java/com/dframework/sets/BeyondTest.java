package com.dframework.sets;

import com.dframework.learning.LessonBoard;
import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.learning.Exercise.Level;
import com.dframework.learning.Fraction;
import com.dframework.learning.LessonBoard.Key;
import com.dframework.sets.BoardTest.Recorder;
import com.dframework.sets.Equation.Solution;
import com.dframework.sets.NumberMap.Kind;
import com.dframework.sets.PlaneBoard.Point;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Parts 5 to 8: the real, algebraic, complex and infinite, and whether what they say is true. */
class BeyondTest {

    private static final double[][] SIZES = {{490, 260}, {420, 200}, {330, 200}, {405, 170}};

    private static void paint(LessonBoard board) {
        for (double[] size : SIZES) {
            board.paint(new Recorder(size[0], size[1]), size[0], size[1]);
        }
        board.paint(new Recorder(490, 260), 490, 260);
    }

    private static double tall(LessonBoard board) {
        return board.paintSide(new Recorder(300, 5000), 300, 5000);
    }

    private static ViewBoard board(int part) {
        return (ViewBoard) Board.all().get(part - 1);
    }

    // ---- every part -------------------------------------------------------------------------

    @Test
    void everyIdeaAndExerciseFits() {
        for (int part = 5; part <= 8; part++) {
            ViewBoard board = board(part);
            for (int i = 1; i <= board.steps(); i++) {
                board.show(i);
                paint(board);
                assertThat(tall(board)).as(part + "." + i + " " + board.describe()).isLessThanOrEqualTo(260);
            }
            for (Level level : Level.values()) {
                for (int i = 0; i < 3; i++) {
                    board.pick(level);
                    paint(board);
                    assertThat(tall(board)).as(board.words().title()).isLessThanOrEqualTo(260);
                }
            }
            assertThat(board.everyKeys()).hasSameSizeAs(board.everyCommands());
            for (int i = 0; i < board.everyKeys().size(); i++) {
                assertThat(board.everyKeys()).contains(board.keys());
                for (int j = 0; j < board.commands().size(); j++) {
                    if (j >= board.everyKeys().size()) {
                        board.commands().get(j).run().run();
                        paint(board);
                    }
                }
                board.key(Key.MOVE);
            }
        }
    }

    @Test
    void numbersOnlyStayInTheSmallestSetTheyAreIn() {
        for (int part = 5; part <= 7; part++) {
            ViewBoard board = board(part);
            Sorter sorter = board.sorter();
            for (String number : sorter.numbers()) {
                for (Kind kind : sorter.kinds()) {
                    board.arrange("view map | number " + number);
                    sorter.put(kind);
                    boolean home = kind == Sorter.home(number, sorter.kinds());
                    assertThat(sorter.placed(number)).isEqualTo(home);
                    String said = board.describe();
                    boolean smaller = kind.ordinal() < Sorter.home(number, sorter.kinds()).ordinal();
                    assertThat(said).contains(home ? Board.WORDS.say("because " + number) : smaller ? "Not there" : "in a smaller set too");
                    paint(board);
                    sorter.point(kind);
                    assertThat(tall(board)).as(said).isLessThanOrEqualTo(260);
                }
            }
        }
    }

    /** What the lesson says of each number, found out again where it can be. That π and e are transcendental is for a person to check. */
    @Test
    void eachNumberIsSaidToBeWhereItReallyIs() {
        for (int part = 5; part <= 7; part++) {
            for (String number : board(part).sorter().numbers()) {
                Kind said = Sorter.home(number, List.of(Kind.values()));
                Fraction value = Fraction.read(number).orElse(null);
                if (value != null) {
                    assertThat(said).as(number).isEqualTo(Kind.smallest(value));
                } else if (number.startsWith("√")) {
                    List<Solution> roots = new Equation(1, 0, -Integer.parseInt(number.substring(1))).solutions();
                    Solution root = roots.get(1);
                    assertThat(said).as(number).isEqualTo(root.rational() ? Kind.smallest(Fraction.read(root.name()).orElseThrow()) : Kind.ALGEBRAIC);
                } else {
                    assertThat(said).as(number).isEqualTo(switch (number) {
                        case "π", "e", "2π" -> Kind.REALS;
                        case "∛5" -> Kind.ALGEBRAIC;
                        case "i", "3 + 2i" -> Kind.COMPLEX;
                        case "i × i" -> Kind.smallest(Fraction.of(new Point(0, 1).times(new Point(0, 1)).re()));
                        default -> throw new AssertionError(number);
                    });
                }
            }
        }
    }

    @Test
    void numbersArePutOnTheMapByDraggingOrKeys() {
        RealBoard board = new RealBoard();
        board.arrange("view map");
        paint(board);
        double[] token = board.sorter().token("√9");
        board.press(token[0], token[1]);
        board.drag(20, 200);
        board.release(20, 200);
        assertThat(board.sorter().at(20, 200)).isEqualTo(Kind.REALS);
        assertThat(board.describe()).contains("√9 is in ℝ, but it's in a smaller set too");
        board.press(token[0], token[1]);
        board.drag(470, 200);
        board.release(470, 200);
        assertThat(board.sorter().placed("√9")).isTrue();
        assertThat(board.describe()).contains("1 of 8 in place");
        board.key(Key.RIGHT);
        for (int i = 0; i < 4; i++) {
            board.key(Key.UP);
        }
        board.key(Key.COLOUR);
        assertThat(board.sorter().placed("π")).isTrue();
        board.press(20, 200);
        assertThat(board.describe()).contains("every point on the line");
        board.commands().get(3).run().run();
        board.commands().get(4).run().run();
        assertThat(board.describe()).contains("Where does −3 belong");
    }

    // ---- part 5 -----------------------------------------------------------------------------

    @Test
    void noFractionIsEverTheSquareRootOfTwo() {
        RealBoard board = new RealBoard();
        board.arrange("view hunt");
        BigDecimal root = new BigDecimal(2).sqrt(MathContext.DECIMAL128);
        for (int bottom = 1; bottom <= RealBoard.BIGGEST; bottom++) {
            board.hunt(bottom);
            assertThat(board.miss()).isNotZero();
            BigDecimal nearest = root.multiply(new BigDecimal(bottom));
            assertThat(nearest.subtract(new BigDecimal(board.top())).abs()).as("the nearest top over " + bottom).isLessThan(new BigDecimal("0.5"));
            if (bottom < 30 || bottom > 5700) {
                String said = board.describe();
                assertThat(said).startsWith(board.top() + "/" + bottom + (new BigDecimal(board.top()).compareTo(nearest) < 0 ? " < √2" : " > √2"));
                assertThat(tall(board)).isLessThanOrEqualTo(260);
                paint(board);
            }
        }
        board.hunt(1);
        List<Integer> closer = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            board.closer();
            closer.add(board.bottom());
        }
        assertThat(closer).startsWith(2, 5, 12, 29, 70, 169, 408, 985, 2378, 5741).endsWith(5741, 5741);
        assertThat(root.toPlainString()).startsWith("1.41421356");
    }

    @Test
    void theDiagonalSwingsDownToTheLine() {
        RealBoard board = new RealBoard();
        paint(board);
        assertThat(board.describe()).contains("Swing the diagonal down");
        board.press(100, 100);
        board.drag(400, 400);
        assertThat(board.describe()).contains("The diagonal lands at √2");
        board.drag(13, 5);
        board.release(13, 5);
        assertThat(board.describe()).contains("Swing the diagonal down");
        for (int i = 0; i < RealBoard.DOWN; i++) {
            board.key(Key.RIGHT);
            paint(board);
        }
        assertThat(board.describe()).contains("The diagonal lands at √2");
    }

    // ---- part 6 -----------------------------------------------------------------------------

    @Test
    void solutionsReallySolveTheirEquations() {
        for (int a = -6; a <= 6; a++) {
            for (int b = -9; b <= 9; b++) {
                for (int c = -9; c <= 9; c++) {
                    Equation equation = new Equation(a, b, c);
                    List<Solution> solutions = equation.solutions();
                    long inside = (long) b * b - 4L * a * c;
                    assertThat(solutions).as(equation.toString()).hasSize(a == 0 ? b == 0 ? 0 : 1 : inside < 0 ? 0 : inside == 0 ? 1 : 2);
                    for (Solution each : solutions) {
                        assertThat(Math.abs(equation.at(each.roughly()))).as(equation + " " + each).isLessThan(1e-9);
                        double named = value(each.name());
                        assertThat(named).as(equation + " " + each).isCloseTo(each.roughly(), org.assertj.core.data.Offset.offset(1e-9));
                        if (each.rational()) {
                            assertThat(equation.at(Fraction.read(each.name()).orElseThrow())).isEqualTo(Fraction.ZERO);
                        }
                        long whole = Math.round(Math.sqrt(Math.max(0, inside)));
                        assertThat(each.rational()).as("rational only when the root is").isEqualTo(a == 0 || whole * whole == inside);
                    }
                    if (solutions.size() == 2) {
                        assertThat(solutions.get(0).roughly()).isLessThan(solutions.get(1).roughly());
                    }
                }
            }
        }
        assertThat(new Equation(1, -1, -1).solutions()).extracting(Solution::name).containsExactly("(1 − √5)/2", "(1 + √5)/2");
        assertThat(new Equation(1, 0, -12).solutions()).extracting(Solution::name).containsExactly("−2√3", "2√3");
        assertThat(new Equation(-2, 0, 1).solutions()).extracting(Solution::name).containsExactly("−√2/2", "√2/2");
        assertThat(new Equation(-1, 1, -3)).hasToString("−x² + x − 3 = 0");
        assertThat(new Equation(0, 0, 0)).hasToString("0 = 0");
    }

    /** Works out a name such as (1 − 2√5)/3 again, from how it's written. */
    private static double value(String name) {
        String text = name.replace('−', '-').replace(" ", "");
        double under = 1;
        int slash = text.lastIndexOf('/');
        if (slash >= 0) {
            under = Double.parseDouble(text.substring(slash + 1));
            text = text.substring(0, slash);
        }
        text = text.replace("(", "").replace(")", "");
        int root = text.indexOf('√');
        if (root < 0) {
            return Double.parseDouble(text) / under;
        }
        int sign = Math.max(text.lastIndexOf('+', root), text.lastIndexOf('-', root));
        String times = text.substring(Math.max(0, sign), root).replace("+", "");
        double many = times.isEmpty() ? 1 : times.equals("-") ? -1 : Double.parseDouble(times);
        double whole = sign > 0 ? Double.parseDouble(text.substring(0, sign)) : 0;
        return (whole + many * Math.sqrt(Double.parseDouble(text.substring(root + 1)))) / under;
    }

    @Test
    void theCurveAndThePointAreWhereTheySay() {
        EquationBoard board = new EquationBoard();
        paint(board);
        board.press(board.at(1.4), 100);
        assertThat(board.describe()).contains("At x = 1.4, the left side is −0.04");
        board.release(0, 0);
        board.press(board.at(Math.sqrt(2)), 131);
        board.drag(board.at(Math.sqrt(2)) + 2, 131);
        assertThat(board.describe()).as("on the solution itself").contains("At x = √2, the left side is exactly 0");
        board.release(0, 0);
        board.key(Key.RIGHT);
        assertThat(board.describe()).contains("At x = 1.5, the left side is 0.25");
        board.key(Key.COLOUR);
        assertThat(board.describe()).contains("At x = −√2, the left side is exactly 0");
        for (int i = 0; i < 3; i++) {
            board.key(Key.UP);
        }
        assertThat(board.describe()).startsWith("x² + 1 = 0 No real number solves it.");
        board.use(0, 0, 0);
        assertThat(board.describe()).contains("Every number solves it, so it doesn't");
        board.use(0, 0, 5);
        assertThat(board.describe()).contains("No number at all");
        for (int[] each : new int[][] {{30, 30, -30}, {-30, 29, 30}, {1, -30, 7}, {0, 1, 30}, {7, 0, -13}, {30, -1, -30}}) {
            board.use(each[0], each[1], each[2]);
            paint(board);
            assertThat(tall(board)).as(board.describe()).isLessThanOrEqualTo(260);
        }
        board.press(-50, 10);
        board.drag(900, 10);
        assertThat(board.describe()).contains("At x = 5,");
    }

    @Test
    void anEquationThatSolvesNothingIsNotTaken() {
        EquationBoard board = new EquationBoard();
        board.arrange("equation 0 0 0");
        assertThat(board.judge("solve", new String[] {"3"}).right()).as("0 = 0 doesn't count").isFalse();
        assertThat(board.judge("none", new String[0]).right()).isFalse();
        board.arrange("equation 2 -12 18");
        assertThat(board.judge("solve", new String[] {"3"}).right()).as("any equation it solves will do").isTrue();
        board.arrange("equation -2 -2 12");
        assertThat(board.judge("both", new String[] {"2", "−3"}).right()).isTrue();
    }

    // ---- part 7 -----------------------------------------------------------------------------

    @Test
    void multiplyingAddsTurnsAndMultipliesLengths() {
        Point i = new Point(0, 1);
        assertThat(i.times(i)).isEqualTo(new Point(-1, 0));
        for (int a = -4; a <= 4; a++) {
            for (int b = -4; b <= 4; b++) {
                Point z = new Point(a, b);
                assertThat(z.times(i)).as("a quarter turn").isEqualTo(new Point(-b, a));
                assertThat(z.times(i).times(i)).as("a half turn").isEqualTo(new Point(-a, -b));
                assertThat(value(z.length())).isCloseTo(Math.hypot(a, b), org.assertj.core.data.Offset.offset(1e-9));
                for (int c = -4; c <= 4; c++) {
                    for (int d = -4; d <= 4; d++) {
                        Point w = new Point(c, d);
                        Point product = z.times(w);
                        assertThat(product.re() * product.re() + product.im() * product.im()).isEqualTo((a * a + b * b) * (c * c + d * d));
                        if (product.re() != 0 || product.im() != 0) {
                            double turn = Math.atan2(b, a) + Math.atan2(d, c) - Math.atan2(product.im(), product.re());
                            assertThat(Math.cos(turn)).isCloseTo(1, org.assertj.core.data.Offset.offset(1e-9));
                        }
                    }
                }
            }
        }
        assertThat(List.of(new Point(0, 0), i, new Point(0, -1), new Point(3, -2), new Point(-3, 1), new Point(0, 4)))
                .extracting(Point::toString).containsExactly("0", "i", "−i", "3 − 2i", "−3 + i", "4i");
    }

    @Test
    void pointsMoveAndTurnAndNothingLeavesThePicture() {
        PlaneBoard board = new PlaneBoard();
        for (int a = -4; a <= 4; a++) {
            for (int b = -4; b <= 4; b++) {
                for (int turn = 0; turn <= 2; turn++) {
                    board.arrange("z " + a + " " + b + (turn == 0 ? "" : " | turn " + turn));
                    paint(board);
                }
                for (String view : new String[] {"add", "times"}) {
                    board.arrange("view " + view + " | z " + a + " " + b + " | w " + (b + 1) / 2 + " " + -a);
                    paint(board);
                    assertThat(tall(board)).as(board.describe()).isLessThanOrEqualTo(260);
                }
            }
        }
        board.arrange("z 3 1");
        paint(board);
        board.press(board.at(-2, 4)[0], board.at(-2, 4)[1]);
        assertThat(board.z()).isEqualTo(new Point(-2, 4));
        board.drag(-900, 900);
        board.release(0, 0);
        assertThat(board.z()).isEqualTo(new Point(-4, -4));
        board.key(Key.COLOUR);
        assertThat(board.describe()).startsWith("(−4 − 4i) × i = 4 − 4i").contains("quarter turn");
        board.arrange("view times | z 2 1 | w 0 1");
        paint(board);
        board.press(board.at(0, 1)[0] + 3, board.at(0, 1)[1]);
        board.drag(board.at(2, -1)[0], board.at(2, -1)[1]);
        assertThat(board.w()).isEqualTo(new Point(2, -1));
        assertThat(board.describe()).startsWith("(2 + i) × (2 − i) = 5");
        board.key(Key.COLOUR);
        board.key(Key.LEFT);
        assertThat(board.z()).isEqualTo(new Point(1, 1));
    }

    // ---- part 8 -----------------------------------------------------------------------------

    @Test
    void everyIntegerAndEveryFractionComesUpExactlyOnce() {
        Set<Integer> integers = new HashSet<>();
        for (int i = 1; i <= 2001; i++) {
            assertThat(InfinityBoard.partner(i, true)).isEqualTo(2 * i);
            assertThat(integers.add(InfinityBoard.partner(i, false))).isTrue();
        }
        for (int i = -1000; i <= 1000; i++) {
            assertThat(integers).contains(i);
        }
        assertThat(InfinityBoard.partner(9, false)).isEqualTo(-4);
        Set<Fraction> had = new HashSet<>();
        int count = 0;
        for (int sum = 2; sum <= 40; sum++) {
            int fresh = 0;
            for (int top = 1; top < sum; top++) {
                boolean first = had.add(Fraction.of(top, sum - top));
                assertThat(InfinityBoard.lowest(top, sum - top)).as("left out exactly when it's come already").isEqualTo(first);
                if (first) {
                    assertThat(InfinityBoard.place(top, sum - top)).isEqualTo(++count);
                    fresh++;
                }
            }
            if (sum == 8) {
                assertThat(fresh).as("what the exercise asks").isEqualTo(4);
            }
        }
    }

    @Test
    void theNewNumberIsNeverOnTheListAndTheLeftOutSetIsNeverGiven() {
        InfinityBoard board = new InfinityBoard();
        board.arrange("view diagonal");
        paint(board);
        java.util.Random random = new java.util.Random(7);
        for (int i = 0; i < 300; i++) {
            double[] at = board.cellAt(random.nextInt(InfinityBoard.DIGITS), random.nextInt(InfinityBoard.DIGITS));
            board.press(at[0], at[1]);
            for (int j = 0; j < InfinityBoard.DIGITS; j++) {
                assertThat(board.fresh(j)).isNotEqualTo(board.digit(j, j)).isIn(5, 6);
            }
            assertThat(board.describe()).startsWith("New: 0.");
        }
        board.arrange("view subsets");
        paint(board);
        for (int i = 0; i < 300; i++) {
            double[] at = board.cellAt(random.nextInt(InfinityBoard.MEMBERS), random.nextInt(InfinityBoard.MEMBERS));
            board.press(at[0], at[1]);
            for (int set = 0; set < InfinityBoard.MEMBERS; set++) {
                List<Integer> members = new ArrayList<>();
                for (int j = 0; j < InfinityBoard.MEMBERS; j++) {
                    if (board.isIn(set, j)) {
                        members.add(j + 1);
                    }
                }
                assertThat(board.leftOut()).isNotEqualTo(members);
            }
            assertThat(tall(board)).isLessThanOrEqualTo(260);
        }
        paint(board);
    }

    /** Every list that "Another list" gives has to work for the exercises and look like a list. */
    @Test
    void everyListToStartWithHasDifferentNumbers() {
        InfinityBoard board = new InfinityBoard();
        board.arrange("view diagonal");
        for (int list = 0; list < 7; list++) {
            Set<String> rows = new HashSet<>();
            for (int i = 0; i < InfinityBoard.DIGITS; i++) {
                StringBuilder row = new StringBuilder();
                for (int j = 0; j < InfinityBoard.DIGITS; j++) {
                    row.append(board.digit(i, j));
                }
                rows.add(row.toString());
            }
            assertThat(rows).hasSize(InfinityBoard.DIGITS);
            board.commands().get(5).run().run();
        }
        board.arrange("view subsets");
        assertThat(board.leftOut()).as("so that the last exercise has something to do").isNotEmpty();
    }

    @Test
    void thePathGoesThroughTheGridAndPairsGoOnFarther() {
        InfinityBoard board = new InfinityBoard();
        board.arrange("view grid | fraction 1 1");
        List<String> path = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            path.add(board.fraction()[0] + "/" + board.fraction()[1]);
            board.key(Key.COLOUR);
            paint(board);
        }
        assertThat(path).containsExactly("1/1", "1/2", "2/1", "1/3", "2/2", "3/1", "1/4", "2/3", "3/2");
        for (int i = 0; i < 20; i++) {
            board.commands().get(5).run().run();
        }
        assertThat(board.fraction()).containsExactly(1, 1);
        for (int top = 1; top <= InfinityBoard.TOPS; top++) {
            for (int bottom = 1; bottom <= InfinityBoard.ROWS; bottom++) {
                board.arrange("view grid | fraction " + top + " " + bottom);
                paint(board);
                assertThat(tall(board)).isLessThanOrEqualTo(260);
            }
        }
        for (String with : new String[] {"evens", "integers"}) {
            board.arrange("view pairs | with " + with);
            for (int i = 0; i < 7; i++) {
                paint(board);
                assertThat(tall(board)).isLessThanOrEqualTo(260);
                board.key(Key.COLOUR);
                board.key(Key.RIGHT);
            }
        }
        board.arrange("view map");
        for (int i = 0; i < 6; i++) {
            board.key(Key.RIGHT);
            paint(board);
            assertThat(board.describe()).contains(i < 4 ? "can be listed" : "can't be listed");
            assertThat(tall(board)).isLessThanOrEqualTo(260);
        }
    }

    // ---- the exercises ----------------------------------------------------------------------

    @Test
    void theNumbersInTheExercisesAreRight() {
        assertThat(wanted(5, "A square has sides of 3")).isEqualTo(3 * 3 + 3 * 3);
        assertThat(Fraction.read(text(5, "Is 3/2 bigger"))).contains(Fraction.of(3, 2).times(Fraction.of(3, 2)));
        int irrational = 0;
        for (int i = 1; i <= 9; i++) {
            irrational += new Equation(1, 0, -i).solutions().get(1).rational() ? 0 : 1;
        }
        assertThat(wanted(5, "How many of √1")).isEqualTo(irrational);
        assertThat(wanted(5, "√2 and √8")).isEqualTo((int) Math.sqrt(2 * 8));
        assertThat(wanted(5, "What is (3 + √2)")).isEqualTo(6);
        String[] gaps = "101001000100001000001000000100000001000000001000000000100000000001".split("1", -1);
        assertThat(gaps[2]).as("two 0s before the third 1").isEqualTo("00");
        assertThat(wanted(5, "In 0.101001")).isEqualTo(gaps[9].length());
        assertThat(List.of(10, 16, 20, 25, 27).stream().filter(i -> new Equation(1, 0, -i).solutions().get(1).rational())).hasSize((int) wanted(5, "How many of √10"));

        assertThat(wanted(6, "4 solves x²")).isEqualTo(-4);
        double x = Math.sqrt(2) + Math.sqrt(3);
        assertThat((x * x - 5) * (x * x - 5)).isCloseTo(wanted(6, "√2 + √3, squared"), org.assertj.core.data.Offset.offset(1e-9));
        assertThat(x * x * x * x - 10 * x * x + 1).isCloseTo(0, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(new Equation(0, 7, -22).solutions().get(0).roughly()).isGreaterThan(Math.PI);

        Point i = new Point(0, 1);
        assertThat(wanted(7, "What is i × i × i × i")).isEqualTo(i.times(i).times(i).times(i).re());
        assertThat(wanted(7, "What is (1 + 2i)")).isEqualTo(new Point(1, 2).plus(new Point(3, -2)).re());
        assertThat(text(7, "Put the point where (3 + i)")).isEqualTo("-1 3");
        assertThat(new Point(3, 1).times(i)).isEqualTo(new Point(-1, 3));
        assertThat(text(7, "Put the point where (2 + i)")).isEqualTo("1 3");
        assertThat(new Point(2, 1).times(new Point(1, 1))).isEqualTo(new Point(1, 3));
        assertThat(new Point(1, 1).times(new Point(1, 1))).isEqualTo(new Point(0, 2));

        assertThat(InfinityBoard.partner((int) wanted(8, "Each counting number"), true)).isEqualTo(100);
        assertThat(wanted(8, "In the list 0, 1")).isEqualTo(InfinityBoard.partner(9, false));
        assertThat(wanted(8, "A set has 5")).isEqualTo(1 << 5);
        assertThat(wanted(8, "A set has 3")).isEqualTo(1 << (1 << 3));
    }

    private static String text(int part, String ask) {
        return Board.WORDS.exercises(part).stream().filter(each -> each.ask().startsWith(ask)).findFirst().orElseThrow().wanted();
    }

    private static long wanted(int part, String ask) {
        return Long.parseLong(text(part, ask));
    }
}

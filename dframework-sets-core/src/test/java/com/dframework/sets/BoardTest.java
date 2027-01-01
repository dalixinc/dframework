package com.dframework.sets;

import com.dframework.learning.LessonBoard;
import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.learning.Exercise;
import com.dframework.learning.Exercise.Level;
import com.dframework.relativity.Pen;
import com.dframework.learning.LessonBoard.Key;
import com.dframework.learning.Shapes.Box;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Parts 1 and 2, played with as a person would, and every part's exercises answered. */
class BoardTest {

    /** A pen that keeps what was written, and checks that everything stays inside. */
    static final class Recorder implements Pen {

        final double width;
        final double height;
        final List<String> texts = new ArrayList<>();
        final List<double[]> lines = new ArrayList<>();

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
            if (!dashed) {
                lines.add(new double[] {x1, y1, x2, y2});
            }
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
        }

        @Override
        public void text(String text, double x, double y, boolean bold) {
            inside(x, y);
            inside(x + textWidth(text, bold), y);
            texts.add(text);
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

    private static Recorder paint(LessonBoard board) {
        Recorder pen = new Recorder(490, 260);
        board.paint(pen, pen.width, pen.height);
        return pen;
    }

    private static double[] middle(Box box) {
        return new double[] {box.x() + box.width() / 2, box.y() + box.height() / 2};
    }

    private static void drag(LessonBoard board, double[] from, double[] to) {
        board.press(from[0], from[1]);
        board.drag((from[0] + to[0]) / 2, (from[1] + to[1]) / 2);
        paint(board);
        board.drag(to[0], to[1]);
        board.release(to[0], to[1]);
        paint(board);
    }

    // ---- part 1 -----------------------------------------------------------------------------

    @Test
    void fruitGoesInAndOutByDraggingPressingAndKeys() {
        SetBoard board = new SetBoard();
        paint(board);
        assertThat(board.members()).containsExactly("apple", "pear");
        double[] ring = {board.ring()[0], board.ring()[1]};
        drag(board, middle(board.box(3)), ring);
        assertThat(board.members()).containsExactly("apple", "pear", "plum");
        drag(board, middle(board.box(3)), new double[] {20, 200});
        assertThat(board.members()).containsExactly("apple", "pear");
        drag(board, middle(board.box(4)), new double[] {20, 250});
        assertThat(board.members()).as("moved about outside, so still out").doesNotContain("fig");
        double[] kiwi = middle(board.box(5));
        board.press(kiwi[0], kiwi[1]);
        board.release(kiwi[0], kiwi[1]);
        assertThat(board.members()).contains("kiwi");
        board.key(Key.LEFT);
        board.key(Key.MOVE);
        assertThat(board.members()).contains("fig");
        board.press(1, 255);
        board.release(1, 255);
        assertThat(board.members()).as("nothing there").hasSize(4);
    }

    @Test
    void saysWhatIsTrueOfEverySetThatCanBeMade() {
        SetBoard board = new SetBoard();
        for (int mask = 0; mask < 64; mask++) {
            StringBuilder setup = new StringBuilder("in");
            Set<String> expected = new HashSet<>();
            String[] fruit = {"apple", "apple2", "pear", "plum", "fig", "kiwi"};
            for (int i = 0; i < 6; i++) {
                if ((mask >> i & 1) == 1) {
                    setup.append(' ').append(fruit[i]);
                    expected.add(fruit[i].replace("2", ""));
                }
            }
            for (Set<String> b : List.of(Set.<String>of(), Set.of("apple", "plum"))) {
                board.arrange(setup + " | b " + String.join(" ", b));
                assertThat(board.members()).isEqualTo(expected);
                String said = board.describe();
                assertThat(said.contains("B ⊆ A")).as(said).isEqualTo(expected.containsAll(b));
                assertThat(said.contains("B = A")).as(said).isEqualTo(expected.equals(b));
                assertThat(said.contains("apple ∈ A")).isEqualTo(expected.contains("apple"));
                assertThat(said.contains("empty set")).isEqualTo(expected.isEmpty());
                assertThat(said.contains("still the same set")).isEqualTo((mask & 3) == 3);
                Recorder pen = paint(board);
                assertThat(pen.texts).filteredOn("apple"::equals).hasSize(2);
                for (int i = 0; i < 6; i++) {
                    double[] at = middle(board.box(i));
                    double from = Math.hypot(at[0] - board.ring()[0], at[1] - board.ring()[1]);
                    assertThat(from < board.ring()[2]).isEqualTo((mask >> i & 1) == 1);
                    for (int j = 0; j < i; j++) {
                        assertThat(board.box(i).meets(board.box(j), 0)).as("fruit %s and %s apart in %s", i, j, setup).isFalse();
                    }
                }
            }
        }
    }

    @Test
    void anotherOrderIsAlwaysDifferentAndNeverChangesTheSet() {
        SetBoard board = new SetBoard();
        board.arrange("in apple pear plum fig");
        for (int i = 0; i < 7; i++) {
            Set<String> was = board.members();
            board.commands().get(0).run().run();
            assertThat(board.members()).isEqualTo(was);
            assertThat(board.lines().get(2).text()).contains("the same set too").doesNotContain("{apple, pear, plum, fig}");
        }
        board.commands().get(1).run().run();
        assertThat(board.describe()).contains("A = { }");
    }

    // ---- part 2 -----------------------------------------------------------------------------

    @Test
    void peopleGoWhereTheyArePutAndPartsAreColouredByPressing() {
        VennBoard board = new VennBoard();
        for (int circles = 2; circles <= 3; circles++) {
            board.arrange("circles " + circles);
            paint(board);
            for (int part = 0; part < Venn.parts(circles); part++) {
                Box place = board.shape().slots(part, 1).get(0);
                double[] to = middle(place);
                drag(board, middle(board.box(5)), to);
                assertThat(board.where(5)).isEqualTo(part);
            }
            for (int part = 0; part < Venn.parts(circles); part++) {
                double[] free = free(board, part);
                board.press(free[0], free[1]);
                board.release(free[0], free[1]);
                assertThat(board.colours()).isEqualTo(1 << part);
                board.press(free[0], free[1]);
                board.release(free[0], free[1]);
                assertThat(board.colours()).isZero();
            }
        }
    }

    /** Somewhere in a part with nobody there. */
    private static double[] free(VennBoard board, int part) {
        for (double y = 6; y < 254; y += 2) {
            for (double x = 6; x < 484; x += 2) {
                double px = x;
                double py = y;
                if (board.shape().part(x, y) == part && java.util.stream.IntStream.range(0, 6).noneMatch(i -> board.box(i).has(px, py))) {
                    return new double[] {x, y};
                }
            }
        }
        throw new AssertionError("No room in " + part);
    }

    @Test
    void keysDoEverythingDraggingDoes() {
        VennBoard board = new VennBoard();
        board.arrange("circles 3");
        board.key(Key.RIGHT);
        for (int part = 0; part < 8; part++) {
            board.key(Key.DOWN);
            board.key(Key.MOVE);
            assertThat(board.where(1)).isEqualTo(part);
            board.key(Key.COLOUR);
            assertThat(board.colours()).isEqualTo((2 << part) - 1);
        }
        board.key(Key.UP);
        board.key(Key.COLOUR);
        assertThat(board.colours()).isEqualTo(255 & ~(1 << 6));
    }

    @Test
    void onlyWhatIsColouredIsHatched() {
        VennBoard board = new VennBoard();
        for (int circles = 2; circles <= 3; circles++) {
            for (int colours = 0; colours <= Venn.all(circles); colours++) {
                board.arrange("circles " + circles + " | colour " + Venn.name(colours, circles).text());
                Recorder pen = paint(board);
                Set<Integer> hatched = new HashSet<>();
                for (double[] line : pen.lines) {
                    for (double t = 0.02; t < 1; t += 0.12) {
                        hatched.add(board.shape().part(line[0] + (line[2] - line[0]) * t, line[1] + (line[3] - line[1]) * t));
                    }
                }
                int found = hatched.stream().mapToInt(part -> 1 << part).sum();
                assertThat(found).isEqualTo(colours);
            }
        }
    }

    @Test
    void everyoneFitsInAnyPart() {
        VennBoard board = new VennBoard();
        for (int circles = 2; circles <= 3; circles++) {
            for (int part = 0; part < Venn.parts(circles); part++) {
                board.arrange("circles " + circles);
                paint(board);
                for (int i = 0; i < 6; i++) {
                    board.put(i, part);
                }
                paint(board);
                Set<Box> places = new HashSet<>();
                for (int i = 0; i < 6; i++) {
                    double[] at = middle(board.box(i));
                    assertThat(board.shape().part(at[0], at[1])).isEqualTo(part);
                    places.add(board.box(i));
                }
                assertThat(places).as("%s rings, part %s", circles, part).hasSize(6);
            }
        }
    }

    // ---- steps and exercises ----------------------------------------------------------------

    @Test
    void eachIdeaStartsWithThePictureItTalksAbout() {
        List<LessonBoard> boards = Board.all();
        assertThat(boards).extracting(LessonBoard::steps).containsExactly(7, 8, 7, 9, 7, 8, 9, 10);
        VennBoard venn = (VennBoard) boards.get(1);
        String[] coloured = {"∅", "A ∩ B", "A ∪ B", "A ∖ B", "A′", "(A ∖ B) ∪ (B ∖ A)", "(A ∪ B)′", "A ∩ B ∩ C"};
        for (int i = 0; i < 8; i++) {
            assertThat(venn.step()).isEqualTo(i + 1);
            assertThat(venn.colours()).isEqualTo(Venn.read(coloured[i], venn.circles()));
            assertThat(venn.canGoOn()).isEqualTo(i < 7);
            venn.next();
        }
        venn.pick(Level.START);
        assertThat(venn.words().title()).startsWith("Colour everyone");
        venn.back();
        assertThat(venn.step()).as("back from the exercise to the same idea").isEqualTo(8);
        venn.put(0, 0);
        venn.reset();
        assertThat(venn.step()).isEqualTo(1);
        assertThat(venn.where(0)).isEqualTo(1);
    }

    @Test
    void everyExerciseCanBeAnswered() {
        for (LessonBoard board : Board.all()) {
            for (Level level : Level.values()) {
                assertThat(Board.WORDS.exercises(board.part()).stream().filter(each -> each.level() == level)).hasSize(3);
                for (int i = 0; i < 3; i++) {
                    board.pick(level);
                    Exercise now = board.practice().now().orElseThrow();
                    if (!now.typed()) {
                        board.check();
                        assertThat(board.words().text()).as("not already right: " + now.ask()).startsWith("Not yet. ");
                    }
                    answer(board, now);
                    board.check();
                    assertThat(board.words().text()).as(now.ask()).isEqualTo(now.yes());
                }
            }
        }
    }

    private static void answer(LessonBoard board, Exercise now) {
        switch (now.kind()) {
            case "number", "ratio" -> board.practice().type(now.wanted());
            case "decimal" -> board.practice().type("0.625");
            case "name" -> board.practice().type("4/6");
            case "between" -> board.practice().type("0.4");
            case "walk" -> {
                String[] walk = now.wanted().split(" ");
                ((CountBoard) board).walk(Integer.parseInt(walk[0]), Integer.parseInt(walk[0]) + Integer.parseInt(walk[1]));
            }
            case "zero" -> ((CountBoard) board).walk(5, 0);
            case "point" -> ((FractionBoard) board).set(3, 2);
            case "size" -> ((SetBoard) board).arrange("in fig plum");
            case "set" -> ((SetBoard) board).arrange(("in " + now.wanted()).strip());
            case "inside" -> List.of("apple", "pear", "fig").forEach(each -> ((SetBoard) board).move(List.of("apple", "apple", "pear", "plum", "fig").indexOf(each)));
            case "region" -> {
                int wanted = Venn.read(now.wanted(), ((VennBoard) board).circles());
                for (int part = 0; part < 8; part++) {
                    if ((wanted >> part & 1) == 1) {
                        ((VennBoard) board).colour(part);
                    }
                }
            }
            case "put" -> ((VennBoard) board).put(4, 2);
            case "sort" -> {
                Sorter sorter = ((ViewBoard) board).sorter();
                sorter.choose(now.wanted());
                sorter.put(Sorter.home(now.wanted(), sorter.kinds()));
            }
            case "hunt" -> ((RealBoard) board).hunt(29);
            case "solve" -> {
                int[] solved = java.util.Map.of("3", new int[] {0, 1, -3}, "2/3", new int[] {0, 3, -2}, "√7", new int[] {1, 0, -7},
                        "1 + √2", new int[] {1, -2, -1}).get(now.wanted());
                ((EquationBoard) board).use(solved[0], solved[1], solved[2]);
            }
            case "both" -> ((EquationBoard) board).use(1, 1, -6);
            case "none" -> ((EquationBoard) board).use(1, 0, 1);
            case "at" -> {
                int[] to = java.util.Arrays.stream(now.wanted().split(" ")).mapToInt(Integer::parseInt).toArray();
                ((PlaneBoard) board).go(to[0], to[1]);
            }
            case "square" -> ((PlaneBoard) board).go(-1, -1);
            case "product" -> {
                ((PlaneBoard) board).pick(true);
                ((PlaneBoard) board).go(2, -1);
            }
            case "new" -> {
                for (int i = 0; i < 3; i++) {
                    while (((InfinityBoard) board).digit(i, i) != 5) {
                        ((InfinityBoard) board).change(i, i);
                    }
                }
            }
            case "leftout" -> ((InfinityBoard) board).leftOut().forEach(each -> ((InfinityBoard) board).change(each - 1, each - 1));
            default -> throw new AssertionError(now.answer());
        }
    }

    @Test
    void anExerciseKeepsTheRingsItStartsWith() {
        VennBoard board = new VennBoard();
        List<List<String>> every = board.everyCommands();
        assertThat(every.get(0)).startsWith("Two rings", "Three rings");
        for (Level level : Level.values()) {
            for (int i = 0; i < 3; i++) {
                board.pick(level);
                int circles = board.circles();
                assertThat(board.commands()).extracting(Board.Command::label).doesNotContain("Two rings", "Three rings").contains("A ∩ B");
                for (int each = 0; each < board.commands().size(); each++) {
                    board.commands().get(each).run().run();
                    assertThat(board.circles()).isEqualTo(circles);
                }
                assertThat(board.everyCommands()).as("the room kept for the buttons").isEqualTo(every);
            }
        }
        board.back();
        board.commands().get(1).run().run();
        assertThat(board.circles()).isEqualTo(3);
        board.commands().get(0).run().run();
        assertThat(board.circles()).isEqualTo(2);
    }

    @Test
    void aWrongColouringIsToldWhyItIsWrong() {
        for (Exercise each : Board.WORDS.exercises(2)) {
            if (each.kind().equals("region")) {
                for (Map.Entry<String, String> wrong : each.wrong().entrySet()) {
                    VennBoard board = new VennBoard();
                    do {
                        board.pick(each.level());
                    } while (board.practice().now().orElseThrow() != each);
                    int circles = board.circles();
                    assertThat(Venn.read(wrong.getKey(), circles)).as(each.ask()).isNotEqualTo(Venn.read(each.wanted(), circles));
                    for (int part = 0; part < Venn.parts(circles); part++) {
                        if ((Venn.read(wrong.getKey(), circles) >> part & 1) == 1) {
                            board.colour(part);
                        }
                    }
                    board.check();
                    board.check();
                    assertThat(board.words().text()).isEqualTo(wrong.getValue() + " " + each.why());
                }
            }
        }
        SetBoard two = new SetBoard();
        two.pick(Level.START);
        two.move(0);
        two.move(1);
        two.check();
        two.check();
        assertThat(two.words().text()).startsWith("Two apples are only one member");
    }

    @Test
    void theNumbersInTheExercisesAreRight() {
        assertThat(number(1, "How many members does {apple, apple, pear, apple}")).isEqualTo(new HashSet<>(List.of("apple", "apple", "pear", "apple")).size());
        assertThat(number(1, "How many subsets does {apple, pear, plum}")).isEqualTo(subsets(Set.of("apple", "pear", "plum")).size());
        assertThat(number(1, "A set has five members")).isEqualTo(subsets(Set.of("a", "b", "c", "d", "e")).size());
        assertThat(number(1, "The set {∅}")).isEqualTo(Set.of(Set.of()).size());
        VennBoard board = new VennBoard();
        int[] counts = new int[3];
        for (int i = 0; i < 6; i++) {
            counts[0] += board.where(i) & 1;
            counts[1] += board.where(i) >> 1 & 1;
            counts[2] += board.where(i) == 0 ? 0 : 1;
        }
        assertThat(counts).as("4 like tea and 3 like coffee, as the question says").containsExactly(4, 3, number(2, "A has 4 members"));
    }

    private static int number(int part, String ask) {
        return Integer.parseInt(Board.WORDS.exercises(part).stream().filter(each -> each.ask().startsWith(ask)).findFirst().orElseThrow().wanted());
    }

    private static Set<Set<String>> subsets(Set<String> of) {
        Set<Set<String>> all = new HashSet<>(Set.of(Set.of()));
        for (String each : of) {
            for (Set<String> one : List.copyOf(all)) {
                Set<String> more = new HashSet<>(one);
                more.add(each);
                all.add(more);
            }
        }
        return all;
    }

    @Test
    void whatIsBesideThePictureFitsForEveryColouring() {
        VennBoard board = new VennBoard();
        double most = 0;
        for (int circles = 2; circles <= 3; circles++) {
            for (int colours = 0; colours <= Venn.all(circles); colours++) {
                board.arrange("circles " + circles + " | colour " + Venn.name(colours, circles).text());
                Recorder pen = new Recorder(300, 2000);
                String before = board.lines().get(board.lines().size() - 2).text();
                most = Math.max(most, board.paintSide(pen, 300, 260));
                assertThat(String.join(" ", pen.texts)).as("only the line about the chosen person may be left out").contains(last(before));
            }
        }
        assertThat(most).as("the tallest").isLessThanOrEqualTo(260);
    }

    /** The end of a line, however it was wrapped. */
    private static String last(String text) {
        return text.substring(text.lastIndexOf(' ') + 1);
    }

    @Test
    void howItWorksHasItsSections() {
        assertThat(Board.background()).hasSize(12).allSatisfy(section -> assertThat(section.parts()).isNotEmpty());
    }
}

package com.dframework.spring;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Spring and Spring Boot's tour: its four parts, each a picture of boxes, frames and links, and the steps through
 * it. Each step lights up some of the picture and moves a dot along one link, carrying a request or a piece of
 * data.
 *
 * <p>The tour is in {@code tour.txt} beside this class, which DFramework Web reads too; the file says its own
 * format. {@link #parse} checks it: every name is known, every box is on the grid and has a cell to itself, and
 * every move is along a link.
 */
public final class SpringTour {

    /** One box in a part's picture, in a cell of its grid. Outside boxes are outside the application. */
    public record Box(String id, int column, int row, boolean outside, String name, String note) {
    }

    /** A dashed frame around a block of cells, with a title: such as the application context. */
    public record Frame(String id, int firstColumn, int firstRow, int lastColumn, int lastRow, String title) {
    }

    /** A line between two boxes. */
    public record Link(String from, String to) {

        public boolean joins(String a, String b) {
            return from.equals(a) && to.equals(b) || from.equals(b) && to.equals(a);
        }
    }

    /** The dot moving along a link, from one box to the other, and what it carries. */
    public record Move(String from, String to, String what) {
    }

    /** A step: its title, what lights up, the move if any, a line of code if any, and what it says. */
    public record Step(String title, Set<String> lit, Optional<Move> move, Optional<String> code, String text) {

        public Step {
            lit = Set.copyOf(lit);
        }

        public boolean lights(String id) {
            return lit.contains(id);
        }
    }

    /** One part of the tour: a picture on a grid, and its steps. */
    public record Part(String id, String title, String summary, int columns, int rows, List<Box> boxes,
            List<Frame> frames, List<Link> links, List<Step> steps) {

        public Part {
            boxes = List.copyOf(boxes);
            frames = List.copyOf(frames);
            links = List.copyOf(links);
            steps = List.copyOf(steps);
        }

        public Box box(String boxId) {
            return boxes.stream().filter(b -> b.id().equals(boxId)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("No box " + boxId + " in " + id));
        }

        public Step step(int index) {
            return steps.get(index);
        }
    }

    private static final String FILE = "tour.txt";

    private static List<Part> parts;

    private SpringTour() {
    }

    /** The tour's parts, in order: Spring, Spring Boot, a stream and a task. */
    public static synchronized List<Part> parts() {
        if (parts == null) {
            parts = parse(read());
        }
        return parts;
    }

    /** The tour's file, as it is. */
    public static String read() {
        try (InputStream in = SpringTour.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " is missing from Spring and Spring Boot's jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The parts in {@code text}, checked. A mistake throws, naming its line. */
    public static List<Part> parse(String text) {
        List<Part> found = new ArrayList<>();
        PartBuilder part = null;
        StepBuilder step = null;
        String[] lines = text.split("\r?\n", -1);
        for (int n = 0; n < lines.length; n++) {
            String line = lines[n].strip();
            int number = n + 1;
            if (line.isEmpty() || line.startsWith("//")) {
                continue;
            }
            int space = line.indexOf(' ');
            String word = space < 0 ? line : line.substring(0, space);
            String rest = space < 0 ? "" : line.substring(space + 1).strip();
            try {
                if (word.equals("part")) {
                    if (part != null) {
                        found.add(part.build(step));
                    }
                    String[] fields = fields(rest, 3);
                    part = new PartBuilder(fields[0], fields[1], fields[2]);
                    step = null;
                    continue;
                }
                if (part == null) {
                    throw new IllegalArgumentException("comes before the first part");
                }
                switch (word) {
                    case "grid" -> {
                        String[] size = rest.split(" +");
                        part.columns = Integer.parseInt(size[0]);
                        part.rows = Integer.parseInt(size[1]);
                    }
                    case "box" -> part.box(rest);
                    case "frame" -> part.frame(rest);
                    case "link" -> {
                        String[] ends = rest.split(" +");
                        if (ends.length != 2) {
                            throw new IllegalArgumentException("a link joins two boxes");
                        }
                        part.links.add(new Link(part.known(ends[0]), part.known(ends[1])));
                    }
                    case "step" -> {
                        if (step != null) {
                            part.steps.add(step.build(part));
                        }
                        step = new StepBuilder(rest);
                    }
                    case "lit", "move", "code", "say" -> {
                        if (step == null) {
                            throw new IllegalArgumentException("comes before the part's first step");
                        }
                        step.add(word, rest, part);
                    }
                    default -> throw new IllegalArgumentException("isn't a word the tour knows: " + word);
                }
            } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
                throw new IllegalArgumentException("tour.txt, line " + number + ": " + e.getMessage(), e);
            }
        }
        if (part != null) {
            found.add(part.build(step));
        }
        if (found.isEmpty()) {
            throw new IllegalArgumentException("tour.txt has no parts");
        }
        return List.copyOf(found);
    }

    private static String[] fields(String text, int count) {
        String[] fields = text.split(" \\| ", count);
        if (fields.length != count) {
            throw new IllegalArgumentException("needs " + count + " parts between |s");
        }
        for (int i = 0; i < count; i++) {
            fields[i] = fields[i].strip();
        }
        return fields;
    }

    private static final class PartBuilder {
        final String id;
        final String title;
        final String summary;
        int columns;
        int rows;
        final Map<String, Box> boxes = new LinkedHashMap<>();
        final Map<String, Frame> frames = new LinkedHashMap<>();
        final List<Link> links = new ArrayList<>();
        final List<Step> steps = new ArrayList<>();

        PartBuilder(String id, String title, String summary) {
            this.id = id;
            this.title = title;
            this.summary = summary;
        }

        void box(String text) {
            String[] fields = fields(text, 3);
            String[] where = fields[0].split(" +");
            String boxId = where[0];
            int column = Integer.parseInt(where[1]);
            int row = Integer.parseInt(where[2]);
            boolean outside = where.length > 3 && where[3].equals("outside");
            if (column < 0 || column >= columns || row < 0 || row >= rows) {
                throw new IllegalArgumentException(boxId + " is off the grid");
            }
            for (Box other : boxes.values()) {
                if (other.column() == column && other.row() == row) {
                    throw new IllegalArgumentException(boxId + " is in the same cell as " + other.id());
                }
            }
            unique(boxId);
            boxes.put(boxId, new Box(boxId, column, row, outside, fields[1], fields[2]));
        }

        void frame(String text) {
            String[] fields = fields(text, 2);
            String[] where = fields[0].split(" +");
            Frame frame = new Frame(where[0], Integer.parseInt(where[1]), Integer.parseInt(where[2]),
                    Integer.parseInt(where[3]), Integer.parseInt(where[4]), fields[1]);
            if (frame.firstColumn() < 0 || frame.lastColumn() >= columns || frame.firstRow() < 0
                    || frame.lastRow() >= rows || frame.firstColumn() > frame.lastColumn()
                    || frame.firstRow() > frame.lastRow()) {
                throw new IllegalArgumentException(frame.id() + " is off the grid");
            }
            unique(frame.id());
            frames.put(frame.id(), frame);
        }

        void unique(String name) {
            if (boxes.containsKey(name) || frames.containsKey(name)) {
                throw new IllegalArgumentException(name + " is named twice");
            }
        }

        String known(String boxId) {
            if (!boxes.containsKey(boxId)) {
                throw new IllegalArgumentException("there's no box " + boxId);
            }
            return boxId;
        }

        Part build(StepBuilder last) {
            if (last != null) {
                steps.add(last.build(this));
            }
            if (columns <= 0 || rows <= 0) {
                throw new IllegalArgumentException("part " + id + " has no grid");
            }
            if (steps.isEmpty()) {
                throw new IllegalArgumentException("part " + id + " has no steps");
            }
            return new Part(id, title, summary, columns, rows, new ArrayList<>(boxes.values()),
                    new ArrayList<>(frames.values()), links, steps);
        }
    }

    private static final class StepBuilder {
        final String title;
        final Set<String> lit = new LinkedHashSet<>();
        Move move;
        String code;
        final StringBuilder text = new StringBuilder();

        StepBuilder(String title) {
            if (title.isEmpty()) {
                throw new IllegalArgumentException("a step needs a title");
            }
            this.title = title;
        }

        void add(String word, String rest, PartBuilder part) {
            switch (word) {
                case "lit" -> {
                    for (String name : rest.split(" +")) {
                        if (!part.boxes.containsKey(name) && !part.frames.containsKey(name)) {
                            throw new IllegalArgumentException("there's nothing called " + name + " to light");
                        }
                        lit.add(name);
                    }
                }
                case "move" -> {
                    String[] fields = rest.split(" \\| ", 2);
                    String[] ends = fields[0].strip().split(" +");
                    if (ends.length != 2 || fields.length != 2) {
                        throw new IllegalArgumentException("a move is from a box to a box | what it carries");
                    }
                    String from = part.known(ends[0]);
                    String to = part.known(ends[1]);
                    if (part.links.stream().noneMatch(l -> l.joins(from, to))) {
                        throw new IllegalArgumentException("there's no link between " + from + " and " + to);
                    }
                    move = new Move(from, to, fields[1].strip());
                }
                case "code" -> code = rest;
                default -> text.append(text.isEmpty() ? "" : " ").append(rest);
            }
        }

        Step build(PartBuilder part) {
            if (text.isEmpty()) {
                throw new IllegalArgumentException("step \"" + title + "\" in " + part.id + " says nothing");
            }
            return new Step(title, lit, Optional.ofNullable(move), Optional.ofNullable(code), text.toString());
        }
    }

    /** The part called {@code id}. */
    public static Part part(String id) {
        return parts().stream().filter(p -> Objects.equals(p.id(), id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No part " + id));
    }
}

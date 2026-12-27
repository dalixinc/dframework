package com.dframework.dvisualiser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * What's on DVisualiser's screen: the equations one under another, the values of their letters, and the range of x. The
 * Swing and JavaFX Cartridges show it and tell it what's typed, and a web version can do the same. Use it from one thread.
 */
public final class Sheet {

    /** What a letter is worth until it's given a value. */
    private static final double USUAL_VALUE = 1;
    /** Further from zero than this, the numbers on the axis run out of digits. */
    private static final double FURTHEST = 1e9;

    /** One equation, as it's typed, with its colour. */
    public final class Line {

        private String text;
        private final int colour;
        private boolean shown = true;
        private Equation equation;
        private String problem = "";

        private Line(String text, int colour) {
            this.colour = colour;
            setText(text);
        }

        public String text() {
            return text;
        }

        /** Changes the equation. If it can't be read, {@link #problem} says why, and the others are still drawn. */
        public void setText(String typed) {
            text = typed;
            equation = null;
            problem = "";
            if (typed.isBlank()) {
                return;
            }
            try {
                equation = Equation.read(typed);
            } catch (EquationException e) {
                problem = e.getMessage();
            }
        }

        /** Its number in the {@link Palette}. */
        public int colour() {
            return colour;
        }

        public boolean isShown() {
            return shown;
        }

        /** Hides it from the graph and the legend, or shows it again. */
        public void setShown(boolean show) {
            shown = show;
        }

        /** Why it isn't on the graph, or empty if it is, or if there's nothing typed. */
        public String problem() {
            return problem;
        }
    }

    /** A letter's box: what's typed in it, and the last number that was. */
    private static final class Value {
        private String text = "1";
        private double number = USUAL_VALUE;
        private String problem = "";
    }

    private static final String NOWHERE = "It has no value anywhere in this range of x.";

    private final List<Line> lines = new ArrayList<>();
    private final Map<String, Value> values = new LinkedHashMap<>();
    private String from = "";
    private String to = "";
    private Range range;
    private String rangeProblem = "";

    /** An empty one. */
    public Sheet() {
        // Nothing on it until an equation is added.
    }

    /** The equations, in order. */
    public List<Line> lines() {
        return List.copyOf(lines);
    }

    /** Adds an equation at the end, in a colour no other has, while there are any left. */
    public Line add(String text) {
        int colour = 0;
        while (colour < Palette.size() && taken(colour)) {
            colour++;
        }
        Line line = new Line(text, colour < Palette.size() ? colour : lines.size() % Palette.size());
        lines.add(line);
        return line;
    }

    private boolean taken(int colour) {
        return lines.stream().anyMatch(line -> line.colour == colour);
    }

    public void remove(Line line) {
        lines.remove(line);
    }

    /** The letters that need a value, in order, from every equation that can be read, hidden or not. */
    public SortedSet<String> letters() {
        SortedSet<String> letters = new TreeSet<>();
        lines.stream().filter(line -> line.equation != null).forEach(line -> letters.addAll(line.equation.letters()));
        return letters;
    }

    /** What's typed in this letter's box. It keeps it if the letter goes and comes back. */
    public String letterText(String letter) {
        return value(letter).text;
    }

    /** Changes a letter's value, in every equation that has it. What can't be read leaves the last value as it was. */
    public void setLetter(String letter, String typed) {
        Value value = value(letter);
        value.text = typed;
        value.problem = "";
        try {
            value.number = Equation.number(typed);
        } catch (EquationException e) {
            value.problem = e.getMessage();
        }
    }

    /** What's wrong with what's typed for this letter, or empty. */
    public String letterProblem(String letter) {
        return value(letter).problem;
    }

    private Value value(String letter) {
        return values.computeIfAbsent(letter, any -> new Value());
    }

    public String from() {
        return from;
    }

    public String to() {
        return to;
    }

    /** Sets the range of x as it's typed. With both ends empty, the graph chooses one that shows the curves. */
    public void setRange(String fromTyped, String toTyped) {
        from = fromTyped;
        to = toTyped;
        range = null;
        rangeProblem = "";
        if (from.isBlank() && to.isBlank()) {
            return;
        }
        if (from.isBlank() || to.isBlank()) {
            rangeProblem = "Type both ends, or neither to have the range chosen.";
            return;
        }
        try {
            double low = Equation.number(from);
            double high = Equation.number(to);
            if (low >= high) {
                rangeProblem = "The first number has to be less than the second.";
            } else if (Math.abs(low) > FURTHEST || Math.abs(high) > FURTHEST) {
                rangeProblem = "That's too far from zero to draw.";
            } else if (high - low < 1e-9 * Math.max(1, Math.max(Math.abs(low), Math.abs(high)))) {
                rangeProblem = "Those are too close together to draw.";
            } else {
                range = new Range(low, high);
            }
        } catch (EquationException e) {
            rangeProblem = e.getMessage();
        }
    }

    /** What's wrong with the range that's typed, or empty. Until it's right, the graph chooses one. */
    public String rangeProblem() {
        return rangeProblem;
    }

    /** Works out the graph of what's here now, and notes beside an equation if there's nothing of it to see. */
    public Graph graph() {
        List<Line> drawn = lines.stream().filter(line -> line.shown && line.equation != null).toList();
        Map<String, Double> numbers = new LinkedHashMap<>();
        letters().forEach(letter -> numbers.put(letter, value(letter).number));
        Graph graph = Graph.of(drawn.stream().map(line -> new Graph.Plot(line.equation, line.colour)).toList(), numbers, range);
        lines.stream().filter(line -> line.equation != null).forEach(line -> line.problem = "");
        for (int i = 0; i < drawn.size(); i++) {
            if (graph.curves().get(i).pieces().isEmpty()) {
                drawn.get(i).problem = NOWHERE;
            }
        }
        return graph;
    }
}

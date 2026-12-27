package com.dframework.dvisualiser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * What's on DVisualiser's screen: the equations one under another, the values of their letters, and the ranges of x and
 * y. The Swing and JavaFX Cartridges and the web server tell it what's typed and show what it says. Use it from one thread.
 */
public final class Sheet {

    /** What a letter is worth until it's given a value. */
    private static final double USUAL_VALUE = 1;
    /** Further from zero than this, there's no telling the places along x apart. */
    private static final double FURTHEST_X = 1e9;
    /** Curves grow fast, so y can go much further: x^3 is 1e27 at the end of x. */
    private static final double FURTHEST_Y = 1e100;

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
    private static final String OUTSIDE = "All of it is above or below this range of y.";

    private final List<Line> lines = new ArrayList<>();
    private final Map<String, Value> values = new LinkedHashMap<>();
    private final Bounds x = new Bounds(FURTHEST_X);
    private final Bounds y = new Bounds(FURTHEST_Y);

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
        return add(text, colour < Palette.size() ? colour : lines.size() % Palette.size());
    }

    /** Adds an equation at the end, in this colour of the {@link Palette}. */
    public Line add(String text, int colour) {
        Line line = new Line(text, Math.floorMod(colour, Palette.size()));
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

    /** The range of x. */
    public Bounds x() {
        return x;
    }

    /** The range of y. */
    public Bounds y() {
        return y;
    }

    /** Works out the graph of what's here now, and notes beside an equation if there's nothing of it to see. */
    public Graph graph() {
        List<Line> drawn = lines.stream().filter(line -> line.shown && line.equation != null).toList();
        Map<String, Double> numbers = new LinkedHashMap<>();
        letters().forEach(letter -> numbers.put(letter, value(letter).number));
        Graph graph = Graph.of(drawn.stream().map(line -> new Graph.Plot(line.equation, line.colour)).toList(), numbers,
                x.range(), y.range());
        lines.stream().filter(line -> line.equation != null).forEach(line -> line.problem = "");
        for (int i = 0; i < drawn.size(); i++) {
            Curve curve = graph.curves().get(i);
            if (curve.pieces().isEmpty()) {
                drawn.get(i).problem = NOWHERE;
            } else if (!curve.reaches(graph.y())) {
                drawn.get(i).problem = OUTSIDE;
            }
        }
        return graph;
    }
}

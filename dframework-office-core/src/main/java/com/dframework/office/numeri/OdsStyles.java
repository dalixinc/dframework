package com.dframework.office.numeri;

import com.dframework.office.numeri.CellFormat.Align;
import com.dframework.office.numeri.CellFormat.Borders;
import com.dframework.office.numeri.CellFormat.Edge;
import com.dframework.office.numeri.CellFormat.Weight;
import com.dframework.office.numeri.NumberFormat.Kind;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/** The styles in an OpenDocument file. What DNumeri can't keep is only counted for a style that's used. */
final class OdsStyles {

    /** The start of the name of a style that shows a formula's result in the way that suits it, and wasn't chosen by anyone. */
    static final String BY_ITSELF = "auto-";
    static final String DEFAULT = "Default";

    /** A style as it's written. */
    private static final class Style {
        private String parent;
        private String data;
        /** What it says, by attribute. */
        private final Map<String, String> says = new HashMap<>();
        private boolean conditional;
    }

    /** What a style comes to. */
    record Look(CellFormat format, Set<NotKept> lost) {
    }

    private record Data(NumberFormat format, boolean exact) {
    }

    private final Map<String, Style> cells = new HashMap<>();
    private final Map<String, Data> data = new HashMap<>();
    private final Map<String, Look> looks = new HashMap<>();
    private final Map<String, Double> widths = new HashMap<>();
    private final Map<String, Double> heights = new HashMap<>();
    private final Set<String> hidden = new HashSet<>();

    /** Reads one, if this is where one starts. */
    void read(XMLStreamReader xml) throws XMLStreamException {
        String prefix = Ods.space(xml);
        String name = xml.getLocalName();
        if (prefix.equals("style") && name.equals("style")) {
            style(xml);
        } else if (prefix.equals("number") && name.endsWith("-style")) {
            data(xml);
        }
    }

    private void style(XMLStreamReader xml) throws XMLStreamException {
        String name = Ods.attribute(xml, "style", "name");
        String family = Ods.attribute(xml, "style", "family");
        Style style = new Style();
        style.parent = Ods.attribute(xml, "style", "parent-style-name");
        style.data = Ods.attribute(xml, "style", "data-style-name");
        int depth = 1;
        while (depth > 0) {
            int event = Ods.next(xml);
            if (event == XMLStreamReader.END_ELEMENT) {
                depth--;
            } else if (event == XMLStreamReader.START_ELEMENT) {
                depth++;
                if (depth == 2) {
                    style.conditional |= xml.getLocalName().equals("map");
                    for (int i = 0; i < xml.getAttributeCount(); i++) {
                        style.says.put(xml.getAttributeLocalName(i), xml.getAttributeValue(i));
                    }
                }
            }
        }
        if (name == null || family == null) {
            return;
        }
        switch (family) {
            case "table-cell" -> cells.put(name, style);
            case "table-column" -> size(widths, name, style.says.get("column-width"));
            case "table-row" -> size(heights, name, "true".equals(style.says.get("use-optimal-row-height")) ? null : style.says.get("row-height"));
            case "table" -> {
                if ("false".equals(style.says.get("display"))) {
                    hidden.add(name);
                }
            }
            default -> { }
        }
    }

    private static void size(Map<String, Double> sizes, String name, String length) {
        double points = points(length);
        if (points > 0) {
            sizes.put(name, points);
        }
    }

    /** A length in points, or -1. */
    static double points(String length) {
        if (length == null) {
            return -1;
        }
        String[] units = {"pt", "cm", "mm", "in", "pc", "px"};
        double[] each = {1, 72 / 2.54, 7.2 / 2.54, 72, 12, 0.75};
        for (int i = 0; i < units.length; i++) {
            if (length.endsWith(units[i])) {
                try {
                    double points = Double.parseDouble(length.substring(0, length.length() - 2)) * each[i];
                    return points >= 0 && points < 1e6 ? points : -1;
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }
        return -1;
    }

    /** Null for the usual one. */
    Double width(String style) {
        Double points = style == null ? null : widths.get(style);
        return points == null || Math.abs(points - Sheet.USUAL_WIDTH) < 0.1 ? null : Math.clamp(points, 2, Sheet.MOST_SIZE);
    }

    Double height(String style) {
        Double points = style == null ? null : heights.get(style);
        return points == null || Math.abs(points - Sheet.USUAL_HEIGHT) < 0.1 ? null : Math.clamp(points, 2, Sheet.MOST_SIZE);
    }

    boolean hidden(String style) {
        return style != null && hidden.contains(style);
    }

    /** How a cell with this style looks. */
    Look look(String name) {
        return looks.computeIfAbsent(name == null ? DEFAULT : name, this::resolved);
    }

    private Look resolved(String name) {
        // From the style itself up to the one it's based on, and never round in a circle.
        List<Style> line = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Map<String, String> plain = new HashMap<>();
        for (String at = name; at != null && seen.add(at) && cells.containsKey(at) && seen.size() < 100; at = cells.get(at).parent) {
            line.add(cells.get(at));
            if (at.equals(DEFAULT)) {
                plain = cells.get(at).says;
            }
        }
        Map<String, String> says = new HashMap<>();
        String dataName = null;
        Set<NotKept> lost = EnumSet.noneOf(NotKept.class);
        for (Style each : line.reversed()) {
            border(each.says, says);
            says.putAll(each.says);
            dataName = each.data == null ? dataName : each.data;
            if (each.conditional) {
                lost.add(NotKept.CONDITIONAL);
            }
        }
        Data shown = dataName == null ? null : data.get(dataName);
        if (shown != null && !shown.exact) {
            lost.add(NotKept.FORMATS);
        }
        lost(says, plain, lost);
        NumberFormat number = shown == null || name.startsWith(BY_ITSELF) ? NumberFormat.GENERAL : shown.format;
        String weight = says.getOrDefault("font-weight", "normal");
        String slope = says.getOrDefault("font-style", "normal");
        CellFormat format = new CellFormat(number, weight.equals("bold") || weight.matches("[6-9]00"), slope.equals("italic") || slope.equals("oblique"),
                "true".equals(says.get("use-window-font-color")) ? null : colour(says.get("color")), colour(says.get("background-color")), align(says),
                new Borders(edge(says, "border-top"), edge(says, "border-right"), edge(says, "border-bottom"), edge(says, "border-left")));
        return new Look(format.equals(CellFormat.USUAL) ? CellFormat.USUAL : format, lost);
    }

    /** One border for all sides goes over what's there for each. */
    private static void border(Map<String, String> from, Map<String, String> to) {
        if (from.containsKey("border")) {
            for (String side : List.of("border-top", "border-right", "border-bottom", "border-left")) {
                to.put(side, from.get("border"));
            }
        }
    }

    private static void lost(Map<String, String> says, Map<String, String> plain, Set<NotKept> lost) {
        for (String each : List.of("font-name", "font-size", "font-family")) {
            if (says.get(each) != null && !says.get(each).equals(plain.get(each))) {
                lost.add(NotKept.FONTS);
            }
        }
        for (String each : List.of("text-underline-style", "text-line-through-style", "text-overline-style", "text-shadow", "text-position", "font-relief")) {
            if (!says.getOrDefault(each, "none").equals("none")) {
                lost.add(NotKept.FONTS);
            }
        }
        boolean turned = !says.getOrDefault("rotation-angle", "0").matches("0(deg)?") || says.getOrDefault("direction", "ltr").equals("ttb");
        if (says.getOrDefault("wrap-option", "no-wrap").equals("wrap") || turned || List.of("top", "middle").contains(says.getOrDefault("vertical-align", ""))) {
            lost.add(NotKept.LAYOUT);
        }
    }

    private static Integer colour(String value) {
        return value != null && value.matches("#[0-9A-Fa-f]{6}") ? Integer.valueOf(value.substring(1), 16) : null;
    }

    private static Align align(Map<String, String> says) {
        if ("value-type".equals(says.get("text-align-source"))) {
            return null;
        }
        return switch (says.getOrDefault("text-align", "")) {
            case "start", "left" -> Align.LEFT;
            case "center" -> Align.CENTRE;
            case "end", "right" -> Align.RIGHT;
            default -> null;
        };
    }

    private static Edge edge(Map<String, String> says, String side) {
        String value = says.get(side);
        if (value == null || value.equals("none") || value.isBlank()) {
            return null;
        }
        double points = -1;
        int colour = 0;
        for (String part : value.split("\\s+")) {
            points = Math.max(points, points(part));
            colour = colour(part) == null ? colour : colour(part);
        }
        return points == 0 ? null : new Edge(points < 0 || points <= 1.1 ? Weight.THIN : points <= 2 ? Weight.MEDIUM : Weight.THICK, colour);
    }

    /** Reads how numbers are shown. */
    private void data(XMLStreamReader xml) throws XMLStreamException {
        String kind = xml.getLocalName();
        String name = Ods.attribute(xml, "style", "name");
        boolean lasting = "false".equals(Ods.attribute(xml, "number", "truncate-on-overflow"));
        boolean exact = true;
        Integer decimals = null;
        boolean number = false;
        boolean grouped = false;
        boolean after = false;
        StringBuilder symbol = new StringBuilder();
        StringBuilder pattern = new StringBuilder();
        String in = "";
        int depth = 1;
        while (depth > 0) {
            int event = Ods.next(xml);
            if (event == XMLStreamReader.END_ELEMENT) {
                depth--;
                in = "";
            } else if (event == XMLStreamReader.CHARACTERS || event == XMLStreamReader.CDATA || event == XMLStreamReader.SPACE) {
                String text = xml.getText();
                if (in.equals("currency-symbol")) {
                    symbol.append(text);
                } else if (in.equals("text")) {
                    pattern.append(text);
                    exact &= kind.equals("date-style") || kind.equals("time-style") || text.isBlank() || text.strip().equals("%") && kind.equals("percentage-style")
                            || text.strip().equals("-") && kind.equals("currency-style");
                }
            } else if (event == XMLStreamReader.START_ELEMENT) {
                depth++;
                in = xml.getLocalName();
                boolean longer = "long".equals(Ods.attribute(xml, "number", "style"));
                switch (in) {
                    case "number", "scientific-number", "fraction" -> {
                        String places = Ods.attribute(xml, "number", "decimal-places");
                        decimals = places == null ? null : Integer.valueOf(whole(places, NumberFormat.MOST_DECIMALS));
                        grouped = "true".equals(Ods.attribute(xml, "number", "grouping"));
                        String least = Ods.attribute(xml, "number", "min-decimal-places");
                        String digits = Ods.attribute(xml, "number", "min-integer-digits");
                        exact &= in.equals("number") && (least == null || least.equals(places)) && (digits == null || whole(digits, 9) <= 1)
                                && Ods.attribute(xml, "number", "display-factor") == null;
                        number = true;
                    }
                    case "currency-symbol" -> after = number;
                    case "year" -> pattern.append(longer ? "yyyy" : "yy");
                    case "month" -> pattern.append("true".equals(Ods.attribute(xml, "number", "textual")) ? longer ? "MMMM" : "MMM" : longer ? "MM" : "M");
                    case "day" -> pattern.append(longer ? "dd" : "d");
                    case "hours" -> pattern.append(lasting ? "[H]" : longer ? "HH" : "H");
                    case "minutes" -> pattern.append(longer ? "mm" : "m");
                    case "seconds" -> pattern.append(longer ? "ss" : "s").append(whole(Ods.attribute(xml, "number", "decimal-places"), 9) > 0 ? ".S" : "");
                    case "text", "text-content", "boolean" -> { }
                    case "text-properties" -> exact &= Ods.attribute(xml, "fo", "color") == null;
                    case "map" -> { }
                    default -> pattern.append('?');
                }
            }
        }
        if (name == null) {
            return;
        }
        int places = decimals == null ? 0 : decimals;
        data.put(name, switch (kind) {
            case "number-style" -> new Data(!number || decimals == null && !grouped ? NumberFormat.GENERAL : NumberFormat.number(places, grouped), exact);
            case "percentage-style" -> new Data(NumberFormat.percent(places), exact && !grouped);
            case "currency-style" -> new Data(new NumberFormat(Kind.MONEY, places, grouped, brief(symbol.toString()), after, null), exact);
            case "date-style", "time-style" -> date(pattern.toString());
            case "text-style" -> new Data(NumberFormat.TEXT, exact);
            default -> new Data(NumberFormat.GENERAL, true);
        });
    }

    private static String brief(String symbol) {
        return symbol.isBlank() ? "\u00a4" : symbol.strip().substring(0, Math.min(8, symbol.strip().length()));
    }

    static int whole(String number, int most) {
        try {
            return number == null ? 0 : Math.clamp(Long.parseLong(number.strip()), 0, most);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** The shape that's written like this, or the nearest. */
    private static Data date(String pattern) {
        for (DateShape each : DateShape.values()) {
            if (each.pattern().equals(pattern)) {
                return new Data(NumberFormat.date(each), true);
            }
        }
        boolean date = pattern.contains("y") || pattern.contains("M") || pattern.contains("d");
        boolean time = pattern.contains("H");
        boolean seconds = pattern.contains("s");
        String order = pattern.toLowerCase(Locale.ROOT);
        boolean named = pattern.contains("MMM");
        DateShape shape;
        if (!date) {
            shape = pattern.contains("[H]") ? DateShape.LASTING : seconds ? DateShape.TIME_SECONDS : DateShape.TIME;
        } else if (named && !time) {
            shape = pattern.contains("MMMM") ? DateShape.NAMED_LONG : DateShape.NAMED;
        } else if (order.startsWith("d")) {
            shape = time ? DateShape.DAY_FIRST_TIME : pattern.contains(".") ? DateShape.DOTS : DateShape.DAY_FIRST;
        } else if (pattern.startsWith("M")) {
            shape = time ? DateShape.MONTH_FIRST_TIME : DateShape.MONTH_FIRST;
        } else {
            shape = !time ? DateShape.YEAR_FIRST : seconds ? DateShape.DATE_AND_SECONDS : DateShape.DATE_AND_TIME;
        }
        return new Data(NumberFormat.date(shape), false);
    }
}

package com.dframework.builder;

import java.util.List;
import java.util.Objects;

/**
 * One thing that can be set on a widget, a connector or the Cartridge itself, as the builder's property sheet shows
 * it.
 *
 * @param name         its name in the file, such as {@code "label"}
 * @param label        what the sheet calls it, such as "Label"
 * @param type         what kind of value it takes
 * @param defaultValue its value until it's set
 * @param choices      for {@link Type#CHOICE}, what can be chosen; for {@link Type#WIDGET}, the kinds of widget that
 *                     can be chosen, by {@link WidgetKind#key()}; otherwise empty
 * @param tip          a sentence about it, for the sheet's tooltip
 */
public record Property(String name, String label, Type type, String defaultValue, List<String> choices, String tip) {

    /** What kind of value a property takes. */
    public enum Type {
        /** A line of text. */
        TEXT,
        /** Several lines, such as a SQL statement. */
        LONG_TEXT,
        /** {@code "true"} or {@code "false"}. */
        YES_NO,
        /** One of {@link #choices()}. */
        CHOICE,
        /** The id of another widget on the page. */
        WIDGET,
        /** The id of one of the Cartridge's connectors. */
        CONNECTOR
    }

    public Property {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(type, "type");
        defaultValue = defaultValue == null ? "" : defaultValue;
        choices = List.copyOf(choices);
        tip = tip == null ? "" : tip;
    }

    static Property text(String name, String label, String defaultValue, String tip) {
        return new Property(name, label, Type.TEXT, defaultValue, List.of(), tip);
    }

    static Property longText(String name, String label, String defaultValue, String tip) {
        return new Property(name, label, Type.LONG_TEXT, defaultValue, List.of(), tip);
    }

    static Property yesNo(String name, String label, boolean defaultValue, String tip) {
        return new Property(name, label, Type.YES_NO, Boolean.toString(defaultValue), List.of(), tip);
    }

    static Property choice(String name, String label, List<String> choices, String tip) {
        return new Property(name, label, Type.CHOICE, choices.getFirst(), choices, tip);
    }

    static Property widget(String name, String label, List<String> kinds, String tip) {
        return new Property(name, label, Type.WIDGET, "", kinds, tip);
    }

    static Property connector(String name, String label, String tip) {
        return new Property(name, label, Type.CONNECTOR, "", List.of(), tip);
    }
}

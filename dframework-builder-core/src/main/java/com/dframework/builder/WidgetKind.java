package com.dframework.builder;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The widgets a Cartridge can be built from: DFramework's own, one kind per entry in the builder's palette. */
public enum WidgetKind {

    HEADING("Heading", "notes", "A title for the page or a part of it.",
            List.of(Property.text("text", "Text", "Heading", "The words of the heading."))),

    TEXT("Text", "info", "A paragraph of words, such as what the page is for.",
            List.of(Property.longText("text", "Text", "Say what this Cartridge does.", "The words to show."))),

    FIELD("Field", "fields", "A box to type into, with a check on what's typed. Connectors use what's in it.",
            List.of(Property.text("label", "Label", "Name", "The words beside the box."),
                    Property.text("placeholder", "Hint", "", "Grey words in the box while it's empty."),
                    Property.choice("check", "Check", List.of("none", "required", "number", "email"),
                            "What has to be typed: anything, something, a number, or an email address."),
                    Property.text("value", "Starts with", "", "What's in the box to begin with."))),

    CHOICE("Choice", "sort", "A drop-down list to pick one thing from. Connectors use what's picked.",
            List.of(Property.text("label", "Label", "Pick one", "The words beside the list."),
                    Property.text("options", "Options", "One, Two, Three", "What can be picked, with commas between."))),

    SWITCH("Switch", "toggle", "An on and off switch. Connectors use it as true or false.",
            List.of(Property.text("label", "Label", "Switch", "The words beside the switch."),
                    Property.yesNo("on", "Starts on", false, "Whether it's on to begin with."))),

    BUTTON("Button", "run", "Does something when pressed: runs a connector, shows a message, clears the page or "
            + "opens another Cartridge.",
            List.of(Property.text("label", "Label", "Run", "The words on the button."),
                    Property.choice("action", "When pressed", List.of("run", "message", "clear", "open"),
                            "run: runs a connector and shows what comes back; message: shows a message; clear: "
                                    + "empties the page; open: opens another Cartridge."),
                    Property.connector("connector", "Connector", "For run: the connector to run."),
                    Property.widget("show", "Show in", List.of("table", "output"),
                            "For run: the table or output that shows what comes back."),
                    Property.text("message", "Message", "", "For message: the words to show."),
                    Property.text("cartridge", "Cartridge", "", "For open: the Cartridge to open: a built one's id, "
                            + "such as book-api, or any other's, such as com.dframework.dig."))),

    TABLE("Table", "table", "Rows and columns that a connector fills, with a search box above.",
            List.of(Property.text("label", "Label", "", "Words above the table, if any."),
                    Property.yesNo("search", "Search box", true, "Whether there's a search box above it."))),

    OUTPUT("Output", "logs", "Text that a connector fills, such as a REST response.",
            List.of(Property.text("label", "Label", "", "Words above the text, if any."))),

    UNDER_THE_HOOD("Under the hood", "terminal", "What the connectors ran, as DFramework shows it: the exact "
            + "statement or request, and this session's history. It always sits at the bottom, below the page.",
            List.of());

    private final String label;
    private final String iconId;
    private final String description;
    private final List<Property> properties;

    WidgetKind(String label, String iconId, String description, List<Property> properties) {
        this.label = label;
        this.iconId = iconId;
        this.description = description;
        this.properties = properties;
    }

    /** Its name in the file, such as {@code "field"} or {@code "under-the-hood"}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** The kind with this {@link #key()}. */
    public static Optional<WidgetKind> of(String key) {
        for (WidgetKind kind : values()) {
            if (kind.key().equals(key)) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }

    /** Its name in the palette, such as "Field". */
    public String label() {
        return label;
    }

    /** Erin's icon for it in the palette. */
    public String iconId() {
        return iconId;
    }

    public String description() {
        return description;
    }

    /** What can be set on it, in the order the property sheet shows them. */
    public List<Property> properties() {
        return properties;
    }

    /** Its property with this name. */
    public Optional<Property> property(String name) {
        return properties.stream().filter(p -> p.name().equals(name)).findFirst();
    }

    /** Whether connectors can use its value, through a {@code {name}} in their text. */
    public boolean hasValue() {
        return this == FIELD || this == CHOICE || this == SWITCH;
    }

    /** Whether it takes the room left over on the page. */
    public boolean grows() {
        return this == TABLE || this == OUTPUT;
    }

    /** The start of the ids new widgets of this kind get, such as {@code "field"} for field1. */
    public String idStem() {
        return this == UNDER_THE_HOOD ? "hood" : key();
    }
}

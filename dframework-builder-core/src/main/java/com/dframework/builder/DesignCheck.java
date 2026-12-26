package com.dframework.builder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import com.dframework.connectors.RestCall;
import com.dframework.core.field.Validator;
import com.dframework.connectors.Secrets;

/**
 * What's wrong with a design, in sentences: what the builder shows as it's built, and what stops a file being
 * run. A design with no problems runs; one with problems can still be saved, to finish later.
 */
public final class DesignCheck {

    /** What an id may be: small letters, digits and hyphens, starting with a letter. */
    public static final String ID_PATTERN = "[a-z][a-z0-9-]{0,39}";

    /** What a widget or connector id may be: a letter, then letters, digits, hyphens or underscores. */
    public static final String NAME_PATTERN = "[A-Za-z][A-Za-z0-9_-]{0,39}";

    private DesignCheck() {
    }

    /** Everything wrong with {@code design}; empty when it's ready to run. */
    public static List<String> problems(CartridgeDesign design) {
        List<String> out = new ArrayList<>();
        if (!design.id().matches(ID_PATTERN)) {
            out.add("The Cartridge's id should be small letters, digits and hyphens, starting with a letter, such as "
                    + "book-finder.");
        }
        if (design.name().isBlank()) {
            out.add("The Cartridge needs a name.");
        }
        if (!CartridgeDesign.ICONS.contains(design.icon())) {
            out.add("The Cartridge's icon, " + design.icon() + ", isn't one of DFramework's. Pick one under "
                    + "Cartridge.");
        }
        Set<String> ids = new HashSet<>();
        for (Widget w : design.widgets()) {
            if (!w.id().matches(NAME_PATTERN)) {
                out.add("The widget called \"" + w.id() + "\" needs a name that starts with a letter, then letters, "
                        + "digits, hyphens or underscores, such as title.");
            } else if (!ids.add(w.id())) {
                out.add("Two widgets are called " + w.id() + ". Each needs its own name.");
            }
        }
        for (Connector c : design.connectors()) {
            if (!c.id().matches(NAME_PATTERN)) {
                out.add("The connector called \"" + c.id() + "\" needs a name that starts with a letter, such as "
                        + "books.");
            } else if (!ids.add(c.id())) {
                out.add("Two things are called " + c.id() + ". Each widget and connector needs its own name.");
            }
        }
        for (Widget w : design.widgets()) {
            if (w.kind() == WidgetKind.BUTTON) {
                button(design, w, out);
            }
            if (w.kind() == WidgetKind.CHOICE && options(w).isEmpty()) {
                out.add("The choice " + w.id() + " has no options. Write them with commas between.");
            }
        }
        if (design.widgets().stream().filter(w -> w.kind() == WidgetKind.UNDER_THE_HOOD).count() > 1) {
            out.add("There's more than one Under the hood. One is enough: it shows what every button runs.");
        }
        for (Connector c : design.connectors()) {
            connector(design, c, out);
        }
        return out;
    }

    /** The options of a {@link WidgetKind#CHOICE}, from its comma-separated list. */
    public static List<String> options(Widget choice) {
        List<String> out = new ArrayList<>();
        for (String part : choice.value("options").split(",")) {
            if (!part.isBlank()) {
                out.add(part.strip());
            }
        }
        return out;
    }

    private static void button(CartridgeDesign design, Widget b, List<String> out) {
        String what = "The button " + b.id();
        switch (b.value("action")) {
            case "run" -> {
                String connector = b.value("connector");
                if (connector.isEmpty()) {
                    out.add(what + " runs a connector, but doesn't say which. Choose one under Connector.");
                } else if (design.connector(connector).isEmpty()) {
                    out.add(what + " runs " + connector + ", and there's no connector called that.");
                }
                String show = b.value("show");
                Optional<Widget> target = design.widget(show);
                if (show.isEmpty()) {
                    out.add(what + " doesn't say where to show what comes back. Choose a table or output under "
                            + "Show in.");
                } else if (target.isEmpty()) {
                    out.add(what + " shows what comes back in " + show + ", and there's no widget called that.");
                } else if (target.get().kind() != WidgetKind.TABLE && target.get().kind() != WidgetKind.OUTPUT) {
                    out.add(what + " shows what comes back in " + show + ", which is a "
                            + target.get().kind().label().toLowerCase(Locale.ROOT) + ". Choose a table or output.");
                }
            }
            case "message" -> {
                if (b.value("message").isBlank()) {
                    out.add(what + " shows a message, but there are no words in it yet.");
                }
            }
            case "open" -> {
                if (b.value("cartridge").isBlank()) {
                    out.add(what + " opens a Cartridge, but doesn't say which, such as com.dframework.dig.");
                }
            }
            case "clear" -> {
                // nothing to set
            }
            default -> out.add(what + " does \"" + b.value("action") + "\", which a button can't do.");
        }
    }

    private static void connector(CartridgeDesign design, Connector c, List<String> out) {
        String what = "The connector " + c.id();
        List<String> texts = new ArrayList<>();
        switch (c.kind()) {
            case SQL -> {
                if (c.value("database").isBlank()) {
                    out.add(what + " needs a database: sample, or the path of a SQLite file.");
                }
                String sql = c.value("sql");
                if (sql.isBlank()) {
                    out.add(what + " has no SQL yet.");
                }
                Template.quotedName(sql).ifPresent(name -> out.add(what + " has {" + name + "} inside quotes, "
                        + "where it can't go. Write it outside them, such as '%' || {" + name + "} || '%'."));
                texts.add(sql);
            }
            case REST -> {
                String address = c.value("address");
                String lower = address.strip().toLowerCase(Locale.ROOT);
                if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                    out.add(what + " needs an address that starts with http:// or https://.");
                }
                String headers = c.value("headers");
                try {
                    for (RestCall.Header h : RestCall.parseHeaders(headers)) {
                        if (Secrets.isSecretHeader(h.name()) && !h.value().matches(".*" + Template.ENV.pattern()
                                + ".*")) {
                            out.add(what + " has a key in its " + h.name() + " header. Write {env:NAME} instead, "
                                    + "and set the environment variable NAME, so the key isn't in the file.");
                        }
                    }
                } catch (RestCall.Problem p) {
                    out.add(what + ": " + p.getMessage());
                }
                texts.add(address);
                texts.add(headers.replaceAll(Template.ENV.pattern(), ""));
                texts.add(c.value("body"));
            }
            default -> throw new IllegalStateException(c.kind().toString());
        }
        for (String text : texts) {
            for (String name : Template.names(text)) {
                Optional<Widget> w = design.widget(name);
                if (w.isEmpty()) {
                    out.add(what + " uses {" + name + "}, and there's no widget called " + name + ".");
                } else if (!w.get().kind().hasValue()) {
                    out.add(what + " uses {" + name + "}, which is a "
                            + w.get().kind().label().toLowerCase(Locale.ROOT)
                            + ". Only fields, choices and switches have values.");
                }
            }
        }
    }

    /**
     * The check a field's {@code check} names, if any, the same in either toolkit: {@code required}, {@code number}
     * or {@code email}.
     */
    public static Optional<Validator> validator(String check, String label) {
        String what = label.isBlank() ? "This" : label;
        return switch (check) {
            case "required" -> Optional.of(Validator.of(s -> !s.isBlank(), what + " needs something in it."));
            case "number" -> Optional.of(Validator.of(s -> s.isBlank() || s.strip().matches("-?\\d+(\\.\\d+)?"),
                    what + " should be a number, such as 12 or 3.5."));
            case "email" -> Optional.of(Validator.email());
            default -> Optional.empty();
        };
    }

    /** The widgets a connector reads, by name, from the {@code {name}}s in its SQL, or its address, headers and body. */
    public static Set<String> reads(Connector c) {
        Set<String> out = new java.util.LinkedHashSet<>();
        if (c.kind() == ConnectorKind.SQL) {
            out.addAll(Template.names(c.value("sql")));
        } else {
            out.addAll(Template.names(c.value("address")));
            out.addAll(Template.names(c.value("headers")));
            out.addAll(Template.names(c.value("body")));
        }
        return out;
    }

    /** Whether the builder shows {@code p} for {@code w}: a button shows only what its action uses. */
    public static boolean shows(Widget w, Property p) {
        if (w.kind() != WidgetKind.BUTTON) {
            return true;
        }
        return switch (p.name()) {
            case "connector", "show" -> w.value("action").equals("run");
            case "message" -> w.value("action").equals("message");
            case "cartridge" -> w.value("action").equals("open");
            default -> true;
        };
    }
}

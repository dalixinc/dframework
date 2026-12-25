package com.dframework.builder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The design being built: what the builder's palette, page and property sheet change, one step at a time. It tells
 * its listeners after each change, and knows whether there are changes that haven't been saved. Not thread-safe:
 * use it from one thread, such as the toolkit's.
 */
public final class DesignDraft {

    private CartridgeDesign design;
    private boolean changed;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    public DesignDraft(CartridgeDesign design) {
        this.design = Objects.requireNonNull(design, "design");
    }

    public DesignDraft() {
        this(CartridgeDesign.blank());
    }

    public CartridgeDesign design() {
        return design;
    }

    /** Whether it's changed since it was started, opened or saved. */
    public boolean isChanged() {
        return changed;
    }

    /** Starts again from {@code fresh}, such as a design just opened, with no unsaved changes. */
    public void replace(CartridgeDesign fresh) {
        design = Objects.requireNonNull(fresh, "fresh");
        changed = false;
        fire();
    }

    /** Says the design has just been saved. */
    public void saved() {
        changed = false;
        fire();
    }

    /** Calls {@code listener} after each change. */
    public void onChange(Runnable listener) {
        listeners.add(listener);
    }

    // The page.

    /**
     * Puts a new widget of {@code kind} on the page at {@code index}, with a name of its own, such as field2.
     *
     * @param index where, from 0 at the top; past the end, or negative, puts it at the bottom
     * @return where it went
     */
    public int add(WidgetKind kind, int index) {
        List<Widget> widgets = new ArrayList<>(design.widgets());
        int at = index < 0 || index > widgets.size() ? widgets.size() : index;
        widgets.add(at, new Widget(freeName(kind.idStem()), kind));
        set(design.withWidgets(widgets));
        return at;
    }

    /**
     * Moves the widget at {@code from} so that it goes before the one that's now at {@code to}, as a drop between
     * two widgets does; {@code to} past the end moves it to the bottom.
     *
     * @return where it is now
     */
    public int move(int from, int to) {
        List<Widget> widgets = new ArrayList<>(design.widgets());
        Objects.checkIndex(from, widgets.size());
        int target = Math.clamp(to, 0, widgets.size());
        Widget w = widgets.remove(from);
        if (target > from) {
            target--;
        }
        widgets.add(target, w);
        if (target != from) {
            set(design.withWidgets(widgets));
        }
        return target;
    }

    public void remove(int index) {
        List<Widget> widgets = new ArrayList<>(design.widgets());
        widgets.remove(index);
        set(design.withWidgets(widgets));
    }

    /** Sets property {@code name} of the widget at {@code index}. {@code "id"} renames it. */
    public void setWidget(int index, String name, String value) {
        Widget w = design.widgets().get(index);
        if (name.equals("id")) {
            renameWidget(index, value);
            return;
        }
        if (value.equals(w.value(name))) {
            return;
        }
        List<Widget> widgets = new ArrayList<>(design.widgets());
        widgets.set(index, w.with(name, value));
        set(design.withWidgets(widgets));
    }

    /**
     * Renames the widget at {@code index}, and everything that names it with it: the buttons that show in it and the
     * connectors that use its value.
     */
    public void renameWidget(int index, String newId) {
        String old = design.widgets().get(index).id();
        if (old.equals(newId)) {
            return;
        }
        List<Widget> widgets = new ArrayList<>();
        for (Widget w : design.widgets()) {
            Widget renamed = w.id().equals(old) ? w.withId(newId) : w;
            if (renamed.kind() == WidgetKind.BUTTON && renamed.value("show").equals(old)) {
                renamed = renamed.with("show", newId);
            }
            widgets.add(renamed);
        }
        Pattern place = Pattern.compile("\\{" + Pattern.quote(old) + "}");
        List<Connector> connectors = new ArrayList<>();
        for (Connector c : design.connectors()) {
            Connector renamed = c;
            for (Property p : c.kind().properties()) {
                String v = renamed.values().get(p.name());
                if (v != null && place.matcher(v).find()) {
                    renamed = renamed.with(p.name(), place.matcher(v).replaceAll(Matcher.quoteReplacement(
                            "{" + newId + "}")));
                }
            }
            connectors.add(renamed);
        }
        set(design.withWidgets(widgets).withConnectors(connectors));
    }

    // The connectors.

    /** Adds a connector of {@code kind}, with a name of its own, such as query1. @return its index */
    public int addConnector(ConnectorKind kind) {
        List<Connector> connectors = new ArrayList<>(design.connectors());
        connectors.add(new Connector(freeName(kind.idStem()), kind));
        set(design.withConnectors(connectors));
        return connectors.size() - 1;
    }

    public void removeConnector(int index) {
        List<Connector> connectors = new ArrayList<>(design.connectors());
        connectors.remove(index);
        set(design.withConnectors(connectors));
    }

    /** Sets property {@code name} of the connector at {@code index}. {@code "id"} renames it, and the buttons too. */
    public void setConnector(int index, String name, String value) {
        Connector c = design.connectors().get(index);
        if (name.equals("id")) {
            if (value.equals(c.id())) {
                return;
            }
            List<Connector> connectors = new ArrayList<>(design.connectors());
            connectors.set(index, c.withId(value));
            List<Widget> widgets = new ArrayList<>();
            for (Widget w : design.widgets()) {
                widgets.add(w.kind() == WidgetKind.BUTTON && w.value("connector").equals(c.id())
                        ? w.with("connector", value) : w);
            }
            set(design.withConnectors(connectors).withWidgets(widgets));
            return;
        }
        if (value.equals(c.value(name))) {
            return;
        }
        List<Connector> connectors = new ArrayList<>(design.connectors());
        connectors.set(index, c.with(name, value));
        set(design.withConnectors(connectors));
    }

    // The Cartridge itself.

    /** Sets one of the Cartridge's own properties, from {@link CartridgeDesign#PROPERTIES}. */
    public void setCartridge(String name, String value) {
        if (!value.equals(design.value(name))) {
            set(design.with(name, value));
        }
    }

    /** {@code stem} with the smallest number after it that nothing on the page or among the connectors has. */
    String freeName(String stem) {
        for (int n = 1; ; n++) {
            String name = stem + n;
            if (design.widget(name).isEmpty() && design.connector(name).isEmpty()) {
                return name;
            }
        }
    }

    private void set(CartridgeDesign next) {
        design = next;
        changed = true;
        fire();
    }

    private void fire() {
        listeners.forEach(Runnable::run);
    }
}

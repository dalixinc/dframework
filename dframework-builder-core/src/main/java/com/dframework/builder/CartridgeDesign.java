package com.dframework.builder;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;

import com.dframework.core.icon.DIcons;

/**
 * A Cartridge built in Cartridge Builder: what it's called, the widgets on its page from top to bottom, and the
 * connectors its buttons run. {@link DesignFile} saves and reads it; {@link DesignCheck} says what's wrong with it.
 *
 * @param id          its name in files and settings, such as {@code "book-finder"}: small letters, digits and
 *                    hyphens
 * @param name        what it's called on screen, such as "Book Finder"
 * @param description one line saying what it does
 * @param group       the Outlook bar group it belongs in
 * @param icon        its icon on the Outlook bar, one of DFramework's ({@link DIcons#spectrumIds()}), such as
 *                    {@code "controls"}
 * @param widgets     its page, from top to bottom
 * @param connectors  what its buttons can run
 */
public record CartridgeDesign(String id, String name, String description, String group, String icon,
        List<Widget> widgets, List<Connector> connectors) {

    /** The version of the file format this writes. */
    public static final int FORMAT = 1;

    /** The group built Cartridges go in unless they say otherwise. */
    public static final String DEFAULT_GROUP = "Built";

    /** The icon built Cartridges have unless they say otherwise. */
    public static final String DEFAULT_ICON = "controls";

    /** The icons a Cartridge can have: DFramework's, with the default first. */
    public static final List<String> ICONS = icons();

    /** The properties of the Cartridge itself, as the builder's sheet shows them. */
    public static final List<Property> PROPERTIES = List.of(
            Property.text("id", "Id", "my-cartridge", "Its name in files: small letters, digits and hyphens, "
                    + "such as book-finder. It's saved as that name with .json."),
            Property.text("name", "Name", "My Cartridge", "What it's called on screen."),
            Property.text("description", "Description", "", "One line saying what it does."),
            Property.text("group", "Group", DEFAULT_GROUP, "The Outlook bar group it belongs in, once it's saved."),
            new Property("icon", "Icon", Property.Type.CHOICE, DEFAULT_ICON, ICONS, "Its icon on the Outlook bar."));

    public CartridgeDesign {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        description = description == null ? "" : description;
        group = group == null || group.isBlank() ? DEFAULT_GROUP : group;
        icon = icon == null || icon.isBlank() ? DEFAULT_ICON : icon;
        widgets = List.copyOf(widgets);
        connectors = List.copyOf(connectors);
    }

    /** A design with the default icon. */
    public CartridgeDesign(String id, String name, String description, String group, List<Widget> widgets,
            List<Connector> connectors) {
        this(id, name, description, group, DEFAULT_ICON, widgets, connectors);
    }

    /** A new design with nothing on its page. */
    public static CartridgeDesign blank() {
        return new CartridgeDesign("my-cartridge", "My Cartridge", "", DEFAULT_GROUP, List.of(), List.of());
    }

    private static List<String> icons() {
        List<String> all = new ArrayList<>(new TreeSet<>(DIcons.spectrumIds()));
        all.remove(DEFAULT_ICON);
        all.addFirst(DEFAULT_ICON);
        return List.copyOf(all);
    }

    public Optional<Widget> widget(String widgetId) {
        return widgets.stream().filter(w -> w.id().equals(widgetId)).findFirst();
    }

    public Optional<Connector> connector(String connectorId) {
        return connectors.stream().filter(c -> c.id().equals(connectorId)).findFirst();
    }

    /** One of the Cartridge's own properties, by its name in {@link #PROPERTIES}. */
    public String value(String property) {
        return switch (property) {
            case "id" -> id;
            case "name" -> name;
            case "description" -> description;
            case "group" -> group;
            case "icon" -> icon;
            default -> throw new IllegalArgumentException("No such property: " + property);
        };
    }

    /** The same design with one of its own properties changed. */
    public CartridgeDesign with(String property, String value) {
        return switch (property) {
            case "id" -> new CartridgeDesign(value, name, description, group, icon, widgets, connectors);
            case "name" -> new CartridgeDesign(id, value, description, group, icon, widgets, connectors);
            case "description" -> new CartridgeDesign(id, name, value, group, icon, widgets, connectors);
            case "group" -> new CartridgeDesign(id, name, description, value, icon, widgets, connectors);
            case "icon" -> new CartridgeDesign(id, name, description, group, value, widgets, connectors);
            default -> throw new IllegalArgumentException("No such property: " + property);
        };
    }

    public CartridgeDesign withWidgets(List<Widget> changed) {
        return new CartridgeDesign(id, name, description, group, icon, changed, connectors);
    }

    public CartridgeDesign withConnectors(List<Connector> changed) {
        return new CartridgeDesign(id, name, description, group, icon, widgets, changed);
    }
}

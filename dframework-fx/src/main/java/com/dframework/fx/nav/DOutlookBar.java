package com.dframework.fx.nav;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;

/**
 * An Outlook-style navigation bar: a stack of group headers, with the open
 * group's items shown as large icons with captions beneath. It is the
 * JavaFX twin of the Swing {@code DOutlookBar}.
 *
 * <p>Clicking a header opens that group; the headers after it move to the
 * bottom of the bar. Clicking an item selects it and runs its action, which
 * is typically to show a screen in the main area of the window.
 *
 * <pre>{@code
 * DOutlookBar bar = new DOutlookBar();
 * DOutlookBar.Group logging = bar.addGroup("Logging");
 * logging.addItem("Log Call", logIcon, () -> show(logScreen));
 * logging.addItem("Time\nSheet", sheetIcon, () -> show(timeSheet));
 * root.setLeft(bar);
 * }</pre>
 *
 * <p>Colours follow the current theme unless set with
 * {@link #setContentBackground(Color)}, {@link #setItemForeground(Color)} and
 * {@link #setHeaderBackground(Color)}; {@link #applyClassicStyle()} recreates
 * the Windows XP look of the original 2005 Tracker 2 bar.
 */
public class DOutlookBar extends BorderPane {

    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final Color CLASSIC_CONTENT = Color.web("#ACA899");
    private static final Color CLASSIC_HEADER = Color.web("#ECE9D8");
    /** The usual item icon size; {@link #setIconSize} changes it, e.g. to 48 for jewels. */
    public static final double DEFAULT_ICON_SIZE = 32;
    private static final String STYLESHEET = Objects.requireNonNull(
            DOutlookBar.class.getResource("/com/dframework/fx/dframework-fx.css"), "dframework-fx.css").toExternalForm();

    private final List<Group> groups = new ArrayList<>();
    private final VBox topHeaders = new VBox();
    private final VBox bottomHeaders = new VBox();
    private final StackPane content = new StackPane();
    private final ReadOnlyObjectWrapper<Group> selectedGroup = new ReadOnlyObjectWrapper<>(this, "selectedGroup");
    private final ReadOnlyObjectWrapper<Item> selectedItem = new ReadOnlyObjectWrapper<>(this, "selectedItem");
    private final ObjectProperty<Color> contentBackground = new SimpleObjectProperty<>(this, "contentBackground");
    private final ObjectProperty<Color> itemForeground = new SimpleObjectProperty<>(this, "itemForeground");
    private final ObjectProperty<Color> headerBackground = new SimpleObjectProperty<>(this, "headerBackground");
    private final DoubleProperty iconSize = new SimpleDoubleProperty(this, "iconSize", DEFAULT_ICON_SIZE);

    public DOutlookBar() {
        getStyleClass().add("d-outlook-bar");
        getStylesheets().add(STYLESHEET);
        content.getStyleClass().add("d-outlook-content");
        setTop(topHeaders);
        setCenter(content);
        setBottom(bottomHeaders);
        // Wide enough for a two-word group name, such as "Knowledge Base".
        setPrefWidth(140);
        setMinWidth(90);
        contentBackground.addListener(o -> restyle());
        itemForeground.addListener(o -> restyle());
        headerBackground.addListener(o -> restyle());
    }

    /** Adds a group at the bottom of the bar. The first group added is opened. */
    public Group addGroup(String title) {
        Group group = new Group(Objects.requireNonNull(title, "title"));
        groups.add(group);
        content.getChildren().add(group.scroller);
        group.scroller.setVisible(false);
        if (getSelectedGroup() == null) {
            setSelectedGroup(group);
        } else {
            layoutHeaders();
        }
        restyle();
        return group;
    }

    public List<Group> getGroups() {
        return Collections.unmodifiableList(groups);
    }

    /** The open group; {@code null} until a group is added. */
    public final ReadOnlyObjectProperty<Group> selectedGroupProperty() {
        return selectedGroup.getReadOnlyProperty();
    }

    public final Group getSelectedGroup() {
        return selectedGroup.get();
    }

    /** Opens {@code group}, moving the headers below it to the bottom of the bar. */
    /** The size, in pixels, every item's icon is drawn at. {@value #DEFAULT_ICON_SIZE} by default. */
    public final DoubleProperty iconSizeProperty() {
        return iconSize;
    }

    public final double getIconSize() {
        return iconSize.get();
    }

    /** Draws every item's icon at {@code size} pixels, e.g. 48 for DFramework's jewels. */
    public final void setIconSize(double size) {
        iconSize.set(size);
    }

    public void setSelectedGroup(Group group) {
        requireOwn(group);
        groups.forEach(g -> g.scroller.setVisible(g == group));
        selectedGroup.set(group);
        layoutHeaders();
    }

    /** The selected item; {@code null} until one is selected. */
    public final ReadOnlyObjectProperty<Item> selectedItemProperty() {
        return selectedItem.getReadOnlyProperty();
    }

    public final Item getSelectedItem() {
        return selectedItem.get();
    }

    /**
     * Selects {@code item} as if the user had clicked it: its group is opened
     * and its action runs. A {@linkplain Group#addCommand command} only runs.
     */
    public void setSelectedItem(Item item) {
        requireOwn(item.group());
        if (!item.visible) {
            throw new IllegalArgumentException(item.text + " is hidden");
        }
        if (item.command) {
            item.action.run();
            return;
        }
        if (getSelectedGroup() != item.group()) {
            setSelectedGroup(item.group());
        }
        Item old = getSelectedItem();
        if (old != null) {
            old.node.pseudoClassStateChanged(SELECTED, false);
        }
        item.node.pseudoClassStateChanged(SELECTED, true);
        selectedItem.set(item);
        scrollIntoView(item);
        item.action.run();
    }

    /** Background behind the items, or {@code null} for a shade derived from the theme. */
    public final ObjectProperty<Color> contentBackgroundProperty() {
        return contentBackground;
    }

    public final Color getContentBackground() {
        return contentBackground.get();
    }

    public final void setContentBackground(Color color) {
        contentBackground.set(color);
    }

    /** Colour of the item captions and highlights, or {@code null} for the theme's text colour. */
    public final ObjectProperty<Color> itemForegroundProperty() {
        return itemForeground;
    }

    public final Color getItemForeground() {
        return itemForeground.get();
    }

    public final void setItemForeground(Color color) {
        itemForeground.set(color);
    }

    /** Background of the group headers, or {@code null} for the theme's button colour. */
    public final ObjectProperty<Color> headerBackgroundProperty() {
        return headerBackground;
    }

    public final Color getHeaderBackground() {
        return headerBackground.get();
    }

    public final void setHeaderBackground(Color color) {
        headerBackground.set(color);
    }

    /** Recreates the look of the original Tracker 2 bar: white captions on Windows XP khaki. */
    public void applyClassicStyle() {
        setContentBackground(CLASSIC_CONTENT);
        setItemForeground(Color.WHITE);
        setHeaderBackground(CLASSIC_HEADER);
    }

    /** Goes back to colours taken from the current theme. */
    public void applyThemeStyle() {
        setContentBackground(null);
        setItemForeground(null);
        setHeaderBackground(null);
    }

    private void layoutHeaders() {
        topHeaders.getChildren().clear();
        bottomHeaders.getChildren().clear();
        boolean afterSelected = false;
        for (Group group : groups) {
            (afterSelected ? bottomHeaders : topHeaders).getChildren().add(group.header);
            group.header.pseudoClassStateChanged(SELECTED, group == getSelectedGroup());
            if (group == getSelectedGroup()) {
                afterSelected = true;
            }
        }
    }

    /** Custom colours go in inline styles; with none, DFramework's stylesheet follows the theme. */
    private void restyle() {
        Color background = contentBackground.get();
        content.setStyle(background == null ? "" : "-fx-background-color: " + css(background) + ";");
        Color header = headerBackground.get();
        for (Group group : groups) {
            group.header.setStyle(header == null ? ""
                    : "-fx-background-color: " + css(header) + "; -fx-text-fill: "
                            + css(isDark(header) ? Color.WHITE : Color.BLACK) + ";");
            for (Item item : group.items) {
                item.restyle();
            }
        }
    }

    private void scrollIntoView(Item item) {
        ScrollPane scroller = item.group().scroller;
        double contentHeight = item.group().list.getHeight();
        double viewport = scroller.getViewportBounds().getHeight();
        if (contentHeight <= viewport || contentHeight == 0) {
            return;
        }
        double top = item.node.getBoundsInParent().getMinY();
        double bottom = item.node.getBoundsInParent().getMaxY();
        double shownTop = scroller.getVvalue() * (contentHeight - viewport);
        if (top < shownTop) {
            scroller.setVvalue(top / (contentHeight - viewport));
        } else if (bottom > shownTop + viewport) {
            scroller.setVvalue((bottom - viewport) / (contentHeight - viewport));
        }
    }

    private void requireOwn(Group group) {
        if (!groups.contains(Objects.requireNonNull(group, "group"))) {
            throw new IllegalArgumentException("Group " + group.title + " belongs to another bar");
        }
    }

    private static boolean isDark(Color c) {
        return c.getBrightness() < 0.5;
    }

    private static String css(Color c) {
        return String.format("rgba(%d, %d, %d, %.3f)", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255),
                Math.round(c.getBlue() * 255), c.getOpacity());
    }

    /** A titled group of items. */
    public final class Group {

        private final String title;
        private final List<Item> items = new ArrayList<>();
        private final Button header;
        private final VBox list = new VBox(2);
        private final ScrollPane scroller = new ScrollPane(list);

        private Group(String title) {
            this.title = title;
            header = new Button(title);
            header.getStyleClass().add("d-outlook-header");
            header.setMaxWidth(Double.MAX_VALUE);
            // The whole name, for when the bar is too narrow to show it.
            header.setTooltip(new Tooltip(title));
            header.setOnAction(e -> setSelectedGroup(this));
            list.getStyleClass().add("d-outlook-items");
            list.setAlignment(Pos.TOP_CENTER);
            scroller.getStyleClass().add("d-outlook-scroller");
            scroller.setFitToWidth(true);
            scroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        }

        public String getTitle() {
            return title;
        }

        /** Those on the bar, in order: not any that are {@linkplain Item#setVisible hidden}. */
        public List<Item> getItems() {
            return items.stream().filter(Item::isVisible).toList();
        }

        /**
         * Adds an item. A {@code \n} in {@code text} breaks the caption, as in
         * "Time\nSheet".
         *
         * @param icon   the picture above the caption, shown at the bar's {@linkplain #setIconSize icon size}
         *               (32 pixels unless changed); may be {@code null}
         * @param action what selecting the item does
         */
        public Item addItem(String text, Image icon, Runnable action) {
            return add(text, icon, action, false);
        }

        /**
         * Adds something to do rather than a screen to show, such as opening a window. Choosing it runs {@code action},
         * and the item that was selected stays selected, with its screen.
         */
        public Item addCommand(String text, Image icon, Runnable action) {
            return add(text, icon, action, true);
        }

        private Item add(String text, Image icon, Runnable action, boolean command) {
            Item item = new Item(this, Objects.requireNonNull(text, "text"), icon,
                    Objects.requireNonNull(action, "action"), command);
            items.add(item);
            list.getChildren().add(item.node);
            item.restyle();
            return item;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    /** One selectable entry in a {@link Group}. */
    public final class Item {

        private final Group group;
        private final String text;
        private Image icon;
        private Image paletteIcon;
        private boolean visible = true;
        private final Runnable action;
        /** Whether it's something to do, rather than a screen. */
        private final boolean command;
        private final VBox node = new VBox(4);
        private final ImageView view = new ImageView();
        private final Label caption;

        private Item(Group group, String text, Image icon, Runnable action, boolean command) {
            this.group = group;
            this.text = text;
            this.icon = icon;
            this.action = action;
            this.command = command;
            node.getStyleClass().add("d-outlook-item");
            node.setAlignment(Pos.TOP_CENTER);
            node.setMaxWidth(Double.MAX_VALUE);
            node.setFocusTraversable(true);
            node.setAccessibleRole(command ? AccessibleRole.BUTTON : AccessibleRole.TOGGLE_BUTTON);
            node.setAccessibleText(text.replace('\n', ' '));
            view.setPreserveRatio(true);
            view.setSmooth(true);
            view.fitWidthProperty().bind(iconSize);
            view.fitHeightProperty().bind(iconSize);
            showIcon();
            caption = new Label(text);
            caption.setWrapText(true);
            caption.setTextAlignment(TextAlignment.CENTER);
            caption.getStyleClass().add("d-outlook-caption");
            node.getChildren().add(caption);
            node.setOnMouseClicked(e -> {
                node.requestFocus();
                setSelectedItem(this);
            });
            node.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                    setSelectedItem(this);
                    e.consume();
                }
            });
            node.focusedProperty().addListener((o, was, now) -> {
                if (now) {
                    scrollIntoView(this);
                }
            });
        }

        public Group group() {
            return group;
        }

        public String getText() {
            return text;
        }

        public Image getIcon() {
            return icon;
        }

        /** Changes the picture above the caption; {@code null} for none. */
        public void setIcon(Image icon) {
            this.icon = icon;
            showIcon();
        }

        /**
         * The picture the command palette shows for this item, at 16 pixels:
         * the one set with {@link #setPaletteIcon}, or else {@link #getIcon()}.
         */
        public Image getPaletteIcon() {
            return paletteIcon != null ? paletteIcon : icon;
        }

        /**
         * A picture for the command palette, where icons are 16 pixels; {@code null},
         * the default, uses {@link #getIcon()}. Set one when the bar's icon doesn't
         * shrink well, such as a glossy jewel.
         */
        public void setPaletteIcon(Image icon) {
            this.paletteIcon = icon;
        }

        private void showIcon() {
            view.setImage(icon);
            if (icon == null) {
                node.getChildren().remove(view);
            } else if (!node.getChildren().contains(view)) {
                node.getChildren().add(0, view);
            }
        }

        /** Whether this is the bar's selected item. */
        public boolean isSelected() {
            return getSelectedItem() == this;
        }

        /** Whether it's on the bar. */
        public boolean isVisible() {
            return visible;
        }

        /**
         * Takes it off the bar, keeping its place, or puts it back. While it's off it isn't one of its group's
         * {@link Group#getItems() items}, so the command palette doesn't offer it either. Select something else first
         * if it's selected.
         */
        public void setVisible(boolean visible) {
            this.visible = visible;
            node.setVisible(visible);
            node.setManaged(visible);
        }

        /** For tests and tools: the node that shows the item. */
        VBox node() {
            return node;
        }

        private void restyle() {
            Color fg = itemForeground.get();
            if (fg == null) {
                caption.setStyle("");
                node.setStyle("");
                return;
            }
            caption.setStyle("-fx-text-fill: " + css(fg) + ";");
            // The highlight is the caption colour, faint: as in Swing, it reads on any background.
            node.setStyle("-d-highlight: " + css(Color.color(fg.getRed(), fg.getGreen(), fg.getBlue(), 0.18)) + ";"
                    + "-d-selected: " + css(Color.color(fg.getRed(), fg.getGreen(), fg.getBlue(), 0.32)) + ";");
        }

        @Override
        public String toString() {
            return text.replace('\n', ' ');
        }
    }
}

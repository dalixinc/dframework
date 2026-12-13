package com.dframework.fxdemo;

import java.util.Optional;
import java.util.function.Consumer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;

import com.dframework.core.icon.IconCatalogue;
import com.dframework.core.icon.IconCatalogue.Entry;
import com.dframework.core.icon.IconColour;
import com.dframework.fx.FxIcons;
import com.dframework.fx.field.DSearchField;
import com.dframework.fx.notify.DToast;

/**
 * Every icon in Erin's two packs, in any colour, size and theme. Click one to
 * copy its id. Looking through it is also how to check the artwork by eye.
 *
 * <p>The icons load when the page is first shown, not when the showcase
 * starts. The Swing demo's {@code IconsScreen} is the same screen.
 */
final class IconsPage extends BorderPane {

    /** What to draw the icons on. */
    enum Backdrop {
        THEME("Current theme"), LIGHT("Light"), DARK("Dark");

        private final String label;

        Backdrop(String label) {
            this.label = label;
        }

        boolean dark() {
            return this == THEME ? FxIcons.isDark() : this == DARK;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int TILE_WIDTH = 150;   // fits "certificate-inspector"

    final ComboBox<IconCatalogue> pack = new ComboBox<>();
    final ComboBox<IconColour> colour = new ComboBox<>();
    final ComboBox<Integer> size = new ComboBox<>();
    final ComboBox<Backdrop> backdrop = new ComboBox<>();
    final DSearchField search = new DSearchField("Search icons");
    final Label count = new Label();
    final TilePane icons = new TilePane(4, 4);
    private final Consumer<String> copier;
    private boolean choosing;   // changing the choices from code: draw once, at the end

    IconsPage() {
        this(id -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(id);
            Clipboard.getSystemClipboard().setContent(content);
        });
    }

    /** @param copier puts an icon's id on the clipboard */
    IconsPage(Consumer<String> copier) {
        this.copier = copier;
        pack.getItems().setAll(IconCatalogue.values());
        colour.getItems().setAll(IconColour.values());
        backdrop.getItems().setAll(Backdrop.values());
        pack.setValue(IconCatalogue.JEWELS);
        colour.setValue(IconColour.DEFAULT);
        backdrop.setValue(Backdrop.THEME);
        offerSizes();

        FlowPane choices = new FlowPane(16, 8, choice("Icons", pack), choice("Colour", colour),
                choice("Size", size), choice("On", backdrop));
        HBox.setHgrow(search, Priority.ALWAYS);
        HBox find = new HBox(12, search, count);
        find.setAlignment(Pos.CENTER_LEFT);
        VBox top = new VBox(8, choices, find);
        top.setPadding(new Insets(8, 12, 8, 12));
        setTop(top);

        icons.setPadding(new Insets(8));
        ScrollPane scroll = new ScrollPane(icons);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        setCenter(scroll);

        Label hint = new Label("Click an icon, or press Space on it, to copy its id.");
        hint.setStyle("-fx-opacity: 0.65;");
        hint.setPadding(new Insets(6, 12, 6, 12));
        setBottom(hint);

        pack.valueProperty().addListener(o -> {
            choosing = true;
            offerSizes();
            choosing = false;
            draw();
        });
        colour.valueProperty().addListener(o -> draw());
        size.valueProperty().addListener(o -> draw());
        backdrop.valueProperty().addListener(o -> draw());
        search.onSearch(text -> draw());
        FxIcons.onChange(this::draw);
        visibleProperty().addListener(o -> draw());
    }

    private static HBox choice(String text, ComboBox<?> box) {
        Label label = new Label(text);
        label.setLabelFor(box);
        HBox pair = new HBox(6, label, box);
        pair.setAlignment(Pos.CENTER_LEFT);
        return pair;
    }

    /** Offers the chosen pack's sizes, keeping the current one if it has it. */
    private void offerSizes() {
        Integer was = size.getValue();
        size.getItems().setAll(pack.getValue().sizes());
        boolean keep = was != null && pack.getValue().sizes().contains(was);
        size.setValue(keep ? was : pack.getValue() == IconCatalogue.JEWELS ? 48 : 32);
    }

    /** Draws the icons the choices and the search ask for. Does nothing while the page is hidden. */
    private void draw() {
        if (choosing || !isVisible()) {
            return;
        }
        var found = pack.getValue().search(search.getText());
        count.setText(found.size() + " of " + pack.getValue().entries().size());
        String text = switch (backdrop.getValue()) {
            case THEME -> "";
            case LIGHT -> "-fx-text-fill: #243B50;";
            case DARK -> "-fx-text-fill: #D9E7F2;";
        };
        icons.setStyle(switch (backdrop.getValue()) {
            case THEME -> "";
            case LIGHT -> "-fx-background-color: white;";
            case DARK -> "-fx-background-color: #1E2A35;";
        });
        icons.getChildren().setAll(found.stream().map(entry -> tile(entry, text)).toList());
    }

    private Button tile(Entry entry, String textStyle) {
        Button tile = new Button(entry.id(), FxIcons.view(picture(entry), size.getValue()));
        tile.setContentDisplay(ContentDisplay.TOP);
        tile.setPrefWidth(Math.max(TILE_WIDTH, size.getValue() + 24));
        tile.setTooltip(new Tooltip(entry.label() + ", in " + entry.group()));
        tile.setOnAction(e -> {
            copier.accept(entry.id());
            DToast.success(this, "Copied " + entry.id());
        });
        // A plain tile that lights up under the mouse or the keyboard. Some themes fade the
        // buttons under the mouse: not here, where the colours are the point.
        Runnable style = () -> tile.setStyle(textStyle + " -fx-opacity: 1; -fx-effect: null; -fx-border-color: transparent;"
                + " -fx-background-color: "
                + (tile.isHover() || tile.isFocused() ? "rgba(128,128,128,0.28);" : "transparent;"));
        tile.hoverProperty().addListener(o -> style.run());
        tile.focusedProperty().addListener(o -> style.run());
        style.run();
        return tile;
    }

    /** The picture of {@code entry} as the choices above have it. */
    Optional<Image> picture(Entry entry) {
        return pack.getValue() == IconCatalogue.JEWELS
                ? FxIcons.jewel(entry.id(), size.getValue(), colour.getValue())
                : FxIcons.spectrum(entry.id(), size.getValue(), backdrop.getValue().dark(), colour.getValue());
    }
}

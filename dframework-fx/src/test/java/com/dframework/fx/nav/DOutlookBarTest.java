package com.dframework.fx.nav;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.fx.FxToolkit;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

class DOutlookBarTest {

    private final List<String> ran = new ArrayList<>();

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    private DOutlookBar bar() {
        DOutlookBar bar = new DOutlookBar();
        DOutlookBar.Group showcase = bar.addGroup("Showcase");
        showcase.addItem("Fields", null, () -> ran.add("fields"));
        showcase.addItem("Calls", null, () -> ran.add("calls"));
        DOutlookBar.Group tracker = bar.addGroup("Tracker 2");
        tracker.addItem("Time\nSheet", null, () -> ran.add("time sheet"));
        bar.addGroup("Admin");
        return bar;
    }

    private static List<String> headers(Node box) {
        return ((VBox) box).getChildren().stream().map(n -> ((Button) n).getText()).toList();
    }

    private static boolean selected(Node node) {
        return node.getPseudoClassStates().contains(PseudoClass.getPseudoClass("selected"));
    }

    @Test
    void firstGroupOpensWithTheOthersAtTheBottom() throws Exception {
        onFx(() -> {
            DOutlookBar bar = bar();
            assertThat(bar.getSelectedGroup().getTitle()).isEqualTo("Showcase");
            assertThat(headers(bar.getTop())).containsExactly("Showcase");
            assertThat(headers(bar.getBottom())).containsExactly("Tracker 2", "Admin");
            assertThat(bar.getSelectedItem()).as("nothing runs until chosen").isNull();
            assertThat(ran).isEmpty();
        });
    }

    @Test
    void clickingAHeaderOpensItsGroupAndMovesLaterHeadersDown() throws Exception {
        onFx(() -> {
            DOutlookBar bar = bar();
            Button tracker = (Button) ((VBox) bar.getBottom()).getChildren().get(0);
            tracker.fire();

            assertThat(bar.getSelectedGroup().getTitle()).isEqualTo("Tracker 2");
            assertThat(headers(bar.getTop())).containsExactly("Showcase", "Tracker 2");
            assertThat(headers(bar.getBottom())).containsExactly("Admin");
            assertThat(bar.getGroups().get(1).getItems().get(0).node().isVisible()).isTrue();
            assertThat(selected(tracker)).isTrue();
        });
    }

    @Test
    void aCommandRunsAndLeavesTheSelectedItemAsItIs() throws Exception {
        onFx(() -> {
            DOutlookBar bar = bar();
            DOutlookBar.Item calls = bar.getGroups().get(0).getItems().get(1);
            bar.setSelectedItem(calls);
            DOutlookBar.Item about = bar.getGroups().get(2).addCommand("About", null, () -> ran.add("about"));

            bar.setSelectedItem(about);   // as a click does

            assertThat(ran).containsExactly("calls", "about");
            assertThat(bar.getSelectedItem()).isSameAs(calls);
            assertThat(selected(calls.node())).isTrue();
            assertThat(selected(about.node())).isFalse();
            assertThat(bar.getSelectedGroup().getTitle()).isEqualTo("Showcase");
        });
    }

    @Test
    void selectingAnItemOpensItsGroupRunsItsActionAndMarksIt() throws Exception {
        onFx(() -> {
            DOutlookBar bar = bar();
            List<DOutlookBar.Item> changes = new ArrayList<>();
            bar.selectedItemProperty().addListener((o, was, now) -> changes.add(now));
            DOutlookBar.Item timeSheet = bar.getGroups().get(1).getItems().get(0);

            bar.setSelectedItem(timeSheet);

            assertThat(bar.getSelectedGroup().getTitle()).isEqualTo("Tracker 2");
            assertThat(ran).containsExactly("time sheet");
            assertThat(changes).containsExactly(timeSheet);
            assertThat(timeSheet.isSelected()).isTrue();
            assertThat(selected(timeSheet.node())).isTrue();
            assertThat(timeSheet.toString()).isEqualTo("Time Sheet");

            DOutlookBar.Item calls = bar.getGroups().get(0).getItems().get(1);
            calls.node().fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                    false, false, false, false, true, false, false, true, false, false, null));
            assertThat(ran).containsExactly("time sheet", "calls");
            assertThat(selected(timeSheet.node())).as("only one item is selected").isFalse();

            DOutlookBar.Item fields = bar.getGroups().get(0).getItems().get(0);
            fields.node().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.SPACE,
                    false, false, false, false));
            assertThat(ran).last().isEqualTo("fields");
        });
    }

    @Test
    void rejectsGroupsFromAnotherBar() throws Exception {
        onFx(() -> {
            DOutlookBar bar = bar();
            DOutlookBar.Group foreign = new DOutlookBar().addGroup("Elsewhere");
            assertThatThrownBy(() -> bar.setSelectedGroup(foreign)).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void aLongGroupScrollsWithoutSqueezingItsItems() throws Exception {
        onFx(() -> {
            DOutlookBar bar = new DOutlookBar();
            DOutlookBar.Group many = bar.addGroup("Many");
            for (int i = 0; i < 30; i++) {
                many.addItem("Item " + i, null, () -> { });
            }
            bar.addGroup("Other");
            Scene scene = new Scene(bar, 140, 300);
            bar.applyCss();
            bar.layout();

            ScrollPane scroller = bar.lookupAll(".d-outlook-scroller").stream().filter(Node::isVisible)
                    .map(ScrollPane.class::cast).findFirst().orElseThrow();
            double itemHeight = many.getItems().get(0).node().getHeight();
            assertThat(itemHeight).as("items keep their height").isGreaterThan(15);
            assertThat(many.getItems().get(29).node().getBoundsInParent().getMaxY())
                    .isGreaterThan(scroller.getViewportBounds().getHeight());

            bar.setSelectedItem(many.getItems().get(29));
            bar.layout();
            assertThat(scroller.getVvalue()).as("scrolled to the chosen item").isGreaterThan(0.9);
            assertThat(scene.getWidth()).isEqualTo(140);
        });
    }

    @Test
    void classicStyleAndBack() throws Exception {
        onFx(() -> {
            DOutlookBar bar = bar();
            bar.applyClassicStyle();
            assertThat(bar.getCenter().getStyle()).contains("rgba(172, 168, 153");
            Node caption = bar.getGroups().get(0).getItems().get(0).node().getChildren().get(0);
            assertThat(caption.getStyle()).contains("rgba(255, 255, 255");
            assertThat(((Button) ((VBox) bar.getTop()).getChildren().get(0)).getStyle())
                    .contains("rgba(236, 233, 216").contains("-fx-text-fill: rgba(0, 0, 0");

            bar.applyThemeStyle();
            assertThat(bar.getCenter().getStyle()).isEmpty();
            assertThat(caption.getStyle()).isEmpty();
            assertThat(bar.getItemForeground()).isNull();
            bar.setContentBackground(Color.NAVY);
            assertThat(bar.getCenter().getStyle()).contains("rgba(0, 0, 128");
        });
    }

    @Test
    void captionsAreDarkTextOnTheLightBarInJavaFxsOwnTheme() throws Exception {
        onFx(() -> {
            // Modena picks label colours from -fx-background; the bar once set it transparent,
            // which reads as dark and gave near-white captions.
            FxThemeManager.apply(FxTheme.MODENA);
            try {
                DOutlookBar bar = bar();
                new Scene(bar, 200, 400);
                bar.applyCss();
                bar.layout();
                Node calls = bar.getGroups().get(0).getItems().get(1).node();
                List<Node> parts = ((VBox) calls).getChildren();
                Label caption = (Label) parts.get(parts.size() - 1);
                assertThat(((Color) caption.getTextFill()).getBrightness()).isLessThan(0.5);
            } finally {
                FxThemeManager.apply(FxTheme.CUPERTINO_LIGHT);
            }
        });
    }

    @Test
    void anItemsIconCanChangeSizeAndThePaletteCanHaveItsOwn() throws Exception {
        onFx(() -> {
            DOutlookBar bar = bar();
            DOutlookBar.Item item = bar.getGroups().get(0).getItems().get(0);
            new Scene(bar, 140, 300);
            bar.applyCss();   // builds the scroll pane's skin, which holds the items
            Node node = bar.lookupAll(".d-outlook-item").iterator().next();
            assertThat(bar.getIconSize()).isEqualTo(DOutlookBar.DEFAULT_ICON_SIZE);
            assertThat(views(node)).isEmpty();   // no icon, no picture

            Image jewel = new WritableImage(96, 96);
            Image flat = new WritableImage(16, 16);
            item.setIcon(jewel);
            bar.setIconSize(48);
            assertThat(item.getIcon()).isSameAs(jewel);
            assertThat(views(node)).singleElement().satisfies(view -> {
                assertThat(view.getImage()).isSameAs(jewel);
                assertThat(view.getFitWidth()).isEqualTo(48);   // drawn at the bar's size, whatever the image's
            });
            assertThat(item.getPaletteIcon()).as("falls back to the bar's").isSameAs(jewel);

            item.setPaletteIcon(flat);
            assertThat(item.getPaletteIcon()).isSameAs(flat);

            item.setIcon(null);
            assertThat(views(node)).isEmpty();
            return null;
        });
    }

    private static List<ImageView> views(Node item) {
        return ((VBox) item).getChildren().stream()
                .filter(ImageView.class::isInstance).map(ImageView.class::cast).toList();
    }
}

package com.dframework.fx.nav;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.fx.FxToolkit;
import com.dframework.fx.nav.DBreadcrumbBar.Crumb;

class DBreadcrumbBarTest {

    private final List<Crumb> clicked = new ArrayList<>();

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    private DBreadcrumbBar bar(String... texts) {
        DBreadcrumbBar bar = new DBreadcrumbBar();
        bar.setPath(Arrays.stream(texts).map(Crumb::of).toList());
        bar.addCrumbListener(clicked::add);
        return bar;
    }

    private static List<String> texts(DBreadcrumbBar bar) {
        return bar.getPath().stream().map(Crumb::text).toList();
    }

    private static Hyperlink link(DBreadcrumbBar bar, String text) {
        return bar.crumbViews().stream().filter(n -> n instanceof Hyperlink h && h.getText().equals(text))
                .map(Hyperlink.class::cast).findFirst().orElseThrow();
    }

    @Test
    void pushPopAndTruncate() throws Exception {
        onFx(() -> {
            DBreadcrumbBar bar = bar("Home", "Reports");
            bar.push(Crumb.of("Customers"));
            assertThat(texts(bar)).containsExactly("Home", "Reports", "Customers");

            assertThat(bar.pop().text()).isEqualTo("Customers");
            bar.push(Crumb.of("Calls"));
            bar.truncate(0);
            assertThat(texts(bar)).containsExactly("Home");
            assertThat(bar.pop().text()).isEqualTo("Home");
            assertThat(bar.pop()).isNull();

            assertThatThrownBy(() -> bar.truncate(5)).isInstanceOf(IndexOutOfBoundsException.class);
        });
    }

    @Test
    void lastCrumbIsBoldTextTheRestAreLinks() throws Exception {
        onFx(() -> {
            List<Node> views = bar("Home", "Reports", "Customers").crumbViews();
            assertThat(views.subList(0, 2)).allMatch(Hyperlink.class::isInstance);
            assertThat(views.get(2)).isInstanceOfSatisfying(Label.class, l -> {
                assertThat(l.getText()).isEqualTo("Customers");
                assertThat(l.getStyleClass()).contains("d-crumb-current");
            });
        });
    }

    @Test
    void clickingACrumbTrimsThePathAndNotifies() throws Exception {
        onFx(() -> {
            DBreadcrumbBar bar = bar("Home", "Reports", "Customers");
            Crumb reports = bar.getPath().get(1);

            link(bar, "Reports").fire();

            assertThat(texts(bar)).containsExactly("Home", "Reports");
            assertThat(clicked).containsExactly(reports);
        });
    }

    @Test
    void trimmingCanBeTurnedOff() throws Exception {
        onFx(() -> {
            DBreadcrumbBar bar = bar("Home", "Reports", "Customers");
            bar.setTruncateOnClick(false);
            bar.select(0);
            assertThat(texts(bar)).hasSize(3);
            assertThat(clicked).extracting(Crumb::text).containsExactly("Home");
        });
    }

    @Test
    void thePathIsAPropertyWithANewListEachChange() throws Exception {
        onFx(() -> {
            DBreadcrumbBar bar = new DBreadcrumbBar();
            List<List<Crumb>> changes = new ArrayList<>();
            bar.pathProperty().addListener((o, was, now) -> changes.add(now));
            bar.push(Crumb.of("Home"));
            bar.push(Crumb.of("Reports"));
            assertThat(changes).hasSize(2);
            assertThat(changes.get(1)).extracting(Crumb::text).containsExactly("Home", "Reports");
            assertThatThrownBy(() -> bar.getPath().add(Crumb.of("x"))).isInstanceOf(UnsupportedOperationException.class);
        });
    }

    @Test
    void foldsMiddleCrumbsWhenNarrowKeepingFirstAndLast() throws Exception {
        onFx(() -> {
            DBreadcrumbBar bar = bar("DFramework", "Tracker 2", "Reports", "Customers by region", "Call #1283");
            Scene scene = new Scene(new StackPane(bar), 1000, 40);
            bar.applyCss();
            bar.resize(bar.prefWidth(-1), bar.prefHeight(-1));
            bar.layout();
            assertThat(bar.isCollapsed()).isFalse();
            assertThat(bar.ellipsis().isVisible()).isFalse();

            bar.resize(bar.minWidth(-1) + 10, bar.prefHeight(-1));
            bar.layout();

            assertThat(bar.isCollapsed()).isTrue();
            List<Node> views = bar.crumbViews();
            assertThat(views.get(0).isVisible()).isTrue();
            assertThat(views.get(1).isVisible()).as("Tracker 2 folded").isFalse();
            assertThat(views.get(4).isVisible()).isTrue();
            assertThat(bar.ellipsis().isVisible()).isTrue();
            assertThat(bar.minWidth(-1)).isLessThan(bar.prefWidth(-1));
            assertThat(scene.getWidth()).isEqualTo(1000);
        });
    }

    @Test
    void theEllipsisMenuOffersTheFoldedCrumbs() throws Exception {
        onFx(() -> {
            DBreadcrumbBar bar = bar("DFramework", "Tracker 2", "Reports", "Customers by region", "Call #1283");
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(bar), 1000, 40));
            stage.show();
            try {
                bar.resize(bar.minWidth(-1) + 10, bar.prefHeight(-1));
                bar.layout();
                bar.ellipsis().fire();

                ContextMenu menu = Window.getWindows().stream().filter(ContextMenu.class::isInstance)
                        .map(ContextMenu.class::cast).filter(ContextMenu::isShowing).findFirst().orElseThrow();
                assertThat(menu.getItems()).extracting(i -> i.getText()).startsWith("Tracker 2");
                menu.getItems().get(0).fire();
                menu.hide();

                assertThat(texts(bar)).containsExactly("DFramework", "Tracker 2");
                assertThat(clicked).extracting(Crumb::text).containsExactly("Tracker 2");
            } finally {
                stage.close();
            }
        });
    }
}

package com.dframework.fx.nav;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Side;
import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;

import com.dframework.core.nav.BreadcrumbFolding;

/**
 * A breadcrumb trail, such as {@code Home › Reports › Customers}: the JavaFX
 * twin of the Swing {@code DBreadcrumbBar}. Every crumb but the last is a
 * link back to that level.
 *
 * <pre>{@code
 * DBreadcrumbBar crumbs = new DBreadcrumbBar();
 * crumbs.setPath(Crumb.of("Home", home), Crumb.of("Reports", reports));
 * crumbs.push(Crumb.of("Customers", customers));
 * crumbs.addCrumbListener(crumb -> show(crumb.value()));
 * }</pre>
 *
 * <p>Clicking a crumb trims the path back to it (see
 * {@link #setTruncateOnClick(boolean)}) and tells the listeners. When the
 * path is too long for the space, middle crumbs fold into a "…" menu; the
 * first and last always stay visible. The folding rule is core's
 * {@link BreadcrumbFolding}, the same as in Swing.
 */
public class DBreadcrumbBar extends Region {

    /** One level of the trail. {@code value} is yours, e.g. the screen it stands for. */
    public record Crumb(String text, Image icon, Object value) {

        public Crumb {
            Objects.requireNonNull(text, "text");
        }

        public static Crumb of(String text) {
            return new Crumb(text, null, null);
        }

        public static Crumb of(String text, Object value) {
            return new Crumb(text, null, value);
        }
    }

    private static final String STYLESHEET = Objects.requireNonNull(
            DBreadcrumbBar.class.getResource("/com/dframework/fx/dframework-fx.css"), "dframework-fx.css").toExternalForm();

    private final ReadOnlyObjectWrapper<List<Crumb>> path = new ReadOnlyObjectWrapper<>(this, "path", List.of());
    private final List<Consumer<Crumb>> listeners = new CopyOnWriteArrayList<>();
    private final List<Node> crumbViews = new ArrayList<>();
    private final List<Label> separators = new ArrayList<>();
    private final Hyperlink ellipsis = new Hyperlink("…");
    private final Label ellipsisSeparator = new Label();
    private String separator = "›";
    private boolean truncateOnClick = true;
    /** Crumbs 1..hidden are folded into the "…" menu by the last layout. */
    private int hidden;

    public DBreadcrumbBar() {
        getStyleClass().add("d-breadcrumb-bar");
        getStylesheets().add(STYLESHEET);
        setPadding(new Insets(4, 8, 4, 8));
        setAccessibleRole(AccessibleRole.TOOL_BAR);
        setAccessibleText("Breadcrumb");
        ellipsis.setTooltip(new Tooltip("Show hidden levels"));
        ellipsis.setOnAction(e -> {
            ellipsis.setVisited(false);
            showHiddenMenu();
        });
        rebuild();
    }

    /** The current path, first to last, as an unmodifiable list; a new list each time it changes. */
    public final ReadOnlyObjectProperty<List<Crumb>> pathProperty() {
        return path.getReadOnlyProperty();
    }

    public final List<Crumb> getPath() {
        return path.get();
    }

    public void setPath(List<Crumb> crumbs) {
        crumbs.forEach(c -> Objects.requireNonNull(c, "crumb"));
        path.set(List.copyOf(crumbs));
        rebuild();
    }

    public void setPath(Crumb... crumbs) {
        setPath(List.of(crumbs));
    }

    /** Adds a crumb at the end. */
    public void push(Crumb crumb) {
        List<Crumb> next = new ArrayList<>(getPath());
        next.add(Objects.requireNonNull(crumb, "crumb"));
        setPath(next);
    }

    /** Removes and returns the last crumb, or {@code null} if the path is empty. */
    public Crumb pop() {
        List<Crumb> next = new ArrayList<>(getPath());
        if (next.isEmpty()) {
            return null;
        }
        Crumb last = next.remove(next.size() - 1);
        setPath(next);
        return last;
    }

    /** Keeps crumbs {@code 0..index} and drops the rest. */
    public void truncate(int index) {
        if (index < 0 || index >= getPath().size()) {
            throw new IndexOutOfBoundsException(index);
        }
        setPath(getPath().subList(0, index + 1));
    }

    /** Called when the user clicks a crumb (after the path is trimmed, if that is on). */
    public void addCrumbListener(Consumer<Crumb> listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void removeCrumbListener(Consumer<Crumb> listener) {
        listeners.remove(listener);
    }

    /** Whether clicking a crumb trims the path back to it. Default true. */
    public void setTruncateOnClick(boolean truncateOnClick) {
        this.truncateOnClick = truncateOnClick;
    }

    public boolean isTruncateOnClick() {
        return truncateOnClick;
    }

    /** The text between crumbs. Default "›". */
    public void setSeparator(String separator) {
        this.separator = Objects.requireNonNull(separator, "separator");
        rebuild();
    }

    /** Clicks crumb {@code index}, as the user would. */
    public void select(int index) {
        Crumb crumb = getPath().get(index);
        if (truncateOnClick) {
            truncate(index);
        }
        listeners.forEach(listener -> listener.accept(crumb));
    }

    /** Whether some crumbs are currently folded into the "…" menu. */
    public boolean isCollapsed() {
        return hidden > 0;
    }

    /** For tests: the nodes showing the crumbs, first to last. */
    List<Node> crumbViews() {
        return List.copyOf(crumbViews);
    }

    /** For tests: the "…" link. */
    Hyperlink ellipsis() {
        return ellipsis;
    }

    private void rebuild() {
        getChildren().clear();
        crumbViews.clear();
        separators.clear();
        List<Crumb> crumbs = getPath();
        for (int i = 0; i < crumbs.size(); i++) {
            Crumb crumb = crumbs.get(i);
            Node view;
            if (i == crumbs.size() - 1) {
                Label current = new Label(crumb.text(), icon(crumb));
                current.getStyleClass().add("d-crumb-current");
                current.setAccessibleHelp("Current level");
                current.setMinWidth(0);   // the last crumb shortens with "…" when space runs out
                view = current;
            } else {
                int index = i;
                Hyperlink link = new Hyperlink(crumb.text(), icon(crumb));
                link.getStyleClass().add("d-crumb");
                link.setOnAction(e -> {
                    link.setVisited(false);
                    select(index);
                });
                view = link;
                Label sep = separatorLabel();
                separators.add(sep);
            }
            crumbViews.add(view);
            getChildren().add(view);
            if (i < separators.size()) {
                getChildren().add(separators.get(i));
            }
        }
        ellipsisSeparator.setText(separator);
        ellipsisSeparator.getStyleClass().setAll("label", "d-crumb-separator");
        getChildren().addAll(ellipsis, ellipsisSeparator);
        requestLayout();
    }

    private static Node icon(Crumb crumb) {
        if (crumb.icon() == null) {
            return null;
        }
        ImageView view = new ImageView(crumb.icon());
        view.setFitHeight(16);
        view.setPreserveRatio(true);
        return view;
    }

    private Label separatorLabel() {
        Label sep = new Label(separator);
        sep.getStyleClass().add("d-crumb-separator");
        return sep;
    }

    private double separatorWidth() {
        return snapSizeX((separators.isEmpty() ? ellipsisSeparator : separators.get(0)).prefWidth(-1));
    }

    private double prefWidthOf(Node node) {
        return snapSizeX(node.prefWidth(-1));
    }

    @Override
    protected double computePrefWidth(double height) {
        double[] widths = crumbViews.stream().mapToDouble(this::prefWidthOf).toArray();
        return snappedLeftInset() + snappedRightInset()
                + BreadcrumbFolding.width(widths, separatorWidth(), prefWidthOf(ellipsis), 0);
    }

    /** Room for first › … › last, so layouts may shrink the bar and let it fold. */
    @Override
    protected double computeMinWidth(double height) {
        int n = crumbViews.size();
        double width = 0;
        if (n > 0) {
            width += prefWidthOf(crumbViews.get(0));
        }
        if (n > 1) {
            width += separatorWidth() + crumbViews.get(n - 1).minWidth(-1);
        }
        if (n > 2) {
            width += prefWidthOf(ellipsis) + separatorWidth();
        }
        return snappedLeftInset() + snappedRightInset() + width;
    }

    @Override
    protected double computePrefHeight(double width) {
        double height = ellipsis.prefHeight(-1);
        for (Node view : crumbViews) {
            height = Math.max(height, view.prefHeight(-1));
        }
        return snappedTopInset() + snappedBottomInset() + height;
    }

    @Override
    protected void layoutChildren() {
        double left = snappedLeftInset();
        double top = snappedTopInset();
        double available = getWidth() - left - snappedRightInset();
        double height = getHeight() - top - snappedBottomInset();
        int n = crumbViews.size();
        double[] widths = crumbViews.stream().mapToDouble(this::prefWidthOf).toArray();
        hidden = BreadcrumbFolding.hiddenCount(widths, separatorWidth(), prefWidthOf(ellipsis), available);

        double x = left;
        for (int i = 0; i < n; i++) {
            Node view = crumbViews.get(i);
            boolean folded = i >= 1 && i <= hidden;
            view.setVisible(!folded);
            if (i < separators.size()) {
                separators.get(i).setVisible(!folded);
            }
            if (folded) {
                continue;
            }
            double w = widths[i];
            if (i == n - 1) {
                w = Math.max(0, Math.min(w, left + available - x));   // the last crumb shortens if need be
            }
            layoutInArea(view, x, top, w, height, 0, HPos.LEFT, VPos.CENTER);
            x += w;
            if (i < separators.size()) {
                double sw = prefWidthOf(separators.get(i));
                layoutInArea(separators.get(i), x, top, sw, height, 0, HPos.CENTER, VPos.CENTER);
                x += sw;
            }
            if (i == 0 && hidden > 0) {
                double ew = prefWidthOf(ellipsis);
                layoutInArea(ellipsis, x, top, ew, height, 0, HPos.LEFT, VPos.CENTER);
                x += ew;
                double sw = prefWidthOf(ellipsisSeparator);
                layoutInArea(ellipsisSeparator, x, top, sw, height, 0, HPos.CENTER, VPos.CENTER);
                x += sw;
            }
        }
        ellipsis.setVisible(hidden > 0);
        ellipsisSeparator.setVisible(hidden > 0);
    }

    private void showHiddenMenu() {
        if (hidden == 0) {
            return;
        }
        ContextMenu menu = new ContextMenu();
        for (int i = 1; i <= hidden; i++) {
            int index = i;
            Crumb crumb = getPath().get(i);
            MenuItem item = new MenuItem(crumb.text(), icon(crumb));
            item.setOnAction(e -> select(index));
            menu.getItems().add(item);
        }
        menu.show(ellipsis, Side.BOTTOM, 0, 0);
    }
}

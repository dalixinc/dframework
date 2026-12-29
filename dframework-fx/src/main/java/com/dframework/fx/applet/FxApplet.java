package com.dframework.fx.applet;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.WindowEvent;

import com.dframework.core.CloseAction;
import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconSet;
import com.dframework.fx.DStage;
import com.dframework.fx.FxIcons;
import com.dframework.fx.command.DCommandPalette;
import com.dframework.fx.menu.DContextMenu;
import com.dframework.fx.nav.DBreadcrumbBar;
import com.dframework.fx.nav.DBreadcrumbBar.Crumb;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

/**
 * A whole application built from its {@link AppletConfig}: the JavaFX twin of
 * Swing's {@code DApplet}. The two read the same file and share what people
 * choose in the plugins, but each keeps its own theme.
 *
 * <pre>{@code
 * FxApplet applet = FxApplet.create(AppletReader.read(Path.of("disk-doctor.json")));
 * applet.stage().show();
 * }</pre>
 *
 * <p>Use it on the JavaFX Application Thread.
 */
public final class FxApplet {

    /** Where applets' settings are: one child node per applet id. */
    private static final String SETTINGS_NODE = "com/dframework/applets";

    private static final String THEME = "fxTheme";
    private static final String ICON_SET = "iconSet";

    private final AppletConfig config;
    private final Preferences settings;
    private final FxPluginHost host;
    private final DOutlookBar bar = new DOutlookBar();
    private final StackPane screens = new StackPane();
    private final DStage stage;
    /** In the same order as the bar's items. */
    private final List<FxPluginPane> panes;
    private final Menu file = new Menu("File");
    private final Menu help = new Menu("Help");
    private int fileCommands;
    private Runnable about = this::showUsualAbout;

    /**
     * Builds the applet from the plugins on the module path or class path, ready to show.
     *
     * @throws AppletException if there's no such theme in JavaFX, or a plugin doesn't understand its settings
     */
    public static FxApplet create(AppletConfig config) throws AppletException {
        return new FxApplet(config, FxPluginHost::discover, AuditLog.getDefault(),
                Preferences.userRoot().node(SETTINGS_NODE).node(config.id()));
    }

    /**
     * @param discover finds the installed plugins, with new instances each time
     * @param settings where to keep the applet's settings; tests pass a throwaway node
     */
    public FxApplet(AppletConfig config, Supplier<List<FxPlugin>> discover, AuditLog auditLog, Preferences settings)
            throws AppletException {
        this.config = config;
        this.settings = settings;
        FxTheme start = startingTheme(config);
        this.host = new FxPluginHost(auditLog, settings.node("plugins"));

        // Before anything is drawn, and the icons before the bar asks for them.
        FxThemeManager.apply(theme(settings.get(THEME, "")).orElse(start));
        DIcons.setIconSet(savedIconSet());
        bar.setIconSize(DIcons.barIconSize(DIcons.iconSet()));
        DIcons.addIconSetListener(set -> bar.setIconSize(DIcons.barIconSize(set)));

        this.panes = host.addToOutlookBar(bar, config, discover, this::show);
        panes.forEach(pane -> pane.setVisible(false));   // a plugin starts the first time it's shown
        screens.getChildren().addAll(panes);
        BorderPane main = new BorderPane(screens);
        if (config.breadcrumbs()) {
            main.setTop(breadcrumbs());
        }
        BorderPane root = new BorderPane(main);
        root.setTop(menus());
        root.setLeft(bar);
        this.stage = DStage.builder()
                .title(config.name())
                .icon(DFramework.appIcon())
                .content(root)
                .size(1000, 640)
                .closeAction(CloseAction.EXIT)
                .rememberBounds("applet.fx." + config.id())
                .build();
        DCommandPalette.install(stage).addOutlookBar(bar).addPluginHost(host);
        DContextMenu.install(stage, this::showAbout).setAboutText("About " + config.name());
        bar.setSelectedItem(bar.getGroups().get(0).getItems().get(0));
    }

    /** The window, not yet shown. */
    public DStage stage() {
        return stage;
    }

    /** Its plugins, for setting the AI assistant, say. */
    public FxPluginHost host() {
        return host;
    }

    public DOutlookBar bar() {
        return bar;
    }

    /**
     * The first plugin's view of this class, for an App Deck's own menu commands to use, and goes to its screen. Empty if
     * there's none, or it hasn't been shown yet.
     */
    public <T extends Node> Optional<T> goTo(Class<T> view) {
        for (int i = 0; i < panes.size(); i++) {
            Optional<Node> found = panes.get(i).getView();
            if (found.filter(view::isInstance).isPresent()) {
                bar.setSelectedItem(bar.getGroups().stream().flatMap(group -> group.getItems().stream()).toList().get(i));
                return found.map(view::cast);
            }
        }
        return Optional.empty();
    }

    /** Stops the plugins' background work. Call it as the application exits. */
    public void dispose() {
        host.disposeAll();
    }

    private void show(FxPluginPane pane) {
        screens.getChildren().forEach(each -> each.setVisible(each == pane));
    }

    private static FxTheme startingTheme(AppletConfig config) throws AppletException {
        if (config.fxTheme().isEmpty()) {
            return FxTheme.PRIMER_LIGHT;
        }
        return theme(config.fxTheme()).orElseThrow(() -> new AppletException(config.name() + ": JavaFX has no theme called \""
                + config.fxTheme() + "\". It has " + Arrays.stream(FxTheme.values()).map(FxTheme::displayName)
                .collect(Collectors.joining(", "))));
    }

    private static Optional<FxTheme> theme(String name) {
        return Arrays.stream(FxTheme.values()).filter(theme -> theme.displayName().equals(name)).findFirst();
    }

    private IconSet savedIconSet() {
        String saved = settings.get(ICON_SET, "");
        return Arrays.stream(IconSet.values()).filter(set -> set.name().equals(saved)).findFirst()
                .or(config::iconSet).orElse(IconSet.JEWELS);
    }

    /** The applet, the group and the plugin. The first two go to their first plugin. */
    private DBreadcrumbBar breadcrumbs() {
        DBreadcrumbBar crumbs = new DBreadcrumbBar();
        Runnable sync = () -> {
            DOutlookBar.Item item = bar.getSelectedItem();
            if (item != null) {
                crumbs.setPath(
                        new Crumb(config.name(), FxIcons.small("dframework", 16).orElse(null), bar.getGroups().get(0).getItems().get(0)),
                        Crumb.of(item.group().getTitle(), item.group().getItems().get(0)),
                        Crumb.of(item.getText(), item));
            }
        };
        bar.selectedItemProperty().addListener(o -> sync.run());
        FxIcons.onChange(sync);
        crumbs.addCrumbListener(crumb -> {
            if (crumb.value() instanceof DOutlookBar.Item item && item != bar.getSelectedItem()) {
                bar.setSelectedItem(item);
            } else {
                sync.run();   // already there: put the trail back as it was
            }
        });
        return crumbs;
    }

    private MenuBar menus() {
        MenuItem exit = new MenuItem("Exit");
        exit.setOnAction(e -> stage.fireEvent(new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST)));

        Menu theme = new Menu("Theme");
        ToggleGroup themes = new ToggleGroup();
        for (FxTheme each : FxTheme.values()) {
            RadioMenuItem item = new RadioMenuItem(each.displayName());
            item.setToggleGroup(themes);
            item.setSelected(FxThemeManager.current().orElse(null) == each);
            item.setOnAction(e -> {
                FxThemeManager.apply(each);
                settings.put(THEME, each.displayName());
            });
            theme.getItems().add(item);
        }
        Menu icons = new Menu("Icon Set");
        ToggleGroup sets = new ToggleGroup();
        for (IconSet set : IconSet.values()) {
            RadioMenuItem item = new RadioMenuItem(set.displayName());
            item.setToggleGroup(sets);
            item.setSelected(DIcons.iconSet() == set);
            item.setOnAction(e -> {
                DIcons.setIconSet(set);
                settings.put(ICON_SET, set.name());
            });
            icons.getItems().add(item);
        }
        theme.getItems().addAll(new SeparatorMenuItem(), icons);

        MenuItem about = new MenuItem("About " + config.name());
        about.setOnAction(e -> showAbout());
        file.getItems().add(exit);
        help.getItems().add(about);
        return new MenuBar(file, theme, help);
    }

    /**
     * Adds a command to the top of the File menu, above the App Deck's own, in the order they're added. For an App Deck
     * that runs as its own application and has files to open and save.
     *
     * @param shortcut the keys that do it too, or null for none
     */
    public FxApplet addFileCommand(String text, KeyCombination shortcut, Runnable run) {
        MenuItem item = new MenuItem(text);
        item.setAccelerator(shortcut);
        item.setOnAction(e -> run.run());
        if (fileCommands == 0) {
            file.getItems().add(0, new SeparatorMenuItem());
        }
        file.getItems().add(fileCommands++, item);
        return this;
    }

    /**
     * Adds a menu inside the <b>File</b> menu, after the commands from {@link #addFileCommand} so far, such as the latest
     * files. It's emptied and filled again each time the File menu opens.
     */
    public FxApplet addFileList(String text, Consumer<Menu> fill) {
        Menu list = new Menu(text);
        file.addEventHandler(Menu.ON_SHOWING, e -> {
            if (e.getTarget() == file) {
                list.getItems().clear();
                fill.accept(list);
            }
        });
        if (fileCommands == 0) {
            file.getItems().add(0, new SeparatorMenuItem());
        }
        file.getItems().add(fileCommands++, list);
        return this;
    }

    /**
     * Adds a command to the Help menu, above About, in the order they're added.
     *
     * @param shortcut the keys that do it too, such as F1, or null for none. The command palette gives up F1 to it
     */
    public FxApplet addHelpCommand(String text, KeyCombination shortcut, Runnable run) {
        MenuItem item = new MenuItem(text);
        item.setAccelerator(shortcut);
        item.setOnAction(e -> run.run());
        help.getItems().add(help.getItems().size() - 1, item);
        return this;
    }

    /**
     * Adds something to do to the Outlook bar, below the App Deck's own groups, in the order they're added. The screen that's
     * open stays open. For an App Deck that runs as its own application, such as its help in an <b>Admin</b> group.
     *
     * @param group  the group's title. It's added if there isn't one
     * @param iconId one of {@link DIcons}' ids
     */
    public FxApplet addBarCommand(String group, String text, String iconId, Runnable run) {
        DOutlookBar.Item item = bar.getGroups().stream().filter(each -> each.getTitle().equals(group)).findFirst()
                .orElseGet(() -> bar.addGroup(group)).addCommand(text, null, run);
        Runnable icons = () -> {
            int size = DIcons.barIconSize(DIcons.iconSet());
            item.setIcon(FxIcons.large(iconId, size).or(() -> FxIcons.spectrum(iconId, size)).orElse(null));
            item.setPaletteIcon(FxIcons.spectrum(iconId, 16).orElse(null));
        };
        icons.run();
        FxIcons.onChange(icons);
        return this;
    }

    /**
     * Shows this in place of the usual About box, for an App Deck that runs as its own application and has its own.
     * Help › About and the right-click menu both open it.
     */
    public FxApplet setAbout(Runnable showAbout) {
        this.about = java.util.Objects.requireNonNull(showAbout);
        return this;
    }

    private void showAbout() {
        about.run();
    }

    /** Help › About: the App Deck's name, and what it's made with. The right-click menu opens it too. */
    private void showUsualAbout() {
        Alert box = new Alert(Alert.AlertType.INFORMATION);
        box.initOwner(stage);
        box.setTitle("About " + config.name());
        box.setHeaderText(config.name());
        box.setContentText("Made with " + DFramework.nameAndVersion() + ".\nJava " + Runtime.version());
        box.showAndWait();
    }
}

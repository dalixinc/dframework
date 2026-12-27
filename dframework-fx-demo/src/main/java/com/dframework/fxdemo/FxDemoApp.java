package com.dframework.fxdemo;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.prefs.Preferences;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.Image;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import com.dframework.fx.DStage;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.command.DCommandPalette;
import com.dframework.fx.menu.DContextMenu;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.nav.DBreadcrumbBar.Crumb;
import com.dframework.fx.nav.DBreadcrumbBar;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxMetaCreator;
import com.dframework.fx.plugin.FxPluginManager;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.core.CloseAction;
import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.field.InputFilter;
import com.dframework.core.field.Validator;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconSet;
import com.dframework.fx.FxIcons;
import com.dframework.fx.applet.FxApplet;
import com.dframework.serve.WebLauncher;
import com.dframework.webapi.WebApi;

/** The JavaFX showcase: a stage, live themes, validated fields, and every plugin on the module path. */
public final class FxDemoApp extends Application {

    private static final Preferences PREFS = Preferences.userRoot().node("com/dframework/fxdemo");

    private final Label status = new Label();
    private final ToggleGroup themes = new ToggleGroup();
    private final FxPluginHost host = new FxPluginHost();
    /** Serves DFramework Web for the Web group, once someone opens it. */
    private final WebLauncher web = new WebLauncher(WebApi.forDemos());   // with Local dig for DNS Dig
    /** What's running instead of the demo, if anything is. */
    private FxApplet applet;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage ignored) {
        List<String> args = getParameters().getRaw();
        if (args.size() == 2 && args.get(0).equals("--applet")) {
            runApplet(args.get(1));
            return;
        }
        FxTheme theme = FxTheme.PRIMER_LIGHT;
        try {
            theme = FxTheme.valueOf(PREFS.get("theme", theme.name()));
        } catch (IllegalArgumentException unknown) {
            // keep the default
        }
        FxThemeManager.apply(theme);
        DIcons.setIconSet(savedIconSet());

        BorderPane root = new BorderPane();
        StackPane screens = new StackPane();
        DBreadcrumbBar crumbs = new DBreadcrumbBar();
        DOutlookBar nav = navigation(screens, crumbs);
        linkBreadcrumbs(nav, crumbs);
        root.setTop(menus(nav));
        root.setLeft(nav);
        root.setCenter(new BorderPane(screens, crumbs, null, null, null));
        root.setBottom(statusBar());

        DStage stage = DStage.builder()
                .title("Master Studio for JavaFX")
                .icon(DFramework.appIcon())   // shared with the Swing library
                .content(root)
                .size(820, 560)
                .closeAction(CloseAction.CONFIRM_EXIT)
                .rememberBounds("fxdemo.main")
                .show();

        // Ctrl+Shift+P or F1: the menus, every plugin's commands, and "Go to" every screen.
        DCommandPalette.install(stage)
                .addOutlookBar(nav)
                .addPluginHost(host);
        // Right-click anywhere: Copy, Cut and Paste for the place clicked, then Command palette and About.
        DContextMenu.install(stage, this::showAbout);
    }

    @Override
    public void stop() {
        host.disposeAll();
        web.stop();   // its server would otherwise keep the program running
        if (applet != null) {
            applet.dispose();
        }
    }

    /** Runs an application described by a file, rather than the demo. */
    private void runApplet(String name) {
        try {
            applet = FxApplet.create(applet(name));
            applet.stage().show();
        } catch (AppletException | IOException e) {
            System.err.println(e.getMessage());
            Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
            box.setHeaderText("This application can't start");
            box.showAndWait();
            Platform.exit();
        }
    }

    /**
     * The applet to run instead of the demo.
     *
     * @param name one that comes with the demo, such as "disk-doctor", or the path of a file
     */
    private static AppletConfig applet(String name) throws AppletException, IOException {
        try (InputStream bundled = FxDemoApp.class.getResourceAsStream("/applets/" + name + ".json")) {
            return bundled == null ? AppletReader.read(Path.of(name))
                    : AppletReader.read(name + ".json", new String(bundled.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /**
     * The Outlook bar, as in the Swing demo: the showcase screens, then every
     * plugin found on the module path (such as DNS Dig, from dframework-dig-fx),
     * grouped by category, and the Plugin Manager and Meta Creator. Nothing here names a plugin.
     * Package-private so a test can build every screen, as starting the demo does.
     */
    DOutlookBar navigation(StackPane screens, DBreadcrumbBar crumbs) {
        DOutlookBar bar = new DOutlookBar();
        // Jewels are drawn for 48 pixels and up; the flat and classic icons for 32.
        bar.setIconSize(DIcons.barIconSize(DIcons.iconSet()));
        DIcons.addIconSetListener(set -> bar.setIconSize(DIcons.barIconSize(set)));
        DOutlookBar.Group showcase = bar.addGroup("Showcase");
        addScreen(showcase, screens, "Fields", "check.GIF", "fields", form());
        addScreen(showcase, screens, "Calls", "BOOK02.GIF", "table", CallsPage.create(crumbs));
        addScreen(showcase, screens, "Icons", "palette.GIF", "showcase", new IconsPage());

        host.addInstalled(bar, pane -> {
            if (pane.getParent() == null) {
                screens.getChildren().add(pane);   // the first time, or a new copy after being turned off and on
            }
            show(screens, pane);
        });
        DOutlookBar.Group admin = bar.addGroup("Admin");
        addScreen(admin, screens, "Plugin\nManager", "check.GIF", "plugins", new FxPluginManager(host));
        // Builds applet files like Disk Doctor. Its Test run starts this demo again, with --applet and the file.
        FxMetaCreator creator = new FxMetaCreator(host);
        creator.allowTestRun(FxDemoApp.class);
        // Export App Deck…: a zip of the App Deck, from this demo's own jars, or from DFramework Web's build.
        creator.allowExport(() -> WebLauncher.forExport(FxDemoApp.class));
        addScreen(admin, screens, "Meta\nCreator", "BOOK02.GIF", "applet-builder", creator);
        // App Decks that run as their own application, each started in its own window and process.
        DOutlookBar.Group decks = bar.addGroup("App Decks");
        addScreen(decks, screens, "Tracker\nThree", "company.gif", "tracker",
                new DeckPage(DeckPage.TRACKER_THREE, DeckPage.TRACKER_THREE_WEB, DeckPage.TRACKER_THREE_INTRO,
                        "tracker"));
        addScreen(decks, screens, "DScribbler", "BOOK02.GIF", "notes",
                new DeckPage(DeckPage.DSCRIBBLER, DeckPage.DSCRIBBLER_WEB, DeckPage.DSCRIBBLER_INTRO,
                        "notes"));
        addScreen(decks, screens, "DVisualiser", "palette.GIF", "processes",
                new DeckPage(DeckPage.DVISUALISER, DeckPage.DVISUALISER_WEB, DeckPage.DVISUALISER_INTRO,
                        "processes"));
        addScreen(decks, screens, "DPaint", "palette.GIF", "theme",
                new DeckPage(DeckPage.DPAINT, DeckPage.DPAINT_WEB, DeckPage.DPAINT_INTRO, "theme"));
        // DFramework Web, the browser version in web/: served on this computer and opened in the browser.
        addScreen(bar.addGroup(WebLauncher.GROUP), screens, "DFramework\nWeb", "palette.GIF", "dframework",
                new WebPage(web));
        return bar;
    }

    /**
     * Keeps the trail as DFramework › group › screen, and makes its crumbs
     * work: DFramework goes to the first screen, a group to its first screen.
     */
    private static void linkBreadcrumbs(DOutlookBar nav, DBreadcrumbBar crumbs) {
        Runnable sync = () -> {
            DOutlookBar.Item item = nav.getSelectedItem();
            crumbs.setPath(
                    new Crumb("DFramework", FxIcons.small("dframework", 16).orElse(null),
                            nav.getGroups().get(0).getItems().get(0)),
                    Crumb.of(item.group().getTitle(), item.group().getItems().get(0)),
                    Crumb.of(item.getText().replace('\n', ' '), item));
        };
        nav.selectedItemProperty().addListener(o -> sync.run());
        FxIcons.onChange(sync);   // the home crumb's icon follows the icon set and theme
        crumbs.addCrumbListener(crumb -> {
            if (crumb.value() instanceof DOutlookBar.Item item && item != nav.getSelectedItem()) {
                nav.setSelectedItem(item);
            } else {
                sync.run();   // already there: put the trail back as it was
            }
        });
        nav.setSelectedItem(nav.getGroups().get(0).getItems().get(0));
    }

    /**
     * Adds a screen and its Outlook bar item. The item shows {@code iconId}'s
     * jewel or flat icon, or the {@code classic} GIF under the Classic icon set.
     */
    private static void addScreen(DOutlookBar.Group group, StackPane screens, String title, String classic,
            String iconId, Node screen) {
        screens.getChildren().add(screen);
        screen.setVisible(false);
        Image old = new Image(Objects.requireNonNull(FxDemoApp.class.getResource("icons/" + classic), classic)
                .toExternalForm());
        DOutlookBar.Item item = group.addItem(title, barIcon(iconId, old), () -> show(screens, screen));
        item.setPaletteIcon(FxIcons.small(iconId, 16).orElse(null));
        FxIcons.onChange(() -> {
            item.setIcon(barIcon(iconId, old));
            item.setPaletteIcon(FxIcons.small(iconId, 16).orElse(null));
        });
    }

    private static Image barIcon(String iconId, Image classic) {
        return FxIcons.large(iconId, DIcons.barIconSize(DIcons.iconSet())).orElse(classic);
    }

    /** Shows one screen; the rest stay in place, hidden, keeping their state. */
    private static void show(StackPane screens, Node screen) {
        screens.getChildren().forEach(n -> n.setVisible(n == screen));
    }

    private MenuBar menus(DOutlookBar nav) {
        MenuItem exit = new MenuItem("Exit");
        exit.setOnAction(e -> {
            Stage stage = (Stage) status.getScene().getWindow();
            stage.fireEvent(new javafx.stage.WindowEvent(stage, javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST));
        });
        Menu file = new Menu("File", null, exit);
        Runnable menuIcons = () -> exit.setGraphic(FxIcons.view(FxIcons.small("exit", 16), 16));
        menuIcons.run();
        FxIcons.onChange(menuIcons);

        Menu theme = new Menu("Theme");
        for (FxTheme t : FxTheme.values()) {
            RadioMenuItem item = new RadioMenuItem(t.displayName());
            item.setToggleGroup(themes);
            item.setUserData(t);
            item.setSelected(FxThemeManager.current().orElse(null) == t);
            item.setOnAction(e -> applyTheme(t));
            if (t == FxTheme.MODENA) {
                theme.getItems().add(new javafx.scene.control.SeparatorMenuItem());
            }
            theme.getItems().add(item);
        }
        CheckMenuItem classic = new CheckMenuItem("Classic Outlook Bar (Tracker 2)");
        classic.setOnAction(e -> {
            if (classic.isSelected()) {
                nav.applyClassicStyle();
            } else {
                nav.applyThemeStyle();
            }
        });
        theme.getItems().addAll(new javafx.scene.control.SeparatorMenuItem(), classic, iconSetMenu());
        MenuItem about = new MenuItem("About DFramework");
        about.setOnAction(e -> showAbout());
        Menu help = new Menu("Help", null, about);
        return new MenuBar(file, theme, help);
    }

    /** Help › About DFramework: the library's name and version first, as in the Swing demo. */
    private void showAbout() {
        Alert box = new Alert(Alert.AlertType.INFORMATION);
        box.initOwner(status.getScene().getWindow());
        box.setTitle("About DFramework");
        box.setHeaderText(DFramework.nameAndVersion());
        box.setContentText("JavaFX, with a better experience out of the box.\n"
                + "First written 2001, revived 2026.\n\n"
                + "Java " + Runtime.version() + "  ·  JavaFX " + System.getProperty("javafx.version")
                + FxThemeManager.current().map(t -> "  ·  " + t.displayName()).orElse(""));
        box.showAndWait();
    }

    /** Theme › Icon Set: Erin's Spectrum Jewels, her flat Spectrum Collection, or the classic icons. */
    private static Menu iconSetMenu() {
        Menu menu = new Menu("Icon Set");
        ToggleGroup sets = new ToggleGroup();
        for (IconSet set : IconSet.values()) {
            RadioMenuItem item = new RadioMenuItem(set.displayName());
            item.setToggleGroup(sets);
            item.setSelected(DIcons.iconSet() == set);
            item.setOnAction(e -> {
                DIcons.setIconSet(set);
                PREFS.put("iconSet", set.name());
            });
            menu.getItems().add(item);
        }
        return menu;
    }

    private static IconSet savedIconSet() {
        try {
            return IconSet.valueOf(PREFS.get("iconSet", IconSet.JEWELS.name()));
        } catch (IllegalArgumentException unknown) {
            return IconSet.JEWELS;
        }
    }

    private void applyTheme(FxTheme t) {
        FxThemeManager.apply(t);
        PREFS.put("theme", t.name());
        themes.getToggles().forEach(toggle -> toggle.setSelected(toggle.getUserData() == t));
        updateStatus();
    }

    private Parent form() {
        DTextField name = new DTextField();
        name.setPromptText("Your name");
        name.setValidator(Validator.required());

        DTextField age = new DTextField();
        age.setPromptText("0 to 130");
        age.setInputFilter(InputFilter.digits().and(InputFilter.maxLength(3)));
        age.setValidator(Validator.required().and(Validator.integer(0, 130)));

        DTextField email = new DTextField();
        email.setPromptText("name@example.com");
        email.setValidator(Validator.email());

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("Name"), name);
        grid.addRow(1, new Label("Age"), age, hint("Digits only: letters can't be typed or pasted"));
        grid.addRow(2, new Label("Email"), email, hint("Optional, but checked if given"));
        GridPane.setHgrow(name, Priority.ALWAYS);

        Label result = new Label();
        Button submit = new Button("Submit");
        submit.setDefaultButton(true);
        BooleanBinding allValid = Bindings.and(name.validProperty(), age.validProperty()).and(email.validProperty());
        submit.disableProperty().bind(allValid.not());   // a binding, where Swing needed a listener per field
        submit.setOnAction(e -> result.setText("Submitted: " + name.getText() + ", " + age.getText()));

        DToggleSwitch dark = new DToggleSwitch("Dark mode");
        dark.setSelected(FxThemeManager.current().map(FxTheme::isDark).orElse(false));
        dark.selectedProperty().addListener((o, was, on) -> {
            // Only a change by the user: when a theme chosen from the menu flips the switch, leave it be.
            if (on != FxThemeManager.current().map(FxTheme::isDark).orElse(false)) {
                applyTheme(on ? FxTheme.PRIMER_DARK : FxTheme.PRIMER_LIGHT);
            }
        });
        FxThemeManager.addThemeListener(t -> dark.setSelected(t.isDark()));

        HBox actions = new HBox(12, submit, result);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox fields = new VBox(14, grid, actions);
        DCollapsiblePane details = new DCollapsiblePane("Your details", fields);
        details.rememberState(PREFS, "fields.details.expanded");   // reopens as you left it

        Label heading = new Label("DFramework, now in JavaFX");
        heading.setStyle("-fx-font-size: 1.6em; -fx-font-weight: bold;");
        Label intro = new Label("A spike: DStage, live AtlantaFX themes, and DTextField using the same "
                + "Validator and InputFilter classes as the Swing library. Leave a field to see its check; "
                + "Submit is enabled only when every field is valid.");
        intro.setWrapText(true);

        VBox page = new VBox(16, heading, intro, dark, new Separator(), details);
        page.setPadding(new Insets(20));
        return page;
    }

    private static Label hint(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-opacity: 0.65;");
        return l;
    }

    private Parent statusBar() {
        Label version = new Label(DFramework.nameAndVersion() + "  ·  JavaFX " + System.getProperty("javafx.version"));
        version.setStyle("-fx-opacity: 0.6;");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox bar = new HBox(status, gap, version);
        bar.setPadding(new Insets(4, 10, 4, 10));
        FxThemeManager.addThemeListener(t -> updateStatus());
        updateStatus();
        return bar;
    }

    private void updateStatus() {
        status.setText("Theme: " + FxThemeManager.current().map(FxTheme::displayName).orElse("?"));
    }
}

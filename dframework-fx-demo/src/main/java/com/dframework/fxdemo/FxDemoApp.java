package com.dframework.fxdemo;

import java.util.List;
import java.util.Objects;
import java.util.prefs.Preferences;

import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.Image;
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
import com.dframework.fx.field.DTextField;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.nav.DBreadcrumbBar.Crumb;
import com.dframework.fx.nav.DBreadcrumbBar;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.core.CloseAction;
import com.dframework.core.DFramework;
import com.dframework.core.field.InputFilter;
import com.dframework.core.field.Validator;

/** The JavaFX showcase: a stage, live themes, validated fields, and every plugin on the module path. */
public final class FxDemoApp extends Application {

    private static final Preferences PREFS = Preferences.userRoot().node("com/dframework/fxdemo");

    private final Label status = new Label();
    private final ToggleGroup themes = new ToggleGroup();
    private final FxPluginHost host = new FxPluginHost();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage ignored) {
        FxTheme theme = FxTheme.PRIMER_LIGHT;
        try {
            theme = FxTheme.valueOf(PREFS.get("theme", theme.name()));
        } catch (IllegalArgumentException unknown) {
            // keep the default
        }
        FxThemeManager.apply(theme);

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
                .title("DFramework for JavaFX")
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
    }

    @Override
    public void stop() {
        host.disposeAll();
    }

    /**
     * The Outlook bar, as in the Swing demo: the showcase screens, then every
     * plugin found on the module path (such as DNS Dig, from dframework-dig-fx),
     * grouped by category. Nothing here names a plugin.
     */
    private DOutlookBar navigation(StackPane screens, DBreadcrumbBar crumbs) {
        DOutlookBar bar = new DOutlookBar();
        DOutlookBar.Group showcase = bar.addGroup("Showcase");
        addScreen(showcase, screens, "Fields", "check.GIF", form());
        addScreen(showcase, screens, "Calls", "BOOK02.GIF", CallsPage.create(crumbs));

        List<FxPluginPane> panes = host.addToOutlookBar(bar, FxPluginHost.discover(), pane -> show(screens, pane));
        screens.getChildren().addAll(panes);
        panes.forEach(pane -> pane.setVisible(false));   // a plugin starts the first time it is shown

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
                    Crumb.of("DFramework", nav.getGroups().get(0).getItems().get(0)),
                    Crumb.of(item.group().getTitle(), item.group().getItems().get(0)),
                    Crumb.of(item.getText().replace('\n', ' '), item));
        };
        nav.selectedItemProperty().addListener(o -> sync.run());
        crumbs.addCrumbListener(crumb -> {
            if (crumb.value() instanceof DOutlookBar.Item item && item != nav.getSelectedItem()) {
                nav.setSelectedItem(item);
            } else {
                sync.run();   // already there: put the trail back as it was
            }
        });
        nav.setSelectedItem(nav.getGroups().get(0).getItems().get(0));
    }

    private static void addScreen(DOutlookBar.Group group, StackPane screens, String title, String icon, Node screen) {
        screens.getChildren().add(screen);
        screen.setVisible(false);
        group.addItem(title, new Image(Objects.requireNonNull(FxDemoApp.class.getResource("icons/" + icon), icon)
                .toExternalForm()), () -> show(screens, screen));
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
        theme.getItems().addAll(new javafx.scene.control.SeparatorMenuItem(), classic);
        return new MenuBar(file, theme);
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

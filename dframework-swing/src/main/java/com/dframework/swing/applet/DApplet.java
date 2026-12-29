package com.dframework.swing.applet;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.KeyStroke;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import com.dframework.core.CloseAction;
import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconSet;
import com.dframework.swing.DFrame;
import com.dframework.swing.command.DCommandPalette;
import com.dframework.swing.menu.DContextMenu;
import com.dframework.swing.nav.DBreadcrumbBar;
import com.dframework.swing.nav.DBreadcrumbBar.Crumb;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import com.dframework.swing.util.SwingIcons;

/**
 * A whole application built from its {@link AppletConfig}: a window with the
 * applet's name, an Outlook bar of its plugins, and menus for the theme and
 * icons.
 *
 * <pre>{@code
 * DApplet applet = DApplet.create(AppletReader.read(Path.of("disk-doctor.json")));
 * applet.frame().setVisible(true);
 * }</pre>
 *
 * <p>What people choose, in the applet and in its plugins, is saved under the
 * applet's own id, so it shares nothing with other applets or with the same
 * plugins elsewhere. Use it on the event dispatch thread.
 */
public final class DApplet {

    /** Where applets' settings are: one child node per applet id. */
    private static final String SETTINGS_NODE = "com/dframework/applets";

    private static final String THEME = "theme";
    private static final String ICON_SET = "iconSet";

    private final AppletConfig config;
    private final Preferences settings;
    private final DPluginHost host;
    private final DOutlookBar bar = new DOutlookBar();
    private final CardLayout cards = new CardLayout();
    private final JPanel screens = new JPanel(cards);
    private final DFrame frame;
    /** In the same order as the bar's items. */
    private final List<DPluginPane> panes;
    private final JMenu file = new JMenu("File");
    private final JMenu help = new JMenu("Help");
    private int fileCommands;
    private Runnable about = this::showUsualAbout;

    /**
     * Builds the applet from the plugins on the classpath, ready to show.
     *
     * @throws AppletException if there's no such theme in Swing, or a plugin doesn't understand its settings
     */
    public static DApplet create(AppletConfig config) throws AppletException {
        return new DApplet(config, DPluginHost::discover, AuditLog.getDefault(),
                Preferences.userRoot().node(SETTINGS_NODE).node(config.id()));
    }

    /**
     * @param discover finds the installed plugins, with new instances each time
     * @param settings where to keep the applet's settings; tests pass a throwaway node
     */
    public DApplet(AppletConfig config, Supplier<List<DPlugin>> discover, AuditLog auditLog, Preferences settings)
            throws AppletException {
        this.config = config;
        this.settings = settings;
        DTheme start = startingTheme(config);
        this.host = new DPluginHost(auditLog, settings.node("plugins"));

        // Before anything is drawn, and the icons before the bar asks for them.
        ThemeManager.applyOrFallback(theme(settings.get(THEME, "")).orElse(start), DTheme.FLAT_LIGHT);
        DIcons.setIconSet(savedIconSet());

        this.panes = host.addToOutlookBar(bar, config, discover, this::show);
        for (DPluginPane pane : panes) {
            screens.add(pane, String.valueOf(System.identityHashCode(pane)));
        }
        JPanel main = new JPanel(new BorderLayout());
        main.add(screens, BorderLayout.CENTER);
        if (config.breadcrumbs()) {
            main.add(breadcrumbs(), BorderLayout.NORTH);
        }
        JPanel root = new JPanel(new BorderLayout());
        root.add(bar, BorderLayout.WEST);
        root.add(main, BorderLayout.CENTER);
        this.frame = DFrame.builder()
                .title(config.name())
                .closeAction(CloseAction.EXIT)
                .lafDecorated(true)
                .content(root)
                .size(1000, 640)
                .rememberBounds("applet." + config.id())
                .build();
        DCommandPalette palette = DCommandPalette.install(frame).addOutlookBar(bar);
        frame.setJMenuBar(menus(palette));
        DContextMenu.install(frame, this::showAbout).setAboutText("About " + config.name());
        bar.setSelectedItem(bar.getGroups().get(0).getItems().get(0));
    }

    /** The window, not yet shown. */
    public DFrame frame() {
        return frame;
    }

    /** Its plugins, for setting the AI assistant, say. */
    public DPluginHost host() {
        return host;
    }

    public DOutlookBar bar() {
        return bar;
    }

    /**
     * The first plugin's view of this class, for an App Deck's own menu commands to use, and goes to its screen. Empty if
     * there's none, or it hasn't been shown yet.
     */
    public <T extends JComponent> Optional<T> goTo(Class<T> view) {
        for (int i = 0; i < panes.size(); i++) {
            Optional<JComponent> found = panes.get(i).getView();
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

    private void show(DPluginPane pane) {
        cards.show(screens, String.valueOf(System.identityHashCode(pane)));
    }

    private static DTheme startingTheme(AppletConfig config) throws AppletException {
        if (config.swingTheme().isEmpty()) {
            return DTheme.FLAT_LIGHT;
        }
        return theme(config.swingTheme()).orElseThrow(() -> new AppletException(config.name() + ": Swing has no theme called \""
                + config.swingTheme() + "\". It has " + Arrays.stream(DTheme.values()).map(DTheme::displayName)
                .collect(Collectors.joining(", "))));
    }

    private static Optional<DTheme> theme(String name) {
        return Arrays.stream(DTheme.values()).filter(theme -> theme.displayName().equals(name)).findFirst();
    }

    private IconSet savedIconSet() {
        String saved = settings.get(ICON_SET, "");
        return Arrays.stream(IconSet.values()).filter(set -> set.name().equals(saved)).findFirst()
                .or(config::iconSet).orElse(IconSet.JEWELS);
    }

    /** The applet, the group and the plugin. The first two go to their first plugin. */
    private DBreadcrumbBar breadcrumbs() {
        DBreadcrumbBar crumbs = new DBreadcrumbBar();
        Runnable sync = () -> bar.getSelectedItem().ifPresent(item -> crumbs.setPath(
                new Crumb(config.name(), SwingIcons.small("dframework", 16).orElse(null), bar.getGroups().get(0).getItems().get(0)),
                Crumb.of(item.group().getTitle(), item.group().getItems().get(0)),
                Crumb.of(item.getText(), item)));
        bar.addPropertyChangeListener(DOutlookBar.SELECTED_ITEM_PROPERTY, e -> sync.run());
        SwingIcons.onChange(sync);
        crumbs.addCrumbListener(crumb -> {
            if (crumb.value() instanceof DOutlookBar.Item item) {
                bar.setSelectedItem(item);
            }
        });
        return crumbs;
    }

    private JMenuBar menus(DCommandPalette palette) {
        file.setMnemonic(KeyEvent.VK_F);
        JMenuItem commands = new JMenuItem("Command Palette...");
        commands.setAccelerator(DCommandPalette.DEFAULT_KEY_STROKE);
        commands.addActionListener(e -> palette.open());
        JMenuItem exit = new JMenuItem("Exit");
        exit.setMnemonic(KeyEvent.VK_X);
        exit.setAccelerator(KeyStroke.getKeyStroke("ctrl Q"));
        exit.addActionListener(e -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        file.add(commands);
        file.addSeparator();
        file.add(exit);

        JMenu theme = new JMenu("Theme");
        theme.setMnemonic(KeyEvent.VK_T);
        ButtonGroup themes = new ButtonGroup();
        for (DTheme each : DTheme.available()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(each.displayName(), ThemeManager.current().orElse(null) == each);
            item.addActionListener(e -> {
                ThemeManager.apply(each);
                settings.put(THEME, each.displayName());
            });
            themes.add(item);
            theme.add(item);
        }
        theme.addSeparator();
        JMenu icons = new JMenu("Icon Set");
        ButtonGroup sets = new ButtonGroup();
        for (IconSet set : IconSet.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(set.displayName(), DIcons.iconSet() == set);
            item.addActionListener(e -> {
                DIcons.setIconSet(set);
                settings.put(ICON_SET, set.name());
            });
            sets.add(item);
            icons.add(item);
        }
        theme.add(icons);

        help.setMnemonic(KeyEvent.VK_H);
        JMenuItem about = new JMenuItem("About " + config.name());
        about.addActionListener(e -> showAbout());
        help.add(about);

        JMenuBar menus = new JMenuBar();
        menus.add(file);
        menus.add(theme);
        menus.add(help);
        return menus;
    }

    /**
     * Adds a command to the top of the File menu, above the App Deck's own, in the order they're added. For an App Deck
     * that runs as its own application and has files to open and save.
     *
     * @param shortcut the keys that do it too, or null for none
     */
    public DApplet addFileCommand(String text, KeyStroke shortcut, Runnable run) {
        JMenuItem item = new JMenuItem(text);
        item.setAccelerator(shortcut);
        item.addActionListener(e -> run.run());
        if (fileCommands == 0) {
            file.insertSeparator(0);
        }
        file.insert(item, fileCommands++);
        return this;
    }

    /**
     * Adds a menu inside the <b>File</b> menu, after the commands from {@link #addFileCommand} so far, such as the latest
     * files. It's emptied and filled again each time it opens.
     */
    public DApplet addFileList(String text, Consumer<JMenu> fill) {
        JMenu list = new JMenu(text);
        list.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent e) {
                list.removeAll();
                fill.accept(list);
            }

            @Override
            public void menuDeselected(MenuEvent e) {
                // It's filled when it opens.
            }

            @Override
            public void menuCanceled(MenuEvent e) {
                // It's filled when it opens.
            }
        });
        if (fileCommands == 0) {
            file.insertSeparator(0);
        }
        file.insert(list, fileCommands++);
        return this;
    }

    /**
     * Adds a command to the Help menu, above About, in the order they're added.
     *
     * @param shortcut the keys that do it too, such as F1, or null for none. The command palette gives up F1 to it
     */
    public DApplet addHelpCommand(String text, KeyStroke shortcut, Runnable run) {
        JMenuItem item = new JMenuItem(text);
        item.setAccelerator(shortcut);
        item.addActionListener(e -> run.run());
        help.insert(item, help.getItemCount() - 1);
        return this;
    }

    /**
     * Adds something to do to the Outlook bar, below the App Deck's own groups, in the order they're added. The screen that's
     * open stays open. For an App Deck that runs as its own application, such as its help in an <b>Admin</b> group.
     *
     * @param group  the group's title. It's added if there isn't one
     * @param iconId one of {@link DIcons}' ids
     */
    public DApplet addBarCommand(String group, String text, String iconId, Runnable run) {
        DOutlookBar.Item item = bar.getGroups().stream().filter(each -> each.getTitle().equals(group)).findFirst()
                .orElseGet(() -> bar.addGroup(group)).addCommand(text, null, e -> run.run());
        Runnable icons = () -> {
            int size = DIcons.barIconSize(DIcons.iconSet());
            item.setIcon(SwingIcons.large(iconId, size).or(() -> SwingIcons.spectrum(iconId, size)).orElse(null));
            item.setPaletteIcon(SwingIcons.spectrum(iconId, 16).orElse(null));
        };
        icons.run();
        SwingIcons.onChange(icons);
        return this;
    }

    /**
     * Shows this in place of the usual About box, for an App Deck that runs as its own application and has its own.
     * Help › About and the right-click menu both open it.
     */
    public DApplet setAbout(Runnable showAbout) {
        this.about = java.util.Objects.requireNonNull(showAbout);
        return this;
    }

    private void showAbout() {
        about.run();
    }

    /** Help › About: the App Deck's name, and what it's made with. The right-click menu opens it too. */
    private void showUsualAbout() {
        JOptionPane.showMessageDialog(frame, config.name() + "\n\nMade with " + DFramework.nameAndVersion()
                + ".\nJava " + Runtime.version(), "About " + config.name(), JOptionPane.INFORMATION_MESSAGE);
    }
}

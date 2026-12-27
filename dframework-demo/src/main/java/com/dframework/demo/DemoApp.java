package com.dframework.demo;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Image;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import com.dframework.core.CloseAction;
import com.dframework.swing.DFrame;
import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconSet;
import com.dframework.serve.WebLauncher;
import com.dframework.webapi.WebApi;
import com.dframework.swing.WindowMemory;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.command.Command;
import com.dframework.swing.command.DCommandPalette;
import com.dframework.swing.menu.DContextMenu;
import com.dframework.swing.dialog.MessageIcons;
import com.dframework.swing.nav.DBreadcrumbBar;
import com.dframework.swing.nav.DBreadcrumbBar.Crumb;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.plugin.DMetaCreator;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginManager;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import com.dframework.swing.util.DResources;
import com.dframework.swing.util.SwingIcons;

/**
 * Showcase for DFramework: an Outlook bar navigating between demo screens,
 * with menus for switching theme, dialog icons and the window icon.
 */
public final class DemoApp {

    private DemoApp() {
    }

    private static final String ICONS = "com/dframework/demo/icons/";
    private static final Preferences PREFS = Preferences.userRoot().node("com/dframework/demo");

    /** The classic DFramework window icons, offered in the Window Icon menu. */
    private static final String[][] WINDOW_ICONS = {
            {"Alien", "alien10.gif"}, {"Blue Alien", "alien15.gif"}, {"Flying Saucer", "alien21.gif"},
            {"Starburst", "alien3.gif"}, {"Pirate Skull", "skull3.gif"}, {"Skull and Crossbones", "skull8.gif"},
            {"Old Bones", "skull7.gif"}, {"Skull", "skull10.gif"}, {"Burger", "food9.gif"},
            {"Cocktail", "food24.gif"}, {"Coffee", "food25.gif"}, {"CD-ROM", "cdrom1.gif"},
            {"Floppy Disk", "COflp16.gif"}, {"Book", "BOOK02.GIF"}, {"Film Reel", "FILM01.GIF"},
            {"Palette", "palette.GIF"}, {"Shades", "shades.GIF"}, {"Company", "company.gif"},
    };

    public static void main(String[] args) {
        if (args.length == 2 && args[0].equals("--applet")) {
            SwingUtilities.invokeLater(() -> runApplet(args[1]));
            return;
        }
        ThemeManager.applyOrFallback(DTheme.FLAT_LIGHT, DTheme.SYSTEM);
        DIcons.setIconSet(savedIconSet());
        // Erin's flat icons on every dialog, or under Classic the spinning road signs:
        // a bit much, but this is a demo.
        MessageIcons.use(dialogStyle(DIcons.iconSet()));
        SwingUtilities.invokeLater(DemoApp::createAndShow);
    }

    /** Runs an application described by a file, rather than the demo. */
    private static void runApplet(String name) {
        try {
            DApplet applet = DApplet.create(applet(name));
            Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dframework-plugin-shutdown"));
            applet.frame().setVisible(true);
        } catch (AppletException | IOException e) {
            System.err.println(e.getMessage());
            JOptionPane.showMessageDialog(null, e.getMessage(), "This application can't start", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    /**
     * The applet to run instead of the demo.
     *
     * @param name one that comes with the demo, such as "disk-doctor", or the path of a file
     */
    private static AppletConfig applet(String name) throws AppletException, IOException {
        try (InputStream bundled = DemoApp.class.getResourceAsStream("/applets/" + name + ".json")) {
            return bundled == null ? AppletReader.read(Path.of(name))
                    : AppletReader.read(name + ".json", new String(bundled.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static void createAndShow() {
        JLabel status = new JLabel();
        status.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        String hint = "      Press Ctrl+Shift+P or F1 for the command palette";
        ThemeManager.addThemeListener(theme -> status.setText("Theme: " + theme.displayName() + hint));
        ThemeManager.current().ifPresent(theme -> status.setText("Theme: " + theme.displayName() + hint));

        CardLayout cards = new CardLayout();
        JPanel screens = new JPanel(cards);
        DBreadcrumbBar crumbs = new DBreadcrumbBar();
        DOutlookBar nav = navigation(screens, cards, crumbs);
        linkBreadcrumbs(nav, crumbs);

        JPanel main = new JPanel(new BorderLayout());
        main.add(crumbs, BorderLayout.NORTH);
        main.add(screens, BorderLayout.CENTER);
        JPanel root = new JPanel(new BorderLayout());
        root.add(nav, BorderLayout.WEST);
        root.add(main, BorderLayout.CENTER);
        JLabel version = new JLabel(DFramework.nameAndVersion());
        version.setEnabled(false);   // dimmed: there if you look for it
        version.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 12));
        version.setToolTipText("Java " + Runtime.version());
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.add(status, BorderLayout.CENTER);
        statusBar.add(version, BorderLayout.EAST);
        root.add(statusBar, BorderLayout.SOUTH);

        DFrame frame = DFrame.builder()
                .title("Master Studio")
                .icon(ICONS + "alien10.gif")
                .closeAction(CloseAction.CONFIRM_EXIT)
                .lafDecorated(true)
                .content(root)
                .size(1000, 640)
                .rememberBounds("dframework.demo.main")
                .build();
        DCommandPalette palette = DCommandPalette.install(frame).addOutlookBar(nav);
        installPlugins(nav, screens, cards);
        palette.addCommands(windowCommands(frame));
        frame.setJMenuBar(menuBar(frame, nav, palette));
        // Right-click anywhere: Copy, Cut and Paste for the place clicked, then Command palette and About.
        DContextMenu.install(frame, () -> showAbout(frame));
        frame.setVisible(true);
    }

    /** The Outlook bar drives the demo: each item shows a screen in the card panel. */
    /**
     * Keeps the breadcrumb in step with the Outlook bar, and makes clicking a
     * crumb navigate: the root goes to the first screen, a group to its first item.
     */
    private static void linkBreadcrumbs(DOutlookBar nav, DBreadcrumbBar crumbs) {
        Icon alien = new ImageIcon(DResources.load(ICONS + "alien10.gif").orElseThrow()
                .getImage().getScaledInstance(16, 16, Image.SCALE_SMOOTH));
        Runnable sync = () -> nav.getSelectedItem().ifPresent(item -> crumbs.setPath(
                new Crumb("DFramework", SwingIcons.small("dframework", 16).orElse(alien),
                        nav.getGroups().get(0).getItems().get(0)),
                Crumb.of(item.group().getTitle(), item.group().getItems().get(0)),
                Crumb.of(item.getText().replace('\n', ' '), item)));
        nav.addPropertyChangeListener(DOutlookBar.SELECTED_ITEM_PROPERTY, e -> sync.run());
        sync.run();
        SwingIcons.onChange(sync);   // the home crumb's icon follows the icon set and theme
        crumbs.addCrumbListener(crumb -> {
            if (crumb.value() instanceof DOutlookBar.Item item) {
                nav.setSelectedItem(item);
            }
        });
    }

    private static DOutlookBar navigation(JPanel screens, CardLayout cards, DBreadcrumbBar crumbs) {
        DOutlookBar bar = new DOutlookBar();

        DOutlookBar.Group showcase = bar.addGroup("Showcase");
        addScreen(showcase, screens, cards, "Controls", "ScreenPos.GIF", "controls", ShowcaseScreens.controls());
        addScreen(showcase, screens, cards, "Fields", "check.GIF", "fields", FieldsScreen.create());
        addScreen(showcase, screens, cards, "Toasts", "food24.gif", "toasts", ToastsScreen.create());
        addScreen(showcase, screens, cards, "Table", "BOOK02.GIF", "table", CallsScreen.create("", crumbs));
        addScreen(showcase, screens, cards, "Notes", "Log.gif", "notes", ShowcaseScreens.notes());
        addScreen(showcase, screens, cards, "Icons", "palette.GIF", "showcase", new IconsScreen());

        DOutlookBar.Group admin = bar.addGroup("Admin");
        addPlaceholder(admin, screens, cards, "Users", "chgpwd.GIF", "users");
        addPlaceholder(admin, screens, cards, "Settings", "palette.GIF", "settings");
        addPlaceholder(admin, screens, cards, "Backup", "COflp16.gif", "backup");
        DOutlookBar.Item about = admin.addItem("About\nDFramework", icon("alien10.gif"), e -> showAbout(bar));
        themed(about, "alien10.gif", "about");

        // App Decks that run as their own application, each started in its own window and process.
        DOutlookBar.Group decks = bar.addGroup("App Decks");
        addScreen(decks, screens, cards, "Tracker\nThree", "company.gif", "tracker",
                new DeckScreen(DeckScreen.TRACKER_THREE, DeckScreen.TRACKER_THREE_WEB, DeckScreen.TRACKER_THREE_INTRO,
                        "tracker"));
        addScreen(decks, screens, cards, "DScribbler", "BOOK02.GIF", "notes",
                new DeckScreen(DeckScreen.DSCRIBBLER, DeckScreen.DSCRIBBLER_WEB, DeckScreen.DSCRIBBLER_INTRO,
                        "notes"));
        addScreen(decks, screens, cards, "DVisualiser", "ScreenPos.GIF", "processes",
                new DeckScreen(DeckScreen.DVISUALISER, DeckScreen.DVISUALISER_WEB, DeckScreen.DVISUALISER_INTRO,
                        "processes"));
        addScreen(decks, screens, cards, "DPaint", "palette.GIF", "theme",
                new DeckScreen(DeckScreen.DPAINT, DeckScreen.DPAINT_WEB, DeckScreen.DPAINT_INTRO, "theme"));

        // DFramework Web, the browser version in web/: served on this computer and opened in the browser.
        addScreen(bar.addGroup(WebLauncher.GROUP), screens, cards, "DFramework\nWeb", "apiIcon.gif", "dframework",
                new WebScreen(new WebLauncher(WebApi.forDemos())));

        bar.setSelectedItem(showcase.getItems().get(0));
        return bar;
    }

    /**
     * Adds a screen and its Outlook bar item. The item shows {@code iconId}'s
     * jewel or flat icon, or the {@code classic} GIF under the Classic icon set.
     */
    private static void addScreen(DOutlookBar.Group group, JPanel screens, CardLayout cards,
            String title, String classic, String iconId, JComponent screen) {
        String card = group.getTitle() + "/" + title;
        screens.add(screen, card);
        themed(group.addItem(title, icon(classic), e -> cards.show(screens, card)), classic, iconId);
    }

    private static void addPlaceholder(DOutlookBar.Group group, JPanel screens, CardLayout cards,
            String title, String classic, String iconId) {
        addScreen(group, screens, cards, title, classic, iconId,
                ShowcaseScreens.placeholder(group.getTitle(), title, icon(classic)));
    }

    /** Gives {@code item} the icon set's picture for {@code iconId}, and keeps it up to date. */
    private static void themed(DOutlookBar.Item item, String classic, String iconId) {
        Runnable apply = () -> {
            item.setIcon(SwingIcons.large(iconId, DIcons.barIconSize(DIcons.iconSet())).orElse(icon(classic)));
            // The palette's icons are 16 pixels: a flat icon reads better there than a shrunken jewel.
            item.setPaletteIcon(SwingIcons.small(iconId, 16).orElse(null));
        };
        apply.run();
        SwingIcons.onChange(apply);
    }

    private static Icon icon(String name) {
        return DResources.load(ICONS + name).orElseThrow();
    }

    /**
     * Adds every plugin on the classpath (such as DNS Dig, from the dframework-dig
     * jar) to the Outlook bar, and the Plugin Manager and Meta Creator to the Admin
     * group. Nothing here names a plugin: dropping another plugin jar on the
     * classpath is enough for it to appear.
     */
    private static void installPlugins(DOutlookBar nav, JPanel screens, CardLayout cards) {
        DPluginHost host = new DPluginHost();
        host.addInstalled(nav, pane -> {
            String card = "plugin:" + System.identityHashCode(pane);
            if (pane.getParent() == null) {
                screens.add(pane, card);   // the first time, or a new copy after being turned off and on
            }
            cards.show(screens, card);
        });
        DOutlookBar.Group admin = nav.getGroups().stream().filter(group -> group.getTitle().equals("Admin")).findFirst().orElseThrow();
        addScreen(admin, screens, cards, "Plugin\nManager", "cdrom1.gif", "plugins", new DPluginManager(host));
        // Builds applet files like Disk Doctor. Its Test run starts this demo again, with --applet and the file.
        DMetaCreator creator = new DMetaCreator(host);
        creator.allowTestRun(DemoApp.class);
        // Export App Deck…: a zip of the App Deck, from this demo's own jars, or from DFramework Web's build.
        creator.allowExport(() -> WebLauncher.forExport(DemoApp.class));
        addScreen(admin, screens, cards, "Meta\nCreator", "BOOK02.GIF", "applet-builder", creator);
        // Stop plugins' background work (such as a running dig) when the application exits.
        Runtime.getRuntime().addShutdownHook(new Thread(host::disposeAll, "dframework-plugin-shutdown"));
    }

    /** Extra commands that exist only in the palette. */
    private static List<Command> windowCommands(DFrame frame) {
        return List.of(
                Command.of("Window", "Maximize", frame::maximize),
                Command.of("Window", "Restore", frame::restore),
                Command.of("Window", "Centre on Screen", () -> frame.setLocationRelativeTo(null)),
                Command.of("Window", "Forget Saved Position", () -> {
                    frame.getWindowMemory().ifPresent(WindowMemory::forget);
                    DToast.info(frame, "Next time, Master Studio opens at its default size and position.");
                }),
                Command.of("Notify", "Say Hello", () -> DToast.success(frame, "Hello from the command palette!")));
    }

    /** The About box, from Help › About DFramework and the Admin group: the library's name and version first. */
    private static void showAbout(java.awt.Component parent) {
        JOptionPane.showMessageDialog(parent,
                "<html><b style='font-size:120%'>" + DFramework.nameAndVersion() + "</b><br><br>"
                        + "Swing, with a better experience out of the box.<br>"
                        + "First written 2001, revived 2026.<br><br>"
                        + "<font color='gray'>Java " + Runtime.version()
                        + ThemeManager.current().map(t -> "  ·  " + t.displayName()).orElse("") + "</font></html>",
                "About DFramework", JOptionPane.INFORMATION_MESSAGE);
    }

    private static JMenuBar menuBar(DFrame frame, DOutlookBar nav, DCommandPalette palette) {
        JMenu file = new JMenu("File");
        file.setMnemonic(KeyEvent.VK_F);
        JMenuItem commands = new JMenuItem("Command Palette...");
        commands.setAccelerator(DCommandPalette.DEFAULT_KEY_STROKE);
        commands.addActionListener(e -> palette.open());
        file.add(commands);
        file.addSeparator();
        JMenuItem exit = new JMenuItem("Exit");
        exit.setMnemonic(KeyEvent.VK_X);
        exit.setAccelerator(KeyStroke.getKeyStroke("ctrl Q"));
        // The same closer as the window's close button, so both ask the same question.
        frame.getCloser().ifPresent(exit::addActionListener);
        file.add(exit);
        Runnable menuIcons = () -> {
            commands.setIcon(SwingIcons.small("command-palette", 16).orElse(null));
            exit.setIcon(SwingIcons.small("exit", 16).orElse(null));
        };
        menuIcons.run();
        SwingIcons.onChange(menuIcons);

        JMenu theme = new JMenu("Theme");
        theme.setMnemonic(KeyEvent.VK_T);
        ButtonGroup group = new ButtonGroup();
        for (DTheme each : DTheme.available()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(each.displayName());
            item.setSelected(ThemeManager.current().orElse(null) == each);
            item.addActionListener(e -> ThemeManager.apply(each));
            group.add(item);
            theme.add(item);
        }
        theme.addSeparator();
        JCheckBoxMenuItem classic = new JCheckBoxMenuItem("Classic Outlook Bar (Tracker 2)");
        classic.addActionListener(e -> {
            if (classic.isSelected()) {
                nav.applyClassicStyle();
            } else {
                nav.applyThemeStyle();
            }
        });
        theme.add(classic);
        theme.add(iconSetMenu());

        JMenuBar bar = new JMenuBar();
        bar.add(file);
        bar.add(theme);
        bar.add(dialogsMenu(frame));
        bar.add(windowIconMenu(frame));
        JMenu help = new JMenu("Help");
        help.setMnemonic(KeyEvent.VK_H);
        JMenuItem aboutItem = new JMenuItem("About DFramework");
        aboutItem.setMnemonic(KeyEvent.VK_A);
        aboutItem.addActionListener(e -> showAbout(frame));
        help.add(aboutItem);
        bar.add(help);
        return bar;
    }

    /** Theme › Icon Set: Erin's Spectrum Jewels, her flat Spectrum Collection, or the classic icons. */
    private static JMenu iconSetMenu() {
        JMenu menu = new JMenu("Icon Set");
        ButtonGroup group = new ButtonGroup();
        for (IconSet set : IconSet.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(set.displayName(), DIcons.iconSet() == set);
            item.addActionListener(e -> {
                DIcons.setIconSet(set);
                PREFS.put("iconSet", set.name());
                MessageIcons.use(dialogStyle(set));
            });
            group.add(item);
            menu.add(item);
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

    /** Dialogs follow the icon set: Erin's flat icons, or the classic spinning signs. */
    private static MessageIcons.Style dialogStyle(IconSet set) {
        return set == IconSet.CLASSIC ? MessageIcons.Style.ANIMATED : MessageIcons.Style.SPECTRUM;
    }

    private static JMenu dialogsMenu(DFrame frame) {
        JMenu menu = new JMenu("Dialogs");
        menu.setMnemonic(KeyEvent.VK_D);

        // Which icons dialogs show. Changing the icon set picks one too, so tick the one in use on opening.
        Map<MessageIcons.Style, JRadioButtonMenuItem> styles = new LinkedHashMap<>();   // in menu order
        ButtonGroup group = new ButtonGroup();
        styles.put(MessageIcons.Style.SPECTRUM, new JRadioButtonMenuItem("Spectrum Icons"));
        styles.put(MessageIcons.Style.ANIMATED, new JRadioButtonMenuItem("Animated Icons"));
        styles.put(MessageIcons.Style.LOOK_AND_FEEL, new JRadioButtonMenuItem("Theme's Own Icons"));
        styles.forEach((style, item) -> {
            item.addActionListener(e -> MessageIcons.use(style));
            group.add(item);
            menu.add(item);
        });
        menu.addMenuListener(new MenuListener() {
            @Override
            public void menuSelected(MenuEvent e) {
                styles.get(MessageIcons.current()).setSelected(true);
            }

            @Override
            public void menuDeselected(MenuEvent e) {
                // nothing to do
            }

            @Override
            public void menuCanceled(MenuEvent e) {
                // nothing to do
            }
        });
        menu.addSeparator();

        // Plain JOptionPane calls: MessageIcons styles them without any wrapper.
        menu.add(item("Information...", () -> JOptionPane.showMessageDialog(frame,
                "DFramework was first written in 2001.", "Information", JOptionPane.INFORMATION_MESSAGE)));
        menu.add(item("Warning...", () -> JOptionPane.showMessageDialog(frame,
                "These icons may be a bit much.", "Warning", JOptionPane.WARNING_MESSAGE)));
        menu.add(item("Error...", () -> JOptionPane.showMessageDialog(frame,
                "Something has gone horribly wrong.", "Error", JOptionPane.ERROR_MESSAGE)));
        menu.add(item("Question...", () -> JOptionPane.showConfirmDialog(frame,
                "Do you like the spinning signs?", "Question", JOptionPane.YES_NO_OPTION)));
        return menu;
    }

    private static JMenu windowIconMenu(DFrame frame) {
        JMenu menu = new JMenu("Window Icon");
        menu.setMnemonic(KeyEvent.VK_W);
        ButtonGroup group = new ButtonGroup();

        JRadioButtonMenuItem dflt = new JRadioButtonMenuItem("DFramework Default");
        dflt.addActionListener(e -> frame.useDefaultIcon());
        group.add(dflt);
        menu.add(dflt);
        menu.addSeparator();

        for (String[] entry : WINDOW_ICONS) {
            String location = ICONS + entry[1];
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(entry[0],
                    DResources.load(location).orElseThrow());
            item.setSelected(entry[1].equals("alien10.gif"));
            item.addActionListener(e -> frame.setIcon(location));
            group.add(item);
            menu.add(item);
        }
        return menu;
    }

    private static JMenuItem item(String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> action.run());
        return item;
    }
}

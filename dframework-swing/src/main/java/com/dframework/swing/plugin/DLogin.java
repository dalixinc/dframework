package com.dframework.swing.plugin;

import com.dframework.core.export.OwnProgram;
import com.dframework.core.login.LoginDesk;
import com.dframework.core.login.LoginDesk.Field;
import com.dframework.core.login.LoginDesk.Kind;
import com.dframework.core.login.LoginDesk.Option;
import com.dframework.core.login.LoginDesk.Said;
import com.dframework.core.login.LoginDesk.Screen;
import com.dframework.core.login.LoginDesk.Section;
import com.dframework.core.login.LoginDesk.What;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.LoginNow;
import com.dframework.core.login.Logins;
import com.dframework.core.login.Who;
import com.dframework.swing.applet.DApplet;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog.ModalityType;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * An App Deck's optional login, in Swing: the login before its window opens, and the Login window from the File menu and the
 * Outlook bar. What's in them, and every rule, is {@link LoginDesk}'s.
 *
 * <p>Every few seconds it looks whether the person may still be here, as the setting can be changed from another version of the
 * App Deck, and the owner can turn someone off. If not, it asks for a login over the window, which stays as it is behind it.
 */
public final class DLogin {

    /** How long the login is kept in front of every other window as it opens. */
    private static final int FRONT_MILLIS = 1000;
    private static final int LOOK_MILLIS = 5000;

    private final LoginDesk desk;
    private final String program;
    private final List<Image> icons;
    private final Function<JDialog, JButton> help;
    /** The window that's open now, if one is. */
    private Dialog dialog;

    /** @param help has F1 open the help in a window, and gives back its Help button */
    public DLogin(Logins logins, List<Image> icons, Function<JDialog, JButton> help) {
        this.desk = new LoginDesk(logins, true, "here", Optional.empty());
        this.program = logins.program();
        this.icons = List.copyOf(icons);
        this.help = help;
    }

    /** The login for the person using this computer. */
    public static DLogin of(OwnProgram program, List<Image> icons, Function<JDialog, JButton> help) {
        return new DLogin(Logins.of(program), icons, help);
    }

    /** Whether they may go on. If they have to log in, it asks, and waits. */
    public boolean enter() {
        if (!in()) {
            open(null);
        }
        boolean in = in();
        LoginNow.set(in ? desk.who().orElse(null) : null);
        return in;
    }

    private boolean in() {
        try {
            return desk.in();
        } catch (LoginException e) {
            return false;   // the login's window says why
        }
    }

    /**
     * Puts the Login window on the File menu and in a group of the Outlook bar, and looks out for a login that's ended.
     *
     * @param mayLeave whether what's open can go. It asks about anything that isn't saved
     * @param again    starts the App Deck again, for whoever logs in next
     */
    public void addTo(DApplet applet, String group, BooleanSupplier mayLeave, Runnable again) {
        Window frame = applet.frame();
        Runnable reopen = () -> {
            applet.dispose();
            frame.dispose();
            again.run();
        };
        Runnable show = () -> {
            open(frame, mayLeave);
            if (desk.who().isEmpty() && !in()) {   // logged out
                reopen.run();
            }
        };
        applet.addFileCommand(LoginDesk.TITLE + "…", null, show);
        applet.addBarCommand(group, LoginDesk.TITLE, LoginDesk.ICON, show);
        Timer look = new Timer(LOOK_MILLIS, null);
        look.addActionListener(e -> {
            if (!frame.isDisplayable()) {
                look.stop();
            } else if (dialog == null && !in()) {
                look.stop();
                askAgain(mayLeave, reopen);
                look.start();
            }
        });
        look.start();
    }

    /** Their login has ended while the window is open. */
    private void askAgain(BooleanSupplier mayLeave, Runnable reopen) {
        String place = LoginNow.who().map(Who::place).orElse("");
        while (true) {
            boolean in = enter();
            if (in && LoginNow.who().map(Who::place).orElse("").equals(place)) {
                return;   // the same person, who goes on where they were
            }
            if (mayLeave.getAsBoolean()) {
                if (in) {
                    reopen.run();
                } else {
                    System.exit(0);
                }
                return;
            }
        }
    }

    private void open(Window owner) {
        open(owner, () -> true);
    }

    private void open(Window owner, BooleanSupplier mayLeave) {
        dialog = new Dialog(owner, mayLeave);
        try {
            dialog.setVisible(true);
        } finally {
            dialog = null;
        }
    }

    /** The login, which only closes when they're in or have given up, or the Login window. */
    private final class Dialog extends JDialog {

        private static final long serialVersionUID = 1L;

        private final transient BooleanSupplier mayLeave;
        private final transient Map<String, JComponent> fields = new LinkedHashMap<>();
        private final JPanel sections = new JPanel();
        private final JTextArea message = text(" ");
        private boolean asking;

        private Dialog(Window owner, BooleanSupplier mayLeave) {
            super(owner, ModalityType.APPLICATION_MODAL);
            this.mayLeave = mayLeave;
            setName("login");
            setIconImages(icons);
            sections.setLayout(new BoxLayout(sections, BoxLayout.Y_AXIS));
            sections.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
            message.setName("message");
            message.getAccessibleContext().setAccessibleName("Message");
            message.setFont(message.getFont().deriveFont(Font.BOLD));
            message.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            JScrollPane scroller = new JScrollPane(sections, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            scroller.setBorder(null);
            scroller.getVerticalScrollBar().setUnitIncrement(16);
            JPanel root = new JPanel(new BorderLayout());
            root.add(scroller, BorderLayout.CENTER);
            setContentPane(root);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
            JPanel foot = new JPanel(new BorderLayout());
            foot.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 12));
            foot.add(message, BorderLayout.CENTER);
            foot.add(help.apply(this), BorderLayout.EAST);
            root.add(foot, BorderLayout.SOUTH);
            show("", false);
            if (owner == null) {
                comeToTheFront();
            }
            setSize(460, Math.min(620, Math.max(asking ? 260 : 420, getPreferredSize().height + 60)));
            setLocationRelativeTo(owner);
        }

        /** Windows can open a program started from another one behind it, so the login starts in front of all others. */
        private void comeToTheFront() {
            setAlwaysOnTop(true);
            addWindowListener(new WindowAdapter() {
                @Override
                public void windowOpened(WindowEvent e) {
                    toFront();
                    Timer timer = new Timer(FRONT_MILLIS, done -> setAlwaysOnTop(false));
                    timer.setRepeats(false);
                    timer.start();
                }
            });
        }

        private void show(String said, boolean bad) {
            sections.removeAll();
            fields.clear();
            message.setText(said.isEmpty() ? " " : said);
            message.setForeground(javax.swing.UIManager.getColor(bad ? "Component.error.focusedBorderColor" : "Label.foreground"));
            try {
                Screen screen = desk.screen();
                asking = !screen.in();
                setTitle(screen.title());
                screen.sections().forEach(this::add);
            } catch (LoginException e) {
                asking = true;
                setTitle("Log in to " + program);
                message.setText(e.getMessage());
            }
            sections.add(Box.createVerticalGlue());
            sections.revalidate();
            sections.repaint();
            fields.values().stream().findFirst().ifPresent(JComponent::requestFocusInWindow);
        }

        private void add(Section section) {
            JPanel panel = new JPanel(new GridBagLayout());
            panel.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.setBorder(BorderFactory.createEmptyBorder(6, 0, 10, 0));
            GridBagConstraints at = new GridBagConstraints();
            at.gridx = 0;
            at.gridy = 0;
            at.insets = new Insets(3, 0, 3, 8);
            at.anchor = GridBagConstraints.LINE_START;
            at.gridwidth = 2;
            at.weightx = 1;
            at.fill = GridBagConstraints.HORIZONTAL;
            if (!section.heading().isEmpty()) {
                JLabel heading = new JLabel(section.heading());
                heading.setFont(heading.getFont().deriveFont(Font.BOLD));
                panel.add(heading, at);
                at.gridy++;
            }
            if (!section.text().isEmpty()) {
                panel.add(text(section.text()), at);
                at.gridy++;
            }
            at.gridwidth = 1;
            for (Field field : section.fields()) {
                JComponent box = box(field);
                box.setName(field.key());
                JLabel label = new JLabel(field.label() + ":");
                label.setLabelFor(box);
                box.getAccessibleContext().setAccessibleName(field.label());
                fields.put(field.key(), box);
                at.gridx = 0;
                at.weightx = 0;
                panel.add(label, at);
                at.gridx = 1;
                at.weightx = 1;
                panel.add(box, at);
                at.gridy++;
            }
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
            JButton first = null;
            for (Option option : section.buttons()) {
                JButton button = new JButton(option.label());
                button.setName(option.id());
                button.addActionListener(e -> press(option.id()));
                buttons.add(button);
                buttons.add(Box.createHorizontalStrut(6));
                first = first == null ? button : first;
            }
            if (first != null) {
                at.gridx = 0;
                at.gridwidth = 2;
                panel.add(buttons, at);
                JButton enter = first;
                section.fields().forEach(field -> {
                    if (fields.get(field.key()) instanceof JTextField typed) {
                        typed.addActionListener(e -> enter.doClick(0));
                    }
                });
            }
            panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height));
            sections.add(panel);
        }

        private JComponent box(Field field) {
            if (field.kind() == Kind.CHOICE) {
                JComboBox<String> choice = new JComboBox<>(field.options().stream().map(Option::label).toArray(String[]::new));
                choice.putClientProperty(Option.class, field.options());
                return choice;
            }
            return field.kind() == Kind.PASSWORD ? new JPasswordField(18) : new JTextField(18);
        }

        private void press(String button) {
            if (button.equals("out") && !mayLeave.getAsBoolean()) {
                return;
            }
            Map<String, char[]> typed = new HashMap<>();
            fields.forEach((key, box) -> typed.put(key, typed(box)));
            Said said = desk.press(button, typed);
            LoginNow.set(desk.who().orElse(null));
            if (said.what() == What.OUT || asking && said.what() == What.IN) {
                dispose();
            } else if (said.bad()) {
                // What was typed stays, but for the passwords.
                fields.values().forEach(box -> {
                    if (box instanceof JPasswordField password) {
                        password.setText("");
                    }
                });
                message.setText(said.message());
                message.setForeground(javax.swing.UIManager.getColor("Component.error.focusedBorderColor"));
            } else {
                show(said.message(), false);
            }
        }

        private static char[] typed(JComponent box) {
            if (box instanceof JComboBox<?> choice && choice.getClientProperty(Option.class) instanceof List<?> options) {
                return choice.getSelectedIndex() < 0 ? new char[0]
                        : ((Option) options.get(choice.getSelectedIndex())).id().toCharArray();
            }
            return box instanceof JPasswordField password ? password.getPassword() : ((JTextField) box).getText().toCharArray();
        }

        private static JTextArea text(String words) {
            JTextArea area = new JTextArea(words);
            area.setColumns(34);
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            area.setEditable(false);
            area.setFocusable(false);
            area.setOpaque(false);
            area.setBorder(null);
            area.setFont(new JLabel().getFont());
            area.setSize(400, Short.MAX_VALUE);   // so that it knows how many lines it needs
            return area;
        }
    }
}

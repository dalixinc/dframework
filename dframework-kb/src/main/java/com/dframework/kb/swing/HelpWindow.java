package com.dframework.kb.swing;

import com.dframework.kb.DeckHelp;
import com.dframework.swing.applet.DApplet;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.Serial;
import java.util.Arrays;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * An App Deck's online help, beside its own window, which can still be used. It has the help, and the User Guide's chapter
 * for more. Esc closes it. Every App Deck's Swing version uses this one.
 */
public final class HelpWindow extends JDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final KeyStroke F1 = KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0);

    private final CardLayout cards = new CardLayout();
    private final JPanel pages = new JPanel(cards);
    private final JToggleButton topicsShown;
    private final JToggleButton guideShown = new JToggleButton(DeckHelp.GUIDE_TITLE);
    private final transient ArticleView topics;
    private final transient ArticleView guide;

    private HelpWindow(Window owner, DeckHelp help) {
        super(owner, help.title(), ModalityType.MODELESS);
        topicsShown = new JToggleButton(help.title(), true);
        topics = new ArticleView(help.topics(), "", this::follow);
        guide = new ArticleView(help.guide(), "", null);
        pages.add(topics, topicsShown.getText());
        pages.add(guide, guideShown.getText());
        ButtonGroup both = new ButtonGroup();
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 4));
        for (JToggleButton each : new JToggleButton[] {topicsShown, guideShown}) {
            both.add(each);
            top.add(each);
            each.addActionListener(e -> cards.show(pages, each.getText()));
        }
        add(top, BorderLayout.NORTH);
        add(pages, BorderLayout.CENTER);
        getRootPane().registerKeyboardAction(e -> setVisible(false), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        setPreferredSize(new Dimension(760, 560));
        pack();
        setLocationRelativeTo(owner);
    }

    /** The help for this window: the one it has already, if it has been open before. */
    public static HelpWindow of(Window owner, DeckHelp help) {
        return Arrays.stream(owner.getOwnedWindows()).filter(HelpWindow.class::isInstance).map(HelpWindow.class::cast)
                .filter(HelpWindow::isDisplayable).findFirst().orElseGet(() -> new HelpWindow(owner, help));
    }

    /** Shows the help, in front, for this window. */
    public static void open(Window owner, DeckHelp help) {
        HelpWindow window = of(owner, help);
        window.setVisible(true);
        window.toFront();
        window.topics.focusContents();
    }

    /** Opens the help from the App Deck's Help menu, and with F1. */
    public static void addToMenu(DApplet applet, DeckHelp help) {
        applet.addHelpCommand(help.title(), F1, () -> open(applet.frame(), help));
    }

    /** Opens the help from this group of the App Deck's Outlook bar. The screen that's open stays open. */
    public static void addToBar(DApplet applet, String group, DeckHelp help) {
        applet.addBarCommand(group, help.title(), DeckHelp.ICON, () -> open(applet.frame(), help));
    }

    /** Opens the help with F1 in a window that has no Help menu, such as a login. */
    public static void openWithF1(JDialog dialog, DeckHelp help) {
        dialog.getRootPane().registerKeyboardAction(e -> open(dialog, help), F1, JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** A Help button for a screen. It opens the help of the window the screen is in. */
    public static JButton button(DeckHelp help) {
        JButton button = new JButton("Help");
        button.setName("help");
        button.setToolTipText(DeckHelp.HINT);
        button.addActionListener(e -> open(SwingUtilities.getWindowAncestor((Component) e.getSource()), help));
        return button;
    }

    /** The page with the help. */
    public ArticleView topics() {
        return topics;
    }

    /** The page with the User Guide's chapter. */
    public ArticleView guide() {
        return guide;
    }

    /** Goes back to the help from the chapter, as its button does. */
    public void showTopics() {
        topicsShown.doClick(0);
    }

    /** Follows a link in the help to the User Guide's chapter. */
    public void follow(String link) {
        if (link.startsWith(DeckHelp.GUIDE_LINK)) {
            guideShown.doClick(0);
            pages.validate();
            // Once it's laid out, so that it knows how far down the heading is.
            SwingUtilities.invokeLater(() -> guide.goTo(link.substring(DeckHelp.GUIDE_LINK.length())));
        }
    }
}

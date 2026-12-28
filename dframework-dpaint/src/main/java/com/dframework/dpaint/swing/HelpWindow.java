package com.dframework.dpaint.swing;

import com.dframework.dpaint.Help;
import com.dframework.kb.swing.ArticleView;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.Serial;
import java.util.Arrays;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * DPaint's online help, beside the picture, which can still be painted on. It has the help, and the User Guide's chapter
 * for more.
 */
final class HelpWindow extends JDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final CardLayout cards = new CardLayout();
    private final JPanel pages = new JPanel(cards);
    final JToggleButton topicsShown = new JToggleButton(Help.TITLE, true);
    final JToggleButton guideShown = new JToggleButton(Help.GUIDE_TITLE);
    final transient ArticleView topics;
    final transient ArticleView guide;

    private HelpWindow(Window owner) {
        super(owner, Help.TITLE, ModalityType.MODELESS);
        topics = new ArticleView(Help.topics(), "", this::follow);
        guide = new ArticleView(Help.guide(), "", null);
        pages.add(topics, Help.TITLE);
        pages.add(guide, Help.GUIDE_TITLE);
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
    static HelpWindow of(Window owner) {
        return Arrays.stream(owner.getOwnedWindows()).filter(HelpWindow.class::isInstance).map(HelpWindow.class::cast)
                .filter(HelpWindow::isDisplayable).findFirst().orElseGet(() -> new HelpWindow(owner));
    }

    /** Shows the help, in front, for the window this is in. */
    static void open(Window owner) {
        HelpWindow help = of(owner);
        help.setVisible(true);
        help.toFront();
        help.topics.focusContents();
    }

    /** A link in the help to the User Guide's chapter. */
    void follow(String link) {
        if (link.startsWith(Help.GUIDE_LINK)) {
            guideShown.doClick(0);
            pages.validate();
            // Once it's laid out, so that it knows how far down the heading is.
            SwingUtilities.invokeLater(() -> guide.goTo(link.substring(Help.GUIDE_LINK.length())));
        }
    }
}

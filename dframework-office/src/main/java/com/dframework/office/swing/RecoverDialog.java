package com.dframework.office.swing;

import com.dframework.office.OfficeInfo;
import com.dframework.office.Recovering;
import com.dframework.office.recovery.Found;
import com.dframework.office.recovery.Recovery;
import com.dframework.swing.applet.DApplet;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** The Recover Documents window: what a crash left, and whether copies are kept at all. */
final class RecoverDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient Recovering recovering;
    final JPanel list = new JPanel();
    final JLabel intro = new JLabel();
    final JCheckBox keep = new JCheckBox(Recovering.KEEP);
    final JButton deleteAll = new JButton("Delete All\u2026");
    final JButton later = new JButton();

    RecoverDialog(Window owner, Recovery recovery, Recovering.Screen screen) {
        super(owner, Recovering.TITLE, ModalityType.APPLICATION_MODAL);
        this.recovering = new Recovering(recovery, screen);
        setName("recover");
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel top = new JPanel(new BorderLayout());
        top.add(list, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(top, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        keep.addActionListener(e -> {
            recovering.on(keep.isSelected());
            fill();
        });
        deleteAll.addActionListener(e -> {
            recovering.deleteAll();
            fill();
        });
        later.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        buttons.add(deleteAll);
        buttons.add(later);
        JPanel setting = new JPanel(new GridLayout(0, 1));
        setting.add(keep);
        setting.add(new JLabel(Recovering.ABOUT));
        JPanel foot = new JPanel(new BorderLayout(0, 8));
        foot.add(setting, BorderLayout.CENTER);
        foot.add(buttons, BorderLayout.SOUTH);
        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        root.add(intro, BorderLayout.NORTH);
        root.add(scroll, BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(later);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        fill();
        setSize(new Dimension(680, 420));
        setLocationRelativeTo(owner);
    }

    /** Lists what there is now. */
    private void fill() {
        list.removeAll();
        for (Found each : recovering.found()) {
            list.add(row(each));
        }
        intro.setText("<html><body style='width:480px'>" + recovering.intro() + "</body></html>");
        keep.setSelected(recovering.on());
        deleteAll.setEnabled(!recovering.found().isEmpty());
        later.setText(recovering.found().isEmpty() ? "Close" : Recovering.LATER);
        list.revalidate();
        list.repaint();
    }

    private JComponent row(Found found) {
        JLabel name = new JLabel(Recovering.name(found));
        name.setFont(name.getFont().deriveFont(Font.BOLD));
        JLabel where = new JLabel(Recovering.where(found));
        where.setToolTipText(Recovering.where(found));
        JPanel words = new JPanel(new GridLayout(0, 1));
        for (JLabel each : new JLabel[] {name, new JLabel(Recovering.when(found)), where}) {
            each.putClientProperty("html.disable", true);   // a file can be called anything
            each.setMinimumSize(new Dimension(0, 0));
            words.add(each);
        }
        words.setPreferredSize(new Dimension(0, words.getPreferredSize().height));   // a long path is cut short, not made room for
        JButton open = new JButton("Open");
        open.getAccessibleContext().setAccessibleName("Open " + Recovering.name(found));
        open.setEnabled(Recovering.opens(found));
        open.addActionListener(e -> {
            boolean opened = recovering.open(found);
            fill();
            if (opened && recovering.found().isEmpty()) {
                dispose();
            }
        });
        JButton delete = new JButton("Delete\u2026");
        delete.getAccessibleContext().setAccessibleName("Delete " + Recovering.name(found));
        delete.addActionListener(e -> {
            recovering.delete(found);
            fill();
        });
        JPanel buttons = new JPanel();
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.add(open);
        buttons.add(Box.createHorizontalStrut(6));
        buttons.add(delete);
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 8));
        row.add(words, BorderLayout.CENTER);
        row.add(buttons, BorderLayout.EAST);
        return row;
    }

    /** Opens the window over an App Deck. */
    static void show(DApplet applet) {
        SwingAsks asks = new SwingAsks(() -> applet.frame().getOwnedWindows().length == 0 ? applet.frame() : front(applet.frame()));
        new RecoverDialog(applet.frame(), OfficeInfo.recovery(), new Recovering.Screen() {
            @Override
            public boolean verba(Found found) {
                return applet.goTo(VerbaView.class).map(view -> view.desk().recover(found)).orElse(false);
            }

            @Override
            public boolean numeri(Found found) {
                return applet.goTo(NumeriView.class).map(view -> view.recover(found)).orElse(false);
            }

            @Override
            public int choose(String title, String words, String... choices) {
                return asks.choose(title, words, choices);
            }

            @Override
            public void problem(String title, String words) {
                asks.problem(title, words);
            }
        }).setVisible(true);
    }

    private static Window front(Window frame) {
        for (Window each : frame.getOwnedWindows()) {
            if (each instanceof RecoverDialog && each.isVisible()) {
                return each;
            }
        }
        return frame;
    }

    /** Looks again. */
    void again() {
        recovering.look();
        fill();
    }

    /** Opens it only if there's something to recover, now or soon after. If it's open already, it lists that too. */
    static void offer(DApplet applet) {
        OfficeInfo.recovery().offer(() -> SwingUtilities.invokeLater(() -> {
            if (front(applet.frame()) instanceof RecoverDialog open) {
                open.again();
            } else if (applet.frame().isShowing() && !OfficeInfo.recovery().found().isEmpty()) {
                show(applet);
            }
        }));
    }
}

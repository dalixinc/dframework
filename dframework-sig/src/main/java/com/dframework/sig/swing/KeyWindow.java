package com.dframework.sig.swing;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.io.Serial;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;

import com.dframework.sig.Gpg;
import com.dframework.sig.GpgKey;
import com.dframework.sig.GpgKeyring;
import com.dframework.sig.GpgReport;
import com.dframework.swing.table.DTable;
import com.dframework.swing.util.SwingIcons;

/**
 * A key, opened from the Keys tab: its details, and, for a public key, the key
 * itself as text, which can be copied to give to someone. A private key's
 * window says it's never shown.
 */
final class KeyWindow extends JDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final JTextArea armour = new JTextArea(12, 66);
    private final JButton copy = new JButton("Copy key");

    private KeyWindow(Window owner, SigView view, Gpg gpg, GpgKey key, ZoneId zone) {
        super(owner, key.kind().label() + ": " + key.owner(), ModalityType.MODELESS);
        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JLabel title = new JLabel(key.owner());
        title.setIcon(KeysTab.icon(key).orElse(null));
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() * 1.3f));
        content.add(title, BorderLayout.NORTH);

        List<Map.Entry<String, String>> rows = GpgReport.keyDetails(key, zone);
        DTable details = new DTable(new AbstractTableModel() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public int getRowCount() {
                return rows.size();
            }

            @Override
            public int getColumnCount() {
                return 2;
            }

            @Override
            public String getColumnName(int column) {
                return column == 0 ? "Field" : "Value";
            }

            @Override
            public Object getValueAt(int row, int column) {
                return column == 0 ? rows.get(row).getKey() : rows.get(row).getValue();
            }
        });
        details.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        details.getColumnModel().getColumn(0).setMaxWidth(120);
        JScrollPane detailScroll = new JScrollPane(details);
        detailScroll.setPreferredSize(new Dimension(560, Math.min(260, 26 + rows.size() * details.getRowHeight())));

        armour.setEditable(false);
        armour.setFont(new Font(Font.MONOSPACED, Font.PLAIN, armour.getFont().getSize()));
        JPanel keyText = new JPanel(new BorderLayout(0, 4));
        if (key.kind() == GpgKey.Kind.PUBLIC) {
            keyText.add(new JLabel("The public key, as text: safe to give to anyone who should check your signatures."),
                    BorderLayout.NORTH);
            keyText.add(new JScrollPane(armour), BorderLayout.CENTER);
            armour.setText("Getting the key from gpg…");
            copy.setEnabled(false);
            copy.setIcon(SwingIcons.small("copy", 16).orElse(null));
            copy.addActionListener(e -> view.copy(armour.getText(), "Copied " + key.owner() + "'s public key"));
            fetch(view, gpg, key);
        } else {
            JLabel note = new JLabel(SigView.wrap(GpgReport.PRIVATE_NOT_SHOWN));
            note.setIcon(SwingIcons.small(KeysTab.PRIVATE_ICON, 16).orElse(null));
            keyText.add(note, BorderLayout.NORTH);
            copy.setVisible(false);
        }
        JPanel middle = new JPanel(new BorderLayout(0, 8));
        middle.add(detailScroll, BorderLayout.NORTH);
        middle.add(keyText, BorderLayout.CENTER);
        content.add(middle, BorderLayout.CENTER);
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        buttons.add(copy);
        buttons.add(close);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        getRootPane().setDefaultButton(close);
        pack();
        setLocationRelativeTo(owner);
    }

    private void fetch(SigView view, Gpg gpg, GpgKey key) {
        new SwingWorker<GpgKeyring.Shown, Void>() {
            @Override
            protected GpgKeyring.Shown doInBackground() {
                return GpgKeyring.show(gpg, view.setup.runner(), key, view.auditing(com.dframework.sig.GpgListener.NONE));
            }

            @Override
            protected void done() {
                try {
                    GpgKeyring.Shown s = get();
                    armour.setText(s.problem().isEmpty() ? s.armour() : s.problem());
                    copy.setEnabled(s.problem().isEmpty());
                } catch (Exception e) {
                    armour.setText("Couldn't get the key: " + e.getCause());
                }
                armour.setCaretPosition(0);
            }
        }.execute();
    }

    String keyText() {
        return armour.getText();
    }

    /** Opens a key's window beside Signature Manager. */
    static KeyWindow open(SigView view, Gpg gpg, GpgKey key, ZoneId zone) {
        KeyWindow w = new KeyWindow(SwingUtilities.getWindowAncestor(view), view, gpg, key, zone);
        w.setVisible(true);
        return w;
    }

    /** For tests: the window, built but not shown. */
    static KeyWindow build(SigView view, Gpg gpg, GpgKey key, ZoneId zone) {
        return new KeyWindow(null, view, gpg, key, zone);
    }
}

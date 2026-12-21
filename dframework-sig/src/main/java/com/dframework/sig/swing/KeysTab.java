package com.dframework.sig.swing;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;

import com.dframework.sig.Gpg;
import com.dframework.sig.GpgKey;
import com.dframework.sig.GpgKeyring;
import com.dframework.sig.GpgListener;
import com.dframework.sig.GpgReport;
import com.dframework.sig.GpgRunner;
import com.dframework.sig.Tone;
import com.dframework.swing.table.DTable;
import com.dframework.swing.util.SwingIcons;

/**
 * The Keys tab: every key on this computer's GPG keyring, public keys with a
 * key icon and private keys with a padlock. Double-click (or Enter) opens a
 * key: its details, and for a public key, the key itself as text.
 */
final class KeysTab extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Erin's icons: a key for a public key, a padlock for a private one. */
    static final String PUBLIC_ICON = "key";
    static final String PRIVATE_ICON = "lock";

    private final SigView view;
    private final JButton refresh = new JButton("Refresh");
    private final JButton open = new JButton("Open key");
    private final JLabel status = new JLabel(" ");
    private final KeyModel model = new KeyModel();
    private final DTable table = new DTable(model);

    private transient Optional<Gpg> gpg = Optional.empty();
    private boolean gpgKnown;
    private boolean shown;
    private transient GpgRunner runner;
    private transient SwingWorker<GpgKeyring.Listing, Void> running;
    private transient GpgKeyring.Listing last;

    KeysTab(SigView view) {
        super(new BorderLayout(0, 8));
        this.view = view;
        setBorder(BorderFactory.createEmptyBorder(10, 6, 6, 6));
        table.setEmptyText("No keys yet.");
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] widths = {28, 90, 300, 140, 90, 130};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getColumnModel().getColumn(0).setMaxWidth(32);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) {
                    openSelected();
                }
            }
        });
        table.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "openKey");
        table.getActionMap().put("openKey", new javax.swing.AbstractAction() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                openSelected();
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        refresh.setToolTipText("List the keyring's keys again");
        open.setToolTipText("See the key's details, and a public key as text (or double-click it)");

        JPanel top = new JPanel(new BorderLayout(8, 0));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        buttons.add(refresh);
        buttons.add(open);
        top.add(buttons, BorderLayout.WEST);
        top.add(status, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JLabel legend = new JLabel("A key is a public key, which anyone may have. A padlock is a private key, which "
                + "never leaves your keyring.");
        legend.setEnabled(false);
        add(legend, BorderLayout.SOUTH);

        refresh.addActionListener(e -> refresh());
        open.addActionListener(e -> openSelected());
        updateButtons();
    }

    void applyIcons() {
        refresh.setIcon(SwingIcons.small("refresh", 16).orElse(null));
        open.setIcon(SwingIcons.small("search", 16).orElse(null));
        model.fireTableDataChanged();
    }

    void gpgFound(Optional<Gpg> found) {
        gpg = found;
        gpgKnown = true;
        if (found.isEmpty()) {
            say(Tone.WARNING, "gpg isn't installed here, so there's no keyring to list.");
        } else if (shown) {
            refresh();
        }
        updateButtons();
    }

    /** Lists the keys the first time the tab is shown, once gpg is found. */
    void firstShown() {
        if (!shown) {
            shown = true;
            if (gpgKnown) {
                refresh();
            } else {
                say(Tone.NEUTRAL, "Looking for gpg…");
            }
        }
    }

    /** Lists the keyring's keys in the background. */
    void refresh() {
        shown = true;
        if (running != null || gpg.isEmpty()) {
            return;
        }
        say(Tone.NEUTRAL, "Listing the keys on your keyring…");
        runner = view.setup.runner();
        GpgRunner r = runner;
        Gpg g = gpg.get();
        GpgListener listener = view.auditing(GpgListener.NONE);
        running = new SwingWorker<>() {
            @Override
            protected GpgKeyring.Listing doInBackground() {
                return GpgKeyring.list(g, r, view.setup.keyringHome(), listener);
            }

            @Override
            protected void done() {
                running = null;
                try {
                    last = get();
                    model.setRows(last.keys());
                    say(last.problem().isEmpty() ? Tone.NEUTRAL : Tone.WARNING, GpgReport.keysStatus(last));
                } catch (Exception e) {
                    say(Tone.BAD, "Couldn't list the keys: " + e.getCause());
                }
                updateButtons();
            }
        };
        updateButtons();
        running.execute();
    }

    private void say(Tone tone, String text) {
        status.setForeground(SigView.colour(tone, getForeground()));
        status.setText(text);
    }

    String statusText() {
        return status.getText();
    }

    /** Opens the selected key. */
    void openSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || gpg.isEmpty()) {
            return;
        }
        GpgKey k = model.rows.get(table.convertRowIndexToModel(row));
        KeyWindow.open(view, gpg.get(), k, ZoneId.systemDefault());
    }

    List<GpgKey> keys() {
        return List.copyOf(model.rows);
    }

    void select(int row) {
        table.setRowSelectionInterval(row, row);
    }

    /** The icon shown for a key: a key for a public key, a padlock for a private one. */
    static Optional<Icon> icon(GpgKey k) {
        return SwingIcons.small(k.kind() == GpgKey.Kind.PUBLIC ? PUBLIC_ICON : PRIVATE_ICON, 16);
    }

    void stop() {
        if (runner != null) {
            runner.cancel();
        }
    }

    boolean isBusy() {
        return running != null;
    }

    private void updateButtons() {
        refresh.setEnabled(running == null && gpg.isPresent());
        open.setEnabled(table.getSelectedRow() >= 0);
    }

    /** The keys, with an icon for each kind. */
    final class KeyModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private static final String[] COLUMNS = {"", "Type", "Owner", "Key id", "Algorithm", "State"};
        transient List<GpgKey> rows = new ArrayList<>();

        void setRows(List<GpgKey> keys) {
            rows = new ArrayList<>(keys);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? Icon.class : String.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            GpgKey k = rows.get(row);
            return switch (column) {
                case 0 -> icon(k).orElse(null);
                case 1 -> k.kind().label();
                case 2 -> k.owner();
                case 3 -> k.keyId();
                case 4 -> k.algorithm();
                default -> GpgReport.state(k, ZoneId.systemDefault());
            };
        }
    }
}

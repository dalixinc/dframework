package com.dframework.sig.swing;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.Serial;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;

import com.dframework.core.exec.CommandLines;
import com.dframework.sig.Beside;
import com.dframework.sig.FileCheck;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgListener;
import com.dframework.sig.GpgReport;
import com.dframework.sig.GpgRunner;
import com.dframework.sig.GpgVerdict;
import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;
import com.dframework.sig.SignatureCheck;
import com.dframework.sig.Tone;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.table.DTable;
import com.dframework.swing.util.SwingIcons;

/** The GPG signature tab: the signature, an optional key file, Verify, the result, and gpg's own output. */
final class GpgTab extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final SigView view;
    private final JLabel banner = new JLabel(" ");
    private final DTextField signature = new DTextField(36);
    private final JButton browseSignature = new JButton("Browse…");
    private final DTextField key = new DTextField(36);
    private final JButton browseKey = new JButton("Browse…");
    private final JButton clearKey = new JButton("Clear");
    private final JTextArea keyNote = SigView.sentence();
    private final JButton verify = new JButton("Verify");
    private final JButton stop = new JButton("Stop");
    private final JLabel headline = SigView.headline();
    private final JTextArea result = SigView.sentence();
    private final DetailModel detailModel = new DetailModel();
    private final DTable detailTable = new DTable(detailModel);
    private final JButton copyFingerprint = new JButton("Copy fingerprint");
    private final JTextArea output = new JTextArea(6, 30);

    private transient Optional<Gpg> gpg = Optional.empty();
    private boolean gpgKnown;
    private transient GpgRunner runner;
    private transient SwingWorker<SignatureCheck.Result, Void> running;
    private transient SignatureCheck.Result last;

    GpgTab(SigView view) {
        super(new BorderLayout(0, 8));
        this.view = view;
        setBorder(BorderFactory.createEmptyBorder(10, 6, 6, 6));
        signature.putClientProperty("JTextField.placeholderText", "file.iso.asc, .sig or .gpg");
        signature.setToolTipText("The detached signature the publisher gives beside the download");
        key.putClientProperty("JTextField.placeholderText", "Optional: the publisher's public key, .asc or .gpg");
        key.setToolTipText("Check against this key, in a temporary keyring, instead of your own keyring");
        banner.setVisible(false);
        verify.setToolTipText("Check the signature with gpg");
        output.setEditable(false);
        output.setFont(new Font(Font.MONOSPACED, Font.PLAIN, output.getFont().getSize()));
        detailTable.setEmptyText("The signer, the key's fingerprint and the date appear here.");
        detailTable.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        detailTable.getColumnModel().getColumn(0).setPreferredWidth(120);
        detailTable.getColumnModel().getColumn(0).setMaxWidth(170);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 0, 3, 8);
        c.anchor = GridBagConstraints.WEST;
        row(form, c, 0, "Signature file", fieldRow(signature, browseSignature));
        row(form, c, 1, "Public key file", fieldRow(key, browseKey, clearKey));
        row(form, c, 2, "", keyNote);
        row(form, c, 3, "", flow(verify, stop));
        JPanel north = new JPanel(new BorderLayout(0, 6));
        north.add(banner, BorderLayout.NORTH);
        north.add(form, BorderLayout.CENTER);
        add(north, BorderLayout.NORTH);

        JPanel words = new JPanel(new BorderLayout(0, 4));
        words.add(headline, BorderLayout.NORTH);
        words.add(result, BorderLayout.CENTER);
        // The details and gpg's own output side by side, so both have height in a small window.
        JPanel details = new JPanel(new BorderLayout(0, 4));
        details.add(new JLabel("What gpg found"), BorderLayout.NORTH);
        details.add(new JScrollPane(detailTable), BorderLayout.CENTER);
        JPanel copyRow = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
        copyRow.add(copyFingerprint);
        details.add(copyRow, BorderLayout.SOUTH);
        JPanel raw = new JPanel(new BorderLayout(0, 4));
        raw.add(new JLabel("gpg's own output"), BorderLayout.NORTH);
        raw.add(new JScrollPane(output), BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, details, raw);
        split.setResizeWeight(0.5);
        split.setBorder(null);
        JPanel out = new JPanel(new BorderLayout(0, 6));
        out.add(words, BorderLayout.NORTH);
        out.add(split, BorderLayout.CENTER);
        add(out, BorderLayout.CENTER);

        browseSignature.addActionListener(e -> view.choose("Choose the signature file", view.besideFile())
                .ifPresent(p -> signature.setText(p.toString())));
        browseKey.addActionListener(e -> view.choose("Choose the publisher's public key file", view.besideFile())
                .ifPresent(p -> key.setText(p.toString())));
        clearKey.addActionListener(e -> key.setText(""));
        DocumentListener changed = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                inputsChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                inputsChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                inputsChanged();
            }
        };
        signature.getDocument().addDocumentListener(changed);
        key.getDocument().addDocumentListener(changed);
        verify.addActionListener(e -> verify());
        stop.addActionListener(e -> stop());
        copyFingerprint.addActionListener(e -> copyFingerprint());
        show(new GpgReport.Status(Tone.NEUTRAL, " ", GpgReport.IDLE));
        inputsChanged();
    }

    private static void row(JPanel form, GridBagConstraints c, int y, String label, JComponent field) {
        c.gridy = y;
        c.gridx = 0;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        form.add(new JLabel(label), c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(field, c);
    }

    private static JPanel fieldRow(JComponent field, JComponent... buttons) {
        JPanel p = new JPanel(new BorderLayout(6, 0));
        p.add(field, BorderLayout.CENTER);
        p.add(flow(buttons), BorderLayout.EAST);
        return p;
    }

    private static JPanel flow(JComponent... parts) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        for (JComponent part : parts) {
            p.add(part);
        }
        return p;
    }

    void applyIcons() {
        verify.setIcon(SwingIcons.small("certificate", 16).orElse(null));
        stop.setIcon(SwingIcons.small("stop", 16).orElse(null));
        copyFingerprint.setIcon(SwingIcons.small("copy", 16).orElse(null));
        browseSignature.setIcon(SwingIcons.small("open", 16).orElse(null));
        browseKey.setIcon(SwingIcons.small("key", 16).orElse(null));
    }

    void gpgFound(Optional<Gpg> found) {
        gpg = found;
        gpgKnown = true;
        verify.setToolTipText(found.map(g -> "Check the signature with " + g.program()
                + (g.version().isEmpty() ? "" : " (" + g.version() + ")")).orElse("gpg isn't installed here"));
        banner.setText("<html><body style='width:600px'>" + GpgReport.missingGpg(s -> "<b>" + s + "</b>",
                s -> "<code>" + s + "</code>") + "</body></html>");
        banner.setForeground(SigView.WARN);
        banner.setVisible(found.isEmpty());
        updateButtons();
    }

    /** Fills in the signature found beside the download, if the box is empty. */
    void fileChosen(Path file) {
        if (signature.getText().isBlank()) {
            Beside.signatures(file).stream().findFirst().ifPresent(p -> signature.setText(p.toString()));
        }
        inputsChanged();
    }

    void setSignature(Path p) {
        signature.setText(p.toString());
    }

    void setKey(Optional<Path> p) {
        key.setText(p.map(Path::toString).orElse(""));
    }

    private Optional<Path> keyFile() {
        String k = key.getText().strip();
        return k.isEmpty() ? Optional.empty() : Optional.of(Path.of(k));
    }

    private void inputsChanged() {
        SigView.say(keyNote, Tone.GOOD, key.getText().isBlank() ? "" : GpgReport.KEY_FILE_NOTE, this);
        view.updateUnderTheHood();
        updateButtons();
    }

    String keyNoteText() {
        return keyNote.getText();
    }

    String caption() {
        return key.getText().isBlank() ? GpgReport.CAPTION
                : "After importing the key file into a temporary keyring, this is the gpg command that runs:";
    }

    String preview(Optional<Gpg> found) {
        Path file = view.chosenFile().orElse(Path.of(SigSetup.FILE));
        Path sig = signature.getText().isBlank() ? Path.of(SigSetup.SIGNATURE) : Path.of(signature.getText().strip());
        try {
            return view.setup.previewVerify(found, file, sig, keyFile());
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** Checks the signature in the background. */
    void verify() {
        if (running != null || gpg.isEmpty()) {
            return;
        }
        Optional<String> problem = FileCheck.problem(view.fileText(), "the file to check")
                .or(() -> FileCheck.problem(signature.getText(), "the signature file"))
                .or(() -> key.getText().isBlank() ? Optional.empty() : FileCheck.problem(key.getText(), "the public key file"));
        if (problem.isPresent()) {
            show(new GpgReport.Status(Tone.BAD, "Couldn't check", problem.get()));
            return;
        }
        SignatureCheck.Request request = new SignatureCheck.Request(view.chosenFile().orElseThrow(),
                Path.of(signature.getText().strip()), keyFile());
        output.setText("");
        detailModel.setRows(List.of());
        show(new GpgReport.Status(Tone.NEUTRAL, "Checking…", request.publicKey().map(GpgReport::temporaryNote)
                .orElse(GpgReport.CHECKING_KEYRING)));
        runner = view.setup.runner();
        GpgRunner r = runner;
        Gpg g = gpg.get();
        GpgListener toScreen = new GpgListener() {
            @Override
            public void note(String text) {
                SwingUtilities.invokeLater(() -> output.append("# " + text + "\n"));
            }

            @Override
            public void started(List<String> command) {
                SwingUtilities.invokeLater(() -> output.append("$ " + CommandLines.display(command) + "\n"));
            }

            @Override
            public void line(String line) {
                SwingUtilities.invokeLater(() -> output.append(line + "\n"));
            }
        };
        GpgListener listener = view.auditing(toScreen);
        running = new SwingWorker<>() {
            @Override
            protected SignatureCheck.Result doInBackground() {
                return SignatureCheck.run(g, r, request, view.setup.keyringHome(), listener);
            }

            @Override
            protected void done() {
                running = null;
                try {
                    finished(request, get());
                } catch (Exception e) {
                    show(new GpgReport.Status(Tone.BAD, "Couldn't check", String.valueOf(e.getCause())));
                }
                updateButtons();
            }
        };
        updateButtons();
        running.execute();
    }

    private void finished(SignatureCheck.Request request, SignatureCheck.Result r) {
        last = r;
        view.context.audit(SigInfo.VERIFY_ACTION, GpgReport.details(request, r));
        GpgReport.Status s = GpgReport.status(r);
        show(s);
        detailModel.setRows(GpgReport.details(r, ZoneId.systemDefault()));
        if (r.commands().isEmpty()) {
            output.setText(String.join("\n", r.output()));
        }
        switch (r.verdict().outcome()) {
            case TRUSTED, NOT_TRUSTED -> view.toast(s.tone() == Tone.GOOD ? DToast::success : DToast::warning, s.headline());
            case BAD, EXPIRED_OR_REVOKED -> view.toast(DToast::error, s.headline());
            default -> { }
        }
        updateButtons();
    }

    private void show(GpgReport.Status s) {
        headline.setForeground(SigView.colour(s.tone(), getForeground()));
        headline.setText(s.headline());
        headline.setVisible(!s.headline().isBlank());
        result.setText(s.text());
    }

    void stop() {
        if (runner != null) {
            runner.cancel();
        }
    }

    void copyFingerprint() {
        if (last != null && !last.verdict().fingerprint().isEmpty()) {
            view.copy(last.verdict().fingerprint(), "Copied the fingerprint");
        }
    }

    boolean isBusy() {
        return running != null;
    }

    boolean gpgKnown() {
        return gpgKnown;
    }

    Optional<SignatureCheck.Result> lastResult() {
        return Optional.ofNullable(last);
    }

    String headlineText() {
        return headline.getText();
    }

    String outputText() {
        return output.getText();
    }

    boolean bannerShown() {
        return banner.isVisible();
    }

    private void updateButtons() {
        boolean busy = running != null;
        verify.setEnabled(!busy && gpg.isPresent());
        stop.setEnabled(busy);
        copyFingerprint.setEnabled(last != null && !last.verdict().fingerprint().isEmpty());
    }

    /** The details: signer, fingerprint, date, trust and keyring. */
    private static final class DetailModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private transient List<Map.Entry<String, String>> rows = List.of();

        void setRows(List<Map.Entry<String, String>> r) {
            rows = List.copyOf(r);
            fireTableDataChanged();
        }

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
    }

    /** For tests: whether the outcome is one of these. */
    boolean outcomeIs(GpgVerdict.Outcome o) {
        return last != null && last.verdict().outcome() == o;
    }
}

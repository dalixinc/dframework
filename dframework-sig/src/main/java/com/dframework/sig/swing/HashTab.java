package com.dframework.sig.swing;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.io.Serial;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.dframework.sig.Beside;
import com.dframework.sig.ChecksumFile;
import com.dframework.sig.ChecksumLine;
import com.dframework.sig.ExpectedHash;
import com.dframework.sig.FileCheck;
import com.dframework.sig.FileHasher;
import com.dframework.sig.HashAlgorithm;
import com.dframework.sig.HashCheck;
import com.dframework.sig.HashReport;
import com.dframework.sig.SigInfo;
import com.dframework.sig.Tone;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.util.SwingIcons;

/** The Hash check tab: algorithm, expected hash or checksum file, Check, and the result. */
final class HashTab extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final String LAST_ALGORITHM = "algorithm";

    private final SigView view;
    private final JComboBox<HashAlgorithm> algorithm = new JComboBox<>(HashAlgorithm.values());
    private final JTextArea caution = SigView.sentence();
    private final JTextArea expected = new JTextArea(2, 40);
    private final JTextArea expectedNote = SigView.sentence();
    private final JButton loadSums = new JButton("Load checksum file…");
    private final JButton clear = new JButton("Clear");
    private final JLabel offer = new JLabel(" ");
    private final JButton offerLoad = new JButton("Load it");
    private final DefaultListModel<ChecksumLine> entries = new DefaultListModel<>();
    private final JList<ChecksumLine> entryList = new JList<>(entries);
    private final JScrollPane entryScroll = new JScrollPane(entryList);
    private final JButton check = new JButton("Check");
    private final JButton stop = new JButton("Stop");
    private final JProgressBar progress = new JProgressBar(0, 1000);
    private final JLabel headline = SigView.headline();
    private final JTextArea result = SigView.sentence();
    private final JTextField computed = new JTextField();
    private final JButton copy = new JButton("Copy");

    private transient Optional<Path> offered = Optional.empty();
    private transient FileHasher hasher;
    private transient SwingWorker<HashCheck.Result, long[]> running;
    private transient HashCheck.Result last;
    private boolean filling;

    HashTab(SigView view) {
        super(new BorderLayout(0, 8));
        this.view = view;
        setBorder(BorderFactory.createEmptyBorder(10, 6, 6, 6));
        algorithm.setSelectedItem(HashAlgorithm.fromName(view.context.preferences().get(LAST_ALGORITHM, "SHA-256"))
                .orElse(HashAlgorithm.SHA_256));
        algorithm.setToolTipText("The hash the publisher gives. SHA-256 is the usual one.");
        expected.setLineWrap(true);
        expected.setFont(new Font(Font.MONOSPACED, Font.PLAIN, expected.getFont().getSize()));
        expected.setToolTipText("Paste the publisher's hash: the hash alone, a line from SHA256SUMS, or the BSD style "
                + "\"SHA256 (file) = hash\"");
        entryList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        entryList.setVisibleRowCount(4);
        entryList.setCellRenderer(new DefaultListCellRenderer() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                ChecksumLine c = (ChecksumLine) value;
                String name = c.fileName().isEmpty() ? "(no name)" : c.fileName();
                return super.getListCellRendererComponent(list, name + "   " + c.hex(), index, isSelected, cellHasFocus);
            }
        });
        entryScroll.setVisible(false);
        offer.setVisible(false);
        offerLoad.setVisible(false);
        computed.setEditable(false);
        computed.setFont(new Font(Font.MONOSPACED, Font.BOLD, computed.getFont().getSize()));
        progress.setStringPainted(true);
        progress.setString(" ");
        check.setToolTipText("Work out the file's hash, and compare it with the expected one");
        copy.setToolTipText("Copy the computed hash");

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 0, 3, 8);
        c.anchor = GridBagConstraints.NORTHWEST;
        row(form, c, 0, "Algorithm", flow(algorithm));
        row(form, c, 1, "", caution);
        row(form, c, 2, "Expected hash", new JScrollPane(expected));
        row(form, c, 3, "", expectedNote);
        row(form, c, 4, "", flow(loadSums, clear, offer, offerLoad));
        row(form, c, 5, "", entryScroll);
        row(form, c, 6, "", flow(check, stop));
        row(form, c, 7, "", progress);
        add(form, BorderLayout.NORTH);

        JPanel out = new JPanel(new BorderLayout(0, 6));
        JPanel words = new JPanel(new BorderLayout(0, 4));
        words.add(headline, BorderLayout.NORTH);
        words.add(result, BorderLayout.CENTER);
        out.add(words, BorderLayout.NORTH);
        JPanel hashRow = new JPanel(new BorderLayout(8, 0));
        hashRow.add(new JLabel("Computed hash"), BorderLayout.WEST);
        hashRow.add(computed, BorderLayout.CENTER);
        hashRow.add(copy, BorderLayout.EAST);
        out.add(hashRow, BorderLayout.SOUTH);
        add(out, BorderLayout.CENTER);

        algorithm.addActionListener(e -> algorithmChosen(true));
        expected.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                expectedChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                expectedChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                expectedChanged();
            }
        });
        loadSums.addActionListener(e -> browseChecksums());
        clear.addActionListener(e -> clearExpected());
        offerLoad.addActionListener(e -> offered.ifPresent(this::loadChecksums));
        entryList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && entryList.getSelectedValue() != null && !filling) {
                expected.setText(entryList.getSelectedValue().hex());
            }
        });
        check.addActionListener(e -> check());
        stop.addActionListener(e -> stop());
        copy.addActionListener(e -> copyHash());
        algorithmChosen(false);
        HashReport.Status idle = new HashReport.Status(Tone.NEUTRAL, " ", HashReport.IDLE);
        show(idle);
        updateButtons();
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

    private static JPanel flow(JComponent... parts) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        for (JComponent part : parts) {
            p.add(part);
        }
        return p;
    }

    void applyIcons() {
        check.setIcon(SwingIcons.small("search", 16).orElse(null));
        stop.setIcon(SwingIcons.small("stop", 16).orElse(null));
        copy.setIcon(SwingIcons.small("copy", 16).orElse(null));
        loadSums.setIcon(SwingIcons.small("open", 16).orElse(null));
    }

    HashAlgorithm algorithm() {
        return (HashAlgorithm) algorithm.getSelectedItem();
    }

    /** Shows MD5's warning (and a toast) or SHA-1's note, and remembers the choice. */
    private void algorithmChosen(boolean byPerson) {
        HashAlgorithm a = algorithm();
        view.context.preferences().put(LAST_ALGORITHM, a.label());
        SigView.say(caution, a == HashAlgorithm.MD5 ? Tone.BAD : Tone.WARNING, a.caution().orElse(""), this);
        if (byPerson && a == HashAlgorithm.MD5) {
            view.toast(DToast::warning, HashAlgorithm.MD5_WARNING);
        }
        expectedChanged();
        view.updateUnderTheHood();
    }

    void setAlgorithm(HashAlgorithm a) {
        algorithm.setSelectedItem(a);
    }

    void setExpected(String text) {
        expected.setText(text);
    }

    String cautionText() {
        return caution.getText();
    }

    String expectedNoteText() {
        return expectedNote.getText();
    }

    /** Says plainly what's wrong with the pasted hash, as it's typed. */
    private void expectedChanged() {
        Optional<String> name = view.chosenFile().map(p -> p.getFileName() == null ? "" : p.getFileName().toString());
        ExpectedHash.Reading r = ExpectedHash.read(expected.getText(), name);
        String note = "";
        Tone tone = Tone.BAD;
        if (r instanceof ExpectedHash.Problem p) {
            note = p.message();
        } else if (r instanceof ExpectedHash.Found f) {
            if (f.hash().algorithm().isPresent() && f.hash().algorithm().get() != algorithm()) {
                // The pasted line says which: choose it, as people would.
                setAlgorithm(f.hash().algorithm().get());
                return;
            }
            Optional<String> problem = f.hash().problemWith(algorithm());
            Optional<String> warning = name.flatMap(f.hash()::nameWarning);
            note = problem.or(() -> warning).orElse("");
            tone = problem.isPresent() ? Tone.BAD : Tone.WARNING;
        }
        SigView.say(expectedNote, tone, note, this);
        updateButtons();
    }

    private void clearExpected() {
        expected.setText("");
        entries.clear();
        entryScroll.setVisible(false);
        revalidate();
    }

    /** Offers a checksum file found beside the chosen file. */
    void fileChosen(Path file) {
        List<Path> found = Beside.checksums(file);
        offered = found.stream().findFirst();
        offer.setText(offered.map(p -> "Beside it: " + p.getFileName()).orElse(" "));
        offer.setVisible(offered.isPresent());
        offerLoad.setVisible(offered.isPresent());
        expectedChanged();
    }

    void browseChecksums() {
        view.choose("Choose the checksum file, such as SHA256SUMS", view.besideFile()).ifPresent(this::loadChecksums);
    }

    /** Loads a checksum file, chooses its algorithm, and picks the chosen file's line. */
    void loadChecksums(Path path) {
        Optional<String> problem = FileCheck.problem(path, "the checksum file");
        if (problem.isPresent()) {
            SigView.say(expectedNote, Tone.BAD, problem.get(), this);
            return;
        }
        ChecksumFile sums;
        try {
            sums = ChecksumFile.read(path);
        } catch (IOException | IllegalArgumentException e) {
            SigView.say(expectedNote, Tone.BAD, e.getMessage(), this);
            return;
        }
        filling = true;
        entries.clear();
        sums.entries().forEach(entries::addElement);
        filling = false;
        entryScroll.setVisible(true);
        sums.suggestedAlgorithm().ifPresent(this::setAlgorithm);
        Optional<String> name = view.chosenFile().map(p -> p.getFileName().toString());
        Optional<ChecksumLine> mine = name.flatMap(sums::find);
        if (mine.isPresent()) {
            entryList.setSelectedValue(mine.get(), true);
            expected.setText(mine.get().hex());
        } else {
            SigView.say(expectedNote, Tone.BAD, name.isEmpty() ? "Choose the file to check, then pick its line below."
                    : path.getFileName() + " has no line for " + name.get() + ". It has: "
                    + String.join(", ", sums.names()) + ".", this);
        }
        revalidate();
    }

    int checksumEntries() {
        return entries.size();
    }

    /** Works out the hash in the background, then compares it. */
    void check() {
        if (running != null) {
            return;
        }
        Optional<String> problem = FileCheck.problem(view.fileText(), "the file to check");
        if (problem.isPresent()) {
            show(new HashReport.Status(Tone.BAD, "Couldn't read", problem.get()));
            return;
        }
        Path file = view.chosenFile().orElseThrow();
        HashAlgorithm a = algorithm();
        ExpectedHash.Reading r = ExpectedHash.read(expected.getText(), Optional.ofNullable(file.getFileName())
                .map(Path::toString));
        Optional<String> want = Optional.empty();
        if (r instanceof ExpectedHash.Problem p) {
            show(new HashReport.Status(Tone.BAD, "Check the expected hash", p.message()));
            return;
        }
        if (r instanceof ExpectedHash.Found f) {
            Optional<String> wrong = f.hash().problemWith(a);
            if (wrong.isPresent()) {
                show(new HashReport.Status(Tone.BAD, "Check the expected hash", wrong.get()));
                return;
            }
            want = Optional.of(f.hash().hex());
        }
        if (a == HashAlgorithm.MD5) {
            view.toast(DToast::warning, HashAlgorithm.MD5_WARNING);
        }
        computed.setText("");
        progress.setValue(0);
        show(new HashReport.Status(Tone.NEUTRAL, "Checking…", "Reading " + file.getFileName() + "…"));
        hasher = new FileHasher();
        FileHasher h = hasher;
        Optional<String> compareWith = want;
        running = new SwingWorker<>() {
            @Override
            protected HashCheck.Result doInBackground() {
                return HashCheck.run(h, file, a, compareWith, (read, size) -> publish(new long[] {read, size}));
            }

            @Override
            protected void process(List<long[]> chunks) {
                long[] latest = chunks.get(chunks.size() - 1);
                progress.setValue(latest[1] == 0 ? 1000 : (int) (latest[0] * 1000 / latest[1]));
                progress.setString(HashReport.progress(latest[0], latest[1]));
            }

            @Override
            protected void done() {
                running = null;
                try {
                    finished(get());
                } catch (InterruptedException | ExecutionException e) {
                    show(new HashReport.Status(Tone.BAD, "Couldn't read", String.valueOf(e.getCause())));
                } catch (java.util.concurrent.CancellationException e) {
                    show(new HashReport.Status(Tone.WARNING, "Cancelled", "Stopped."));
                }
                updateButtons();
            }
        };
        updateButtons();
        running.execute();
    }

    private void finished(HashCheck.Result r) {
        last = r;
        view.context.audit(SigInfo.HASH_ACTION, HashReport.details(r, view.setup.system()));
        HashReport.Status s = HashReport.status(r);
        show(s);
        computed.setText(r.computed());
        computed.setCaretPosition(0);
        if (r.outcome() == HashCheck.Outcome.PASS) {
            view.toast(DToast::success, "Pass: the hash matches");
        } else if (r.outcome() == HashCheck.Outcome.MISMATCH) {
            view.toast(DToast::error, "Mismatch: the hash doesn't match");
        }
    }

    private void show(HashReport.Status s) {
        headline.setForeground(SigView.colour(s.tone(), getForeground()));
        headline.setText(s.headline());
        headline.setVisible(!s.headline().isBlank());
        result.setText(s.text());
    }

    void stop() {
        if (hasher != null) {
            hasher.cancel();
        }
    }

    void copyHash() {
        if (!computed.getText().isEmpty()) {
            view.copy(computed.getText(), "Copied the " + algorithm().label() + " hash");
        }
    }

    boolean isBusy() {
        return running != null;
    }

    Optional<HashCheck.Result> lastResult() {
        return Optional.ofNullable(last);
    }

    String headlineText() {
        return headline.getText();
    }

    String computedHash() {
        return computed.getText();
    }

    private void updateButtons() {
        boolean busy = running != null;
        check.setEnabled(!busy);
        stop.setEnabled(busy);
        algorithm.setEnabled(!busy);
        copy.setEnabled(!busy && !computed.getText().isEmpty());
        if (!busy && progress.getValue() == 0) {
            progress.setString(" ");
        }
    }
}

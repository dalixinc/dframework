package com.dframework.sig.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.Serial;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.TransferHandler;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.dframework.core.exec.CommandRunner;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgListener;
import com.dframework.sig.GpgReport;
import com.dframework.sig.HashReport;
import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;
import com.dframework.sig.Tone;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.util.SwingIcons;

/**
 * Signature Manager's user interface: the file to check, then three tabs
 * (Hash check, GPG signature and Keys), and "Under the hood", which shows the
 * command behind each tab, the commands run, and which gpg and keyring are
 * used. Hashing and gpg run on background threads.
 */
final class SigView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    static final Color GOOD = new Color(0x27AE60);
    static final Color WARN = new Color(0xD08C00);
    static final Color BAD = new Color(0xE0443E);

    private static final String LAST_FOLDER = "lastFolder";

    final transient PluginContext context;
    final transient SigSetup setup;
    private final DTextField file = new DTextField(40);
    private final JButton browse = new JButton("Browse…");
    private final JTabbedPane tabs = new JTabbedPane();
    final HashTab hash;
    final GpgTab gpg;
    final KeysTab keys;
    private final DCommandPane commandPane;
    private final JLabel whichGpg = new JLabel(" ");
    private final DCollapsiblePane underTheHood;
    private transient Optional<Gpg> foundGpg = Optional.empty();
    private boolean gpgLooked;

    SigView(PluginContext context, SigSetup setup) {
        super(new BorderLayout(0, 6));
        this.context = context;
        this.setup = setup;
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
        commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), SigInfo.HASH_ACTION,
                SigInfo.GPG_ACTION);

        file.putClientProperty("JTextField.placeholderText", "The download: an installer, an ISO, a zip… or drop it here");
        file.setToolTipText("The file to check. Type its path, choose it, or drag it onto Signature Manager.");
        browse.setToolTipText("Choose the file to check");
        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.add(new JLabel("File to check"), BorderLayout.WEST);
        top.add(file, BorderLayout.CENTER);
        top.add(browse, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        hash = new HashTab(this);
        gpg = new GpgTab(this);
        keys = new KeysTab(this);
        tabs.addTab("Hash check", hash);
        tabs.addTab("GPG signature", gpg);
        tabs.addTab("Keys", keys);

        whichGpg.setEnabled(false);
        JPanel hood = new JPanel(new BorderLayout(0, 4));
        whichGpg.setBorder(BorderFactory.createEmptyBorder(4, 18, 0, 4));
        hood.add(whichGpg, BorderLayout.NORTH);
        hood.add(commandPane, BorderLayout.CENTER);
        underTheHood = new DCollapsiblePane("Under the hood", hood);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        add(DCollapsiblePane.splitBelow(tabs, underTheHood), BorderLayout.CENTER);

        browse.addActionListener(e -> browseFile());
        file.addActionListener(e -> fileChosen());
        file.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateUnderTheHood();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateUnderTheHood();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateUnderTheHood();
            }
        });
        tabs.addChangeListener(e -> {
            updateUnderTheHood();
            if (tabs.getSelectedComponent() == keys) {
                keys.firstShown();
            }
        });
        setTransferHandler(new FileDrop());
        applyIcons();
        SwingIcons.onChange(this::applyIcons);
        lookForGpg();
        updateUnderTheHood();
    }

    private void applyIcons() {
        browse.setIcon(SwingIcons.small("open", 16).orElse(null));
        tabs.setIconAt(0, SwingIcons.small("file", 16).orElse(null));
        tabs.setIconAt(1, SwingIcons.small("certificate", 16).orElse(null));
        tabs.setIconAt(2, SwingIcons.small("key", 16).orElse(null));
        hash.applyIcons();
        gpg.applyIcons();
        keys.applyIcons();
    }

    /** Finds gpg in the background, then tells the GPG and Keys tabs. */
    private void lookForGpg() {
        new SwingWorker<Optional<Gpg>, Void>() {
            @Override
            protected Optional<Gpg> doInBackground() {
                return setup.findGpg();
            }

            @Override
            protected void done() {
                try {
                    foundGpg = get();
                } catch (Exception e) {
                    foundGpg = Optional.empty();
                }
                gpgLooked = true;
                whichGpg.setText(setup.describe(foundGpg));
                gpg.gpgFound(foundGpg);
                keys.gpgFound(foundGpg);
                updateUnderTheHood();
            }
        }.execute();
    }

    // ---- the file ------------------------------------------------------------------------------

    /** The file to check, if a path is typed. */
    Optional<Path> chosenFile() {
        String text = file.getText().strip();
        if (text.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Path.of(text));
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    String fileText() {
        return file.getText();
    }

    void browseFile() {
        choose("Choose the file to check", null).ifPresent(this::chooseFile);
    }

    /** Sets the file to check, and offers what's beside it. */
    void chooseFile(Path chosen) {
        file.setText(chosen.toString());
        fileChosen();
    }

    private void fileChosen() {
        chosenFile().ifPresent(f -> {
            Path folder = f.toAbsolutePath().getParent();
            if (folder != null) {
                context.preferences().put(LAST_FOLDER, folder.toString());
            }
            hash.fileChosen(f);
            gpg.fileChosen(f);
        });
        updateUnderTheHood();
    }

    /** A file chooser starting in the last folder used. */
    Optional<Path> choose(String title, Path startIn) {
        JFileChooser chooser = new JFileChooser(startIn != null ? startIn.toFile()
                : new File(context.preferences().get(LAST_FOLDER, System.getProperty("user.home"))));
        chooser.setDialogTitle(title);
        return chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION
                ? Optional.of(chooser.getSelectedFile().toPath()) : Optional.empty();
    }

    /** The folder a chooser for a file beside the download should start in. */
    Path besideFile() {
        return chosenFile().map(Path::toAbsolutePath).map(Path::getParent).orElse(null);
    }

    // ---- shared by the tabs ------------------------------------------------------------------------

    /** Tells the audit log about a gpg command, which the command history then lists. */
    GpgListener auditing(GpgListener toScreen) {
        return new GpgListener() {
            @Override
            public void note(String text) {
                toScreen.note(text);
            }

            @Override
            public void started(List<String> command) {
                toScreen.started(command);
            }

            @Override
            public void line(String line) {
                toScreen.line(line);
            }

            @Override
            public void finished(List<String> command, CommandRunner.Outcome outcome, boolean timedOut) {
                context.audit(SigInfo.GPG_ACTION, GpgReport.keysDetails(command, outcome, timedOut));
                toScreen.finished(command, outcome, timedOut);
            }
        };
    }

    void updateUnderTheHood() {
        if (hash == null || gpg == null || keys == null) {
            return;   // still being built
        }
        Component tab = tabs.getSelectedComponent();
        if (tab == hash) {
            commandPane.setCaption(HashReport.CAPTION);
            commandPane.setCommand(chosenFile().map(f -> HashReport.display(hash.algorithm(), f, setup.system()))
                    .orElse(HashReport.display(hash.algorithm(), Path.of("FILE"), setup.system())));
        } else if (tab == gpg) {
            commandPane.setCaption(gpg.caption());
            commandPane.setCommand(gpg.preview(foundGpg));
        } else {
            commandPane.setCaption(GpgReport.KEYS_CAPTION);
            commandPane.setCommand(setup.previewList(foundGpg));
        }
    }

    void selectTab(int index) {
        tabs.setSelectedIndex(index);
    }

    int selectedTab() {
        return tabs.getSelectedIndex();
    }

    boolean gpgLooked() {
        return gpgLooked;
    }

    void copy(String text, String said) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        toast(DToast::info, said);
    }

    /** Shows a toast, if the view is in a window (it isn't in some tests). */
    void toast(BiFunction<Component, String, DToast> kind, String message) {
        if (SwingUtilities.getWindowAncestor(this) != null && isShowing()) {
            kind.apply(this, message);
        }
    }

    static Color colour(Tone tone, Color neutral) {
        return switch (tone) {
            case NEUTRAL -> neutral;
            case GOOD -> GOOD;
            case WARNING -> WARN;
            case BAD -> BAD;
        };
    }

    /** A large result headline. */
    static JLabel headline() {
        JLabel l = new JLabel(" ");
        l.setFont(l.getFont().deriveFont(Font.BOLD, l.getFont().getSize2D() * 1.5f));
        return l;
    }

    /** Text that wraps, for a result's sentence. */
    static String wrap(String text) {
        return "<html><body style='width:740px'>" + escape(text) + "</body></html>";
    }

    /** A sentence that wraps to the width it's given, looking like a label: for results and notes. */
    static javax.swing.JTextArea sentence() {
        javax.swing.JTextArea t = new javax.swing.JTextArea();
        t.setEditable(false);
        t.setFocusable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setOpaque(false);
        t.setBorder(BorderFactory.createEmptyBorder());
        t.setFont(new JLabel().getFont());
        return t;
    }

    /** Shows a sentence in its tone, hiding it while there's nothing to say. */
    static void say(javax.swing.JTextArea t, Tone tone, String text, JComponent neutralFrom) {
        t.setForeground(colour(tone, neutralFrom.getForeground()));
        t.setText(text);
        t.setVisible(!text.isBlank());
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ---- commands ----------------------------------------------------------------------------------

    void checkHash() {
        selectTab(0);
        hash.check();
    }

    void copyHash() {
        hash.copyHash();
    }

    void browseChecksums() {
        selectTab(0);
        hash.browseChecksums();
    }

    void verify() {
        selectTab(1);
        gpg.verify();
    }

    void copyFingerprint() {
        gpg.copyFingerprint();
    }

    void showKeys() {
        selectTab(2);
        keys.refresh();
    }

    void stop() {
        hash.stop();
        gpg.stop();
        keys.stop();
    }

    void focusFile() {
        file.requestFocusInWindow();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    boolean isBusy() {
        return hash.isBusy() || gpg.isBusy() || keys.isBusy();
    }

    /** Stops whatever is running and detaches from the audit log. */
    void dispose() {
        stop();
        commandPane.dispose();
    }

    /** Takes a file dropped anywhere on Signature Manager as the file to check. */
    private final class FileDrop extends TransferHandler {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public boolean canImport(TransferSupport support) {
            return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
        }

        @Override
        public boolean importData(TransferSupport support) {
            try {
                List<?> files = (List<?>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                if (!files.isEmpty() && files.get(0) instanceof File f) {
                    chooseFile(f.toPath());
                    return true;
                }
            } catch (Exception e) {
                // Not a file after all.
            }
            return false;
        }
    }


}

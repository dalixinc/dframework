package com.dframework.swing.plugin;

import com.dframework.core.applet.AppletDraft;
import com.dframework.core.export.AdminItem;
import com.dframework.core.export.AppDeckExporter;
import com.dframework.core.export.ExportException;
import com.dframework.core.export.ExportKind;
import com.dframework.core.export.ExportRequest;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.Toolkit;
import com.dframework.core.export.WebBuild;
import com.dframework.core.plugin.Plugin;
import com.dframework.swing.util.WrappedText;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
import java.io.Serial;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * The Meta Creator's Export App Deck dialog: which kind, which toolkit, whether to include the assistant, and for
 * the web which Admin screens, then where to save it, then the export's progress and output. The work is done by
 * {@link AppDeckExporter}, off the screen's thread.
 */
final class DExportDialog extends JDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient AppletDraft draft;
    private final transient List<? extends Plugin> installed;
    private final transient Supplier<WebBuild> webSource;
    private final transient Consumer<ExportException> onProblems;
    private transient WebBuild web;
    private transient Path folder;

    private final transient Map<ExportKind, JRadioButton> kinds = new EnumMap<>(ExportKind.class);
    private final JRadioButton swing = new JRadioButton(Toolkit.SWING.label(), true);
    private final JRadioButton javafx = new JRadioButton(Toolkit.JAVAFX.label());
    private final JCheckBox assistant = new JCheckBox(ExportText.ASSISTANT);
    private final transient Map<AdminItem, JCheckBox> admin = new EnumMap<>(AdminItem.class);
    private final WrappedText note = new WrappedText("");
    private final JTextArea output = new JTextArea(10, 60);
    private final JButton export = new JButton(ExportText.EXPORT);
    private final JButton openFolder = new JButton(ExportText.OPEN_FOLDER);
    private final JButton close = new JButton("Close");
    private transient Path lastZip;

    /**
     * @param unsaved    whether what's on screen has changes that aren't saved
     * @param folder     where to offer to save the zip first
     * @param onProblems called, after the dialog closes, if the App Deck's problems stopped the export
     */
    DExportDialog(Component owner, AppletDraft draft, boolean unsaved, List<? extends Plugin> installed,
            Supplier<WebBuild> webSource, Path folder, Consumer<ExportException> onProblems) {
        super(SwingUtilities.getWindowAncestor(owner), ExportText.TITLE, ModalityType.APPLICATION_MODAL);
        this.draft = draft;
        this.installed = installed;
        this.webSource = webSource;
        this.folder = folder;
        this.onProblems = onProblems;

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        JLabel intro = new JLabel(ExportText.intro(draft.name()));
        intro.setFont(intro.getFont().deriveFont(Font.BOLD));
        form.add(left(intro));
        if (unsaved) {
            form.add(left(new JLabel(ExportText.UNSAVED)));
        }

        form.add(heading(ExportText.KIND));
        ButtonGroup kindGroup = new ButtonGroup();
        for (ExportKind kind : ExportKind.values()) {
            JRadioButton button = new JRadioButton(kind.label() + ":  " + kind.sentence(), kind == ExportKind.DESKTOP);
            kindGroup.add(button);
            kinds.put(kind, button);
            button.addActionListener(e -> refresh());
            form.add(left(button));
        }
        ExportText.nativeMissing().ifPresent(why -> {
            kinds.get(ExportKind.NATIVE).setEnabled(false);
            kinds.get(ExportKind.NATIVE).setToolTipText(why);
        });

        form.add(heading(ExportText.TOOLKIT));
        ButtonGroup toolkitGroup = new ButtonGroup();
        toolkitGroup.add(swing);
        toolkitGroup.add(javafx);
        javafx.setToolTipText(ExportText.javafxTip());
        JPanel toolkits = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        toolkits.add(swing);
        toolkits.add(Box.createHorizontalStrut(12));
        toolkits.add(javafx);
        form.add(left(toolkits));
        // Swing is the usual choice; a toolkit this program hasn't got can't be chosen, and says why.
        AppDeckExporter.cannotExport(Toolkit.SWING).ifPresent(why -> disable(swing, why));
        AppDeckExporter.cannotExport(Toolkit.JAVAFX).ifPresent(why -> disable(javafx, why));
        if (!swing.isEnabled() && javafx.isEnabled()) {
            javafx.setSelected(true);
        }
        swing.addActionListener(e -> refresh());
        javafx.addActionListener(e -> refresh());

        assistant.setToolTipText(ExportText.ASSISTANT_TIP);
        form.add(Box.createVerticalStrut(6));
        form.add(left(assistant));

        form.add(heading(ExportText.ADMIN));
        JPanel adminRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        for (AdminItem item : AdminItem.values()) {
            JCheckBox box = new JCheckBox(item.label(), true);
            box.setToolTipText(item.always() ? ExportText.ADMIN_TIP : null);
            admin.put(item, box);
            adminRow.add(box);
            adminRow.add(Box.createHorizontalStrut(10));
        }
        form.add(left(adminRow));
        form.add(Box.createVerticalStrut(8));
        form.add(left(note));

        output.setEditable(false);
        output.setFont(new Font(Font.MONOSPACED, Font.PLAIN, output.getFont().getSize()));
        JScrollPane outputScroller = new JScrollPane(output);
        outputScroller.setBorder(BorderFactory.createTitledBorder("Output"));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(openFolder);
        buttons.add(export);
        buttons.add(close);
        openFolder.setEnabled(false);
        export.addActionListener(e -> chooseAndExport());
        openFolder.addActionListener(e -> openFolder());
        close.addActionListener(e -> dispose());

        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(form, BorderLayout.NORTH);
        JPanel middle = new JPanel(new BorderLayout());
        middle.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        middle.add(outputScroller, BorderLayout.CENTER);
        root.add(middle, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(export);
        refresh();
        pack();
        setMinimumSize(new Dimension(Math.max(getWidth(), 640), getHeight()));
        setLocationRelativeTo(owner);
    }

    private static JComponent left(JComponent component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        return component;
    }

    private static JComponent heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        label.setBorder(BorderFactory.createEmptyBorder(10, 0, 2, 0));
        return left(label);
    }

    private static void disable(JRadioButton button, String why) {
        button.setEnabled(false);
        button.setToolTipText(why);
    }

    ExportKind kind() {
        return kinds.entrySet().stream().filter(entry -> entry.getValue().isSelected()).findFirst()
                .map(Map.Entry::getKey).orElse(ExportKind.DESKTOP);
    }

    Toolkit toolkit() {
        return javafx.isSelected() ? Toolkit.JAVAFX : Toolkit.SWING;
    }

    /** Turns on what goes with the kind chosen, and says what's worth knowing about it. */
    private void refresh() {
        boolean webKind = kind() == ExportKind.WEB;
        swing.setEnabled(!webKind && AppDeckExporter.cannotExport(Toolkit.SWING).isEmpty());
        javafx.setEnabled(!webKind && AppDeckExporter.cannotExport(Toolkit.JAVAFX).isEmpty());
        assistant.setEnabled(!webKind);
        for (Map.Entry<AdminItem, JCheckBox> entry : admin.entrySet()) {
            entry.getValue().setEnabled(webKind && !entry.getKey().always());
        }
        String text;
        boolean ready = true;
        if (webKind) {
            web = webSource.get();
            if (web.web().isEmpty()) {
                text = web.problem();
                ready = false;
            } else {
                text = "From " + web.web().get().resolve("dist") + "." + web.outOfDate().map(old -> " " + old).orElse("");
            }
        } else if (toolkit() == Toolkit.JAVAFX) {
            text = ExportText.javafxTip();
        } else {
            text = "";
        }
        note.setText(text);
        export.setEnabled(ready);
        pack();
    }

    /** Where to save it, asking before replacing a file, then the export itself. */
    private void chooseAndExport() {
        ExportKind kind = kind();
        Toolkit toolkit = toolkit();
        if (kind == ExportKind.WEB && web.outOfDate().isPresent()
                && JOptionPane.showConfirmDialog(this, web.outOfDate().get() + "\n\n" + ExportText.OLD_WEB, ExportText.TITLE,
                        JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        JFileChooser chooser = new JFileChooser(folder.toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("Zip files (.zip)", "zip"));
        chooser.setSelectedFile(folder.resolve(AppDeckExporter.suggestedName(AppDeckExporter.idOf(draft), kind, toolkit)).toFile());
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path zip = chooser.getSelectedFile().toPath();
        if (!zip.getFileName().toString().endsWith(".zip")) {
            zip = zip.resolveSibling(zip.getFileName() + ".zip");
        }
        boolean replace = false;
        if (Files.exists(zip)) {
            if (JOptionPane.showConfirmDialog(this, ExportText.replace(zip.getFileName().toString()), ExportText.TITLE,
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                return;
            }
            replace = true;
        }
        folder = zip.toAbsolutePath().getParent();
        Set<AdminItem> chosenAdmin = EnumSet.noneOf(AdminItem.class);
        admin.forEach((item, box) -> {
            if (box.isSelected() || item.always()) {
                chosenAdmin.add(item);
            }
        });
        ExportRequest request = new ExportRequest(draft, installed, kind, toolkit, assistant.isSelected(), chosenAdmin,
                kind == ExportKind.WEB ? web.web() : Optional.empty(), zip, replace);
        run(request);
    }

    private void run(ExportRequest request) {
        output.setText("");
        export.setEnabled(false);
        close.setEnabled(false);
        openFolder.setEnabled(false);
        note.setText(ExportText.WORKING);
        new SwingWorker<AppDeckExporter.Result, String>() {
            @Override
            protected AppDeckExporter.Result doInBackground() throws ExportException {
                return AppDeckExporter.export(request, this::publish);
            }

            @Override
            protected void process(List<String> lines) {
                for (String line : lines) {
                    output.append(line + "\n");
                }
                output.setCaretPosition(output.getDocument().getLength());
            }

            @Override
            protected void done() {
                export.setEnabled(true);
                close.setEnabled(true);
                try {
                    AppDeckExporter.Result result = get();
                    lastZip = result.zip();
                    openFolder.setEnabled(Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN));
                    output.append("\n" + String.join("\n", result.contents()) + "\n");
                    note.setText(ExportText.done(result));
                    pack();
                } catch (ExecutionException e) {
                    String message = e.getCause() == null ? e.toString() : e.getCause().getMessage();
                    output.append("\n" + message + "\n");
                    note.setText(message);
                    pack();
                    if (e.getCause() instanceof ExportException problem && !problem.problems().isEmpty()) {
                        dispose();
                        onProblems.accept(problem);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void openFolder() {
        if (lastZip == null) {
            return;
        }
        try {
            Desktop.getDesktop().open(lastZip.toAbsolutePath().getParent().toFile());
        } catch (IOException | RuntimeException e) {
            JOptionPane.showMessageDialog(this, "The folder couldn't be opened: " + e.getMessage(), ExportText.TITLE,
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}

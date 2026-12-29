package com.dframework.swing.plugin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.io.IOException;
import java.io.Serial;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

import com.dframework.core.export.AppDeckExporter;
import com.dframework.core.export.ExportException;
import com.dframework.core.export.ExportKind;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.OpenFolder;
import com.dframework.core.export.OwnExport;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.OwnSite;
import com.dframework.core.export.Toolkit;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.util.WrappedText;

/**
 * Exports an App Deck that's a program of its own, from that program: one of three kinds, where to save it, and one Export
 * button, then how it's getting on. The work is {@link OwnExport}'s, off the screen's thread.
 */
public final class DOwnExportDialog extends JDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient OwnExport export;
    private final transient Map<ExportKind, JRadioButton> kinds = new EnumMap<>(ExportKind.class);
    private final JTextField place = new JTextField(44);
    private final JButton browse = new JButton(ExportText.BROWSE);
    private final WrappedText note = new WrappedText("");
    private final JProgressBar busy = new JProgressBar();
    private final JTextArea output = new JTextArea(8, 60);
    private final JButton start = new JButton(ExportText.START);
    private final JButton openFolder = new JButton(ExportText.OPEN_FOLDER);
    private final JButton close = new JButton("Close");
    /** The name last suggested, to change with the kind unless another was typed. */
    private String suggested = "";
    private transient Path lastZip;

    /** @param folder where to offer to save it */
    DOwnExportDialog(Window owner, OwnExport export, Path folder) {
        super(owner, export.title(), ModalityType.DOCUMENT_MODAL);
        this.export = export;

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        form.add(left(new WrappedText(export.intro())));
        form.add(heading(ExportText.KIND));
        ButtonGroup group = new ButtonGroup();
        for (ExportKind kind : OwnExport.KINDS) {
            JRadioButton button = new JRadioButton(kind.label());
            group.add(button);
            kinds.put(kind, button);
            button.addActionListener(e -> refresh());
            form.add(left(button));
            Optional<String> why = export.cannot(kind);
            button.setEnabled(why.isEmpty());
            WrappedText about = new WrappedText(export.sentence(kind) + why.map(reason -> "\nNot here: " + reason).orElse(""));
            button.getAccessibleContext().setAccessibleDescription(about.getText());
            about.setBorder(BorderFactory.createEmptyBorder(0, 24, 6, 0));
            form.add(left(about));
        }
        form.add(heading(ExportText.WHERE));
        JPanel where = new JPanel(new BorderLayout(6, 0));
        place.getAccessibleContext().setAccessibleName(ExportText.WHERE);
        place.setText(folder.resolve(suggested).toString());
        where.add(place, BorderLayout.CENTER);
        where.add(browse, BorderLayout.EAST);
        form.add(left(where));
        form.add(Box.createVerticalStrut(8));
        form.add(left(note));
        form.add(left(busy));
        busy.setVisible(false);

        output.setEditable(false);
        output.setFont(new Font(Font.MONOSPACED, Font.PLAIN, output.getFont().getSize()));
        JScrollPane scroller = new JScrollPane(output);
        scroller.setBorder(BorderFactory.createTitledBorder(ExportText.PROGRESS));
        JPanel middle = new JPanel(new BorderLayout());
        middle.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        middle.add(scroller);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(openFolder);
        buttons.add(start);
        buttons.add(close);
        openFolder.setEnabled(false);
        browse.addActionListener(e -> browse());
        start.addActionListener(e -> start());
        openFolder.addActionListener(e -> openFolder());
        close.addActionListener(e -> dispose());

        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(form, BorderLayout.NORTH);
        root.add(middle, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(start);
        getRootPane().registerKeyboardAction(e -> leave(), javax.swing.KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                leave();
            }
        });
        export.first().ifPresent(kind -> kinds.get(kind).setSelected(true));
        refresh();
        root.setPreferredSize(new Dimension(680, 600));
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * The export of an App Deck that's this program.
     *
     * @param main its main class
     * @param deck the App Deck it's showing
     */
    public static OwnExport of(OwnProgram program, Class<?> main, AppletConfig deck) {
        return OwnExport.onDesktop(program, Toolkit.SWING, deck, DPluginHost.discover(), OwnSite.find(program, OwnSite.usualStarts(main)));
    }

    /** Puts it on the File menu. */
    public static void addToMenu(DApplet applet, OwnExport export) {
        applet.addFileCommand(export.title() + "…", null, () -> open(applet.frame(), export));
    }

    /** Puts it in a group of the Outlook bar. It opens over the screen, which stays. */
    public static void addToBar(DApplet applet, String group, OwnExport export) {
        applet.addBarCommand(group, export.title(), OwnExport.ICON, () -> open(applet.frame(), export));
    }

    /** Opens it over {@code owner}, which waits for it. */
    public static void open(Window owner, OwnExport export) {
        new DOwnExportDialog(owner, export, Path.of(System.getProperty("user.home"))).setVisible(true);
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

    private Optional<ExportKind> kind() {
        return kinds.entrySet().stream().filter(each -> each.getValue().isSelected()).map(Map.Entry::getKey).findFirst();
    }

    /** Suggests a name for the kind chosen, and says what's worth knowing about it. */
    private void refresh() {
        Optional<ExportKind> kind = kind();
        start.setEnabled(kind.isPresent());
        kind.ifPresent(chosen -> {
            String name = export.fileName(chosen);
            if (place.getText().endsWith(suggested)) {
                place.setText(place.getText().substring(0, place.getText().length() - suggested.length())
                        + (suggested.isEmpty() && !place.getText().endsWith(java.io.File.separator) ? java.io.File.separator : "") + name);
                suggested = name;
            }
            note.setText(export.warning(chosen).orElse(""));
        });
    }

    private void browse() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Zip files (.zip)", "zip"));
        chooser.setSelectedFile(new java.io.File(place.getText()));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            place.setText(chooser.getSelectedFile().getPath());
        }
    }

    private void start() {
        Path zip;
        try {
            zip = OwnExport.place(place.getText());
        } catch (ExportException e) {
            note.setText(e.getMessage());
            return;
        }
        place.setText(zip.toString());
        boolean there = Files.exists(zip);
        if (there && JOptionPane.showConfirmDialog(this, ExportText.replace(zip.getFileName().toString()), export.title(),
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        run(kind().orElseThrow(), zip, there);
    }

    private void working(boolean on) {
        busy.setIndeterminate(on);
        busy.setVisible(on);
        kinds.forEach((kind, button) -> button.setEnabled(!on && export.cannot(kind).isEmpty()));
        for (JComponent each : List.of(place, browse, start, close)) {
            each.setEnabled(!on);
        }
    }

    private void run(ExportKind kind, Path zip, boolean replace) {
        output.setText("");
        openFolder.setEnabled(false);
        note.setText(ExportText.WORKING);
        working(true);
        new SwingWorker<AppDeckExporter.Result, String>() {
            @Override
            protected AppDeckExporter.Result doInBackground() throws ExportException {
                return export.export(kind, zip, replace, this::publish);
            }

            @Override
            protected void process(List<String> lines) {
                lines.forEach(line -> output.append(line + "\n"));
                output.setCaretPosition(output.getDocument().getLength());
            }

            @Override
            protected void done() {
                working(false);
                try {
                    AppDeckExporter.Result result = get();
                    lastZip = result.zip();
                    openFolder.setEnabled(true);
                    note.setText(ExportText.done(result));
                } catch (ExecutionException e) {
                    String message = e.getCause().getMessage() == null ? e.getCause().toString() : e.getCause().getMessage();
                    output.append("\n" + message + "\n");
                    note.setText(message);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void openFolder() {
        try {
            OpenFolder.open(lastZip.toAbsolutePath().getParent());
        } catch (IOException e) {
            note.setText("The folder couldn't be opened: " + e.getMessage());
        }
    }

    /** Not while it's working: the export would carry on unseen. */
    private void leave() {
        if (close.isEnabled()) {
            dispose();
        }
    }
}

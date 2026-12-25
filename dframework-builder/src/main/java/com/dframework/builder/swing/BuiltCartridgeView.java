package com.dframework.builder.swing;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.IOException;
import java.io.Serial;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.DesignCheck;
import com.dframework.builder.DesignException;
import com.dframework.builder.DesignFile;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.plugin.PluginContext;

/**
 * A built Cartridge's page on the Outlook bar. Each time it's shown it looks at its file, and if the file has been
 * saved again since, it shows what's there now. One that isn't finished says what's left, with a way into the
 * builder, instead of running.
 */
final class BuiltCartridgeView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient Path file;
    private final transient PluginContext context;
    private final transient CartridgeEngine engine;
    /** When the file was last read; {@code null} if it couldn't be. */
    private transient FileTime read;
    /** What's running, or {@code null} when a message is shown instead. */
    private transient CartridgeView running;

    BuiltCartridgeView(Path file, CartridgeDesign design, PluginContext context, Path sampleFile) {
        super(new BorderLayout());
        this.file = file;
        this.context = context;
        this.engine = new CartridgeEngine(context, sampleFile, System::getenv);
        this.read = modified();
        show(design);
    }

    /** Shows the file as it is now, if it's been saved again since it was read and nothing is running. */
    void reloadIfChanged() {
        FileTime now = modified();
        if (now != null && now.equals(read) || running != null && running.isRunning()) {
            return;
        }
        read = now;
        if (now == null) {
            message("The file this Cartridge was made from isn't there any more: " + file + ".", false);
            return;
        }
        try {
            show(DesignFile.read(file));
        } catch (DesignException e) {
            message("This Cartridge's file can't be read: " + e.getMessage(), true);
        }
    }

    /** Opens the design in Cartridge Builder. */
    void edit() {
        if (!context.open(BuilderInfo.ID, Map.of(CartridgeBuilderPlugin.OPEN_FILE, file.toString()))) {
            DToast.warning(this, "Cartridge Builder isn't on, so this can't be opened there. Turn it on in the "
                    + "Plugin Manager.");
        }
    }

    /** What's on screen, for tests: the running page, or {@code null} if a message is shown. */
    CartridgeView running() {
        return running;
    }

    private void show(CartridgeDesign design) {
        List<String> problems = DesignCheck.problems(design);
        if (!problems.isEmpty()) {
            message(design.name() + " isn't finished yet:\n\n• " + String.join("\n• ", problems), true);
            return;
        }
        stop();
        running = new CartridgeView(design, engine, context);
        add(running, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private void message(String text, boolean editable) {
        stop();
        JTextArea words = new JTextArea(text);
        words.setEditable(false);
        words.setLineWrap(true);
        words.setWrapStyleWord(true);
        words.setOpaque(false);
        words.setFont(new JLabel().getFont());
        JPanel page = new JPanel(new BorderLayout(0, 12));
        page.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        page.add(words, BorderLayout.NORTH);
        if (editable) {
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            JButton edit = new JButton("Edit in Cartridge Builder");
            edit.addActionListener(e -> edit());
            buttons.add(edit);
            page.add(buttons, BorderLayout.CENTER);
        }
        add(page, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private void stop() {
        if (running != null) {
            running.dispose();
            running = null;
        }
        removeAll();
    }

    private FileTime modified() {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException gone) {
            return null;
        }
    }

    void dispose() {
        stop();
        engine.close();
    }
}

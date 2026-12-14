package com.dframework.os.swing;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.Serial;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.dframework.os.OperationMenu;
import com.dframework.os.OsInfo;
import com.dframework.os.OsSettings;
import com.dframework.os.OsSettings.Setting;
import com.dframework.os.Safety;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.util.WrappedText;

/** The Settings tab. A change is saved as it's typed, once it's allowed. */
final class SettingsPane extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient OsSettings settings;
    private final transient Runnable safetyChanged;
    private boolean showing;
    private final transient Map<Setting, DTextField> fields = new EnumMap<>(Setting.class);

    private final JComboBox<Safety.Level> level = new JComboBox<>(Safety.Level.values());
    private final DTextField never = new DTextField("", 18);

    /**
     * @param menu          the operations, to say if a name on the Never run list isn't one of them
     * @param safetyChanged called when what's allowed may have changed
     */
    SettingsPane(OsSettings settings, Path folder, Supplier<OperationMenu> menu, Runnable safetyChanged) {
        super(new BorderLayout());
        this.settings = settings;
        this.safetyChanged = safetyChanged;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        JPanel form = new JPanel(new GridBagLayout());
        int row = 0;
        for (Setting setting : Setting.values()) {
            DTextField field = new DTextField(String.valueOf(settings.get(setting)), 7);
            field.setValidator(setting.rule().validator());
            field.getDocument().addDocumentListener(onChange(() -> settings.set(setting, field.getText())));
            field.setEnabled(!settings.isFixed(setting));
            fields.put(setting, field);
            JLabel label = new JLabel(setting.label());
            label.setLabelFor(field);
            place(form, label, 0, row, 1);
            place(form, field, 1, row, 1);
            place(form, new WrappedText(explain(setting.plain(), settings.isFixed(setting))), 2, row++, 1);
        }
        level.setSelectedItem(settings.level());
        level.addActionListener(e -> whenTyped(() -> {
            settings.setLevel((Safety.Level) level.getSelectedItem());
            safetyChanged.run();
        }));
        level.setEnabled(!settings.isLevelFixed());
        JLabel levelLabel = new JLabel(OsSettings.LEVEL_LABEL);
        levelLabel.setLabelFor(level);
        place(form, levelLabel, 0, row, 1);
        place(form, level, 1, row, 1);
        place(form, new WrappedText(explain(OsSettings.LEVEL_PLAIN, settings.isLevelFixed())), 2, row++, 1);

        never.setText(settings.neverText());
        never.setValidator(text -> OsSettings.unknown(text, menu.get()));
        never.getDocument().addDocumentListener(onChange(() -> {
            settings.setNever(never.getText());
            safetyChanged.run();
        }));
        never.setEnabled(!settings.isNeverFixed());
        JLabel neverLabel = new JLabel(OsSettings.NEVER_LABEL);
        neverLabel.setLabelFor(never);
        place(form, neverLabel, 0, row, 1);
        place(form, never, 1, row, 1);
        place(form, new WrappedText(explain(OsSettings.NEVER_PLAIN, settings.isNeverFixed())), 2, row++, 1);

        JButton reset = new JButton("Back to defaults");
        reset.setToolTipText(OsSettings.RESET_HINT);
        reset.addActionListener(e -> reset());
        place(form, reset, 0, row++, 2);
        place(form, new WrappedText(OsSettings.SAFETY), 0, row++, 3);
        place(form, new WrappedText("Your own operations go in " + OsInfo.operationsFolder(folder) + "\nThe history is in "
                + OsInfo.historyFile(folder)), 0, row, 3);
        add(form, BorderLayout.NORTH);
    }

    /** Says when the application's file keeps a setting as it is: a grey control doesn't explain itself. */
    private static String explain(String plain, boolean fixed) {
        return fixed ? plain + " " + OsSettings.FIXED : plain;
    }

    /** Does it only if the change was someone's, rather than {@link #showCurrent}'s. */
    private void whenTyped(Runnable change) {
        if (!showing) {
            change.run();
        }
    }

    private DocumentListener onChange(Runnable change) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                whenTyped(change);
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                whenTyped(change);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                whenTyped(change);
            }
        };
    }

    private static void place(JPanel form, JComponent item, int x, int y, int width) {
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = x;
        at.gridy = y;
        at.gridwidth = width;
        at.anchor = GridBagConstraints.WEST;
        at.insets = new Insets(width == 1 ? 3 : 12, 0, 3, 12);
        if (item instanceof WrappedText) {
            at.weightx = 1;
            at.fill = GridBagConstraints.HORIZONTAL;
        }
        form.add(item, at);
    }

    void reset() {
        settings.reset();
        showCurrent();
    }

    /** Shows the settings as they are now, after they've been changed elsewhere. */
    void showCurrent() {
        showing = true;   // so that showing a starting value doesn't save it, as if it had been chosen
        try {
            level.setSelectedItem(settings.level());
            fields.forEach((setting, field) -> field.setText(String.valueOf(settings.get(setting))));
            never.setText(settings.neverText());
        } finally {
            showing = false;
        }
        safetyChanged.run();
    }

    /** For tests. */
    JComboBox<Safety.Level> level() {
        return level;
    }

    /** For tests. */
    DTextField never() {
        return never;
    }

    /** For tests. */
    DTextField field(Setting setting) {
        return fields.get(setting);
    }
}

package com.dframework.os.swing;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.Serial;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.dframework.os.OsInfo;
import com.dframework.os.OsSettings;
import com.dframework.os.OsSettings.Setting;
import com.dframework.swing.field.DTextField;

/** The Settings tab. A change is saved as it's typed, once it's allowed. */
final class SettingsPane extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient OsSettings settings;
    private final transient Map<Setting, DTextField> fields = new EnumMap<>(Setting.class);

    SettingsPane(OsSettings settings, Path folder) {
        super(new BorderLayout());
        this.settings = settings;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        JPanel form = new JPanel(new GridBagLayout());
        int row = 0;
        for (Setting setting : Setting.values()) {
            DTextField field = new DTextField(String.valueOf(settings.get(setting)), 7);
            field.setValidator(setting.rule().validator());
            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    settings.set(setting, field.getText());
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    settings.set(setting, field.getText());
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    settings.set(setting, field.getText());
                }
            });
            fields.put(setting, field);
            JLabel label = new JLabel(setting.label());
            label.setLabelFor(field);
            place(form, label, 0, row, 1);
            place(form, field, 1, row, 1);
            place(form, new WrappedText(setting.plain()), 2, row++, 1);
        }
        JButton reset = new JButton("Back to defaults");
        reset.addActionListener(e -> reset());
        place(form, reset, 0, row++, 2);
        place(form, new WrappedText(OsSettings.SAFETY), 0, row++, 3);
        place(form, new WrappedText("Your own operations go in " + OsInfo.operationsFolder(folder) + "\nThe history is in "
                + OsInfo.historyFile(folder)), 0, row, 3);
        add(form, BorderLayout.NORTH);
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
        fields.forEach((setting, field) -> field.setText(String.valueOf(setting.byDefault())));
    }

    /** For tests. */
    DTextField field(Setting setting) {
        return fields.get(setting);
    }
}

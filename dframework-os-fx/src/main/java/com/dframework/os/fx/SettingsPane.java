package com.dframework.os.fx;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import com.dframework.fx.field.DTextField;
import com.dframework.os.OperationMenu;
import com.dframework.os.OsInfo;
import com.dframework.os.OsSettings;
import com.dframework.os.OsSettings.Setting;
import com.dframework.os.Safety;

/** The Settings tab for JavaFX. A change is saved as it's typed, once it's allowed. */
final class SettingsPane extends ScrollPane {

    private final OsSettings settings;
    private final Runnable safetyChanged;
    private boolean showing;
    private final Map<Setting, DTextField> fields = new EnumMap<>(Setting.class);

    private final ComboBox<Safety.Level> level = new ComboBox<>(FXCollections.observableArrayList(Safety.Level.values()));
    private final DTextField never = new DTextField();

    /**
     * @param menu          the operations, to say if a name on the Never run list isn't one of them
     * @param safetyChanged called when what's allowed may have changed
     */
    SettingsPane(OsSettings settings, Path folder, Supplier<OperationMenu> menu, Runnable safetyChanged) {
        this.settings = settings;
        this.safetyChanged = safetyChanged;
        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(8);
        form.setPadding(new Insets(12));
        int row = 0;
        for (Setting setting : Setting.values()) {
            DTextField field = new DTextField(String.valueOf(settings.get(setting)));
            field.setMinWidth(90);
            field.setMaxWidth(90);
            field.setValidator(setting.rule().validator());
            field.textProperty().addListener((o, was, now) -> whenTyped(() -> settings.set(setting, now)));
            field.setDisable(settings.isFixed(setting));
            fields.put(setting, field);
            Label label = new Label(setting.label());
            label.setMinWidth(Region.USE_PREF_SIZE);
            label.setLabelFor(field);
            Label plain = wrapped(explain(setting.plain(), settings.isFixed(setting)));
            GridPane.setHgrow(plain, Priority.ALWAYS);
            form.addRow(row++, label, field, plain);
        }
        level.setValue(settings.level());
        level.setMinWidth(Region.USE_PREF_SIZE);
        level.valueProperty().addListener((o, was, now) -> whenTyped(() -> {
            settings.setLevel(now);
            safetyChanged.run();
        }));
        level.setDisable(settings.isLevelFixed());
        Label levelLabel = new Label(OsSettings.LEVEL_LABEL);
        levelLabel.setLabelFor(level);
        form.addRow(row++, levelLabel, level, wrapped(explain(OsSettings.LEVEL_PLAIN, settings.isLevelFixed())));

        never.setText(settings.neverText());
        never.setValidator(text -> OsSettings.unknown(text, menu.get()));
        never.textProperty().addListener((o, was, now) -> whenTyped(() -> {
            settings.setNever(now);
            safetyChanged.run();
        }));
        never.setDisable(settings.isNeverFixed());
        Label neverLabel = new Label(OsSettings.NEVER_LABEL);
        neverLabel.setLabelFor(never);
        form.addRow(row++, neverLabel, never, wrapped(explain(OsSettings.NEVER_PLAIN, settings.isNeverFixed())));

        Button reset = new Button("Back to defaults");
        reset.setTooltip(new Tooltip(OsSettings.RESET_HINT));
        reset.setOnAction(e -> reset());
        form.add(reset, 0, row++, 2, 1);
        form.add(wrapped(OsSettings.SAFETY), 0, row++, 3, 1);
        form.add(wrapped("Your own operations go in " + OsInfo.operationsFolder(folder) + "\nThe history is in "
                + OsInfo.historyFile(folder)), 0, row, 3, 1);
        setContent(form);
        setFitToWidth(true);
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

    private static Label wrapped(String words) {
        Label label = new Label(words);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    void reset() {
        settings.reset();
        showCurrent();
    }

    /** Shows the settings as they are now, after they've been changed elsewhere. */
    void showCurrent() {
        showing = true;   // so that showing a starting value doesn't save it, as if it had been chosen
        try {
            level.setValue(settings.level());
            fields.forEach((setting, field) -> field.setText(String.valueOf(settings.get(setting))));
            never.setText(settings.neverText());
        } finally {
            showing = false;
        }
        safetyChanged.run();
    }

    /** For tests. */
    ComboBox<Safety.Level> level() {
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

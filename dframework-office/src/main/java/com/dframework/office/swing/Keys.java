package com.dframework.office.swing;

import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.util.Locale;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/** Keys, from how the shared commands name them. */
final class Keys {

    private Keys() {
    }

    /** Ctrl, or Cmd on a Mac. */
    static int shortcut() {
        try {
            return Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        } catch (java.awt.HeadlessException e) {
            return InputEvent.CTRL_DOWN_MASK;
        }
    }

    /** Such as Shortcut+Shift+S. */
    static KeyStroke of(String keys) {
        String shortcut = shortcut() == InputEvent.META_DOWN_MASK ? "meta" : "ctrl";
        String[] parts = keys.split("\\+");
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < parts.length - 1; i++) {
            all.append(parts[i].equals("Shortcut") ? shortcut : parts[i].toLowerCase(Locale.ROOT)).append(' ');
        }
        KeyStroke stroke = KeyStroke.getKeyStroke(all.append(parts[parts.length - 1].toUpperCase(Locale.ROOT)).toString());
        if (stroke == null) {
            throw new IllegalArgumentException(keys);
        }
        return stroke;
    }

    static void bind(JComponent on, int when, KeyStroke keys, Runnable run) {
        on.getInputMap(when).put(keys, keys.toString());
        on.getActionMap().put(keys.toString(), new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                run.run();
            }
        });
    }
}

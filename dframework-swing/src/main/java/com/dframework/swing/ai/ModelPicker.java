package com.dframework.swing.ai;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.io.Serial;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.dframework.core.ai.AiModel;
import com.dframework.core.ai.AiModelChoice;
import com.dframework.core.ai.AiModelList;
import com.dframework.swing.field.DTextField;

/**
 * The Model row of an explain pane, for an assistant that offers a choice of
 * models: a dropdown of them, and a box beside it that narrows the dropdown to
 * the models whose id or name has every word typed. The current choice always
 * stays first, so narrowing never changes it; picking from the dropdown does.
 */
final class ModelPicker extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient AiModelChoice choice;
    private final DefaultComboBoxModel<AiModel> shown = new DefaultComboBoxModel<>();
    private final JComboBox<AiModel> box = new JComboBox<>(shown);
    private final DTextField filter = new DTextField(12);
    private final JLabel note = new JLabel();
    private transient List<AiModel> models = List.of();
    private boolean adjusting;

    ModelPicker(AiModelChoice choice, Runnable onChosen) {
        super(new BorderLayout(0, 2));
        this.choice = choice;

        box.setName("model");
        box.getAccessibleContext().setAccessibleName("Model");
        box.setToolTipText("Which model answers");
        // Arrowing through the open list doesn't choose; Enter or a click does.
        box.putClientProperty("JComboBox.isTableCellEditor", Boolean.TRUE);
        box.setRenderer(new DefaultListCellRenderer() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                    boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                if (value instanceof AiModel model) {
                    setText(model.id());
                    setToolTipText(model.name());
                }
                return this;
            }
        });
        box.setPrototypeDisplayValue(new AiModel("anthropic/claude-sonnet-5.6-preview", null));
        box.setMaximumRowCount(16);
        box.addActionListener(e -> {
            if (!adjusting && box.getSelectedItem() instanceof AiModel picked && !picked.id().equals(choice.chosen())) {
                choice.choose(picked.id());
                clearFilter();
                onChosen.run();
            }
        });

        filter.setName("modelFilter");
        filter.getAccessibleContext().setAccessibleName("Narrow the model list");
        filter.putClientProperty("JTextField.placeholderText", "Type to narrow");
        filter.setToolTipText("Type part of a model's name, e.g. \"opus\" or \"gemini\"");
        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                narrowed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                narrowed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                narrowed();
            }
        });
        // Enter or Down in the box moves to the narrowed list.
        for (int key : new int[] {KeyEvent.VK_ENTER, KeyEvent.VK_DOWN}) {
            filter.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key, 0), "openModels");
        }
        filter.getActionMap().put("openModels", new javax.swing.AbstractAction() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                box.requestFocusInWindow();
                if (box.isShowing()) {
                    box.showPopup();
                }
            }
        });

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JLabel label = new JLabel("Model:");
        label.setLabelFor(box);
        label.setDisplayedMnemonic('M');
        row.add(label);
        row.add(box);
        row.add(filter);
        add(row, BorderLayout.NORTH);

        note.setName("modelNote");
        note.setEnabled(false);
        note.setVisible(false);
        add(note, BorderLayout.SOUTH);

        refill();
        load();
    }

    /** Loads the list off the event thread; until then the dropdown holds only the current choice. */
    private void load() {
        new SwingWorker<AiModelList, Void>() {
            @Override
            protected AiModelList doInBackground() {
                return choice.load();
            }

            @Override
            protected void done() {
                try {
                    loaded(get());
                } catch (ExecutionException e) {
                    loaded(new AiModelList(List.of(), java.util.Optional.of("The model list couldn't be loaded.")));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void loaded(AiModelList list) {
        models = list.models();
        note.setText(list.problem().orElse(""));
        note.setVisible(list.problem().isPresent());
        refill();
        revalidate();
    }

    private void narrowed() {
        refill();
        if (filter.isFocusOwner() && box.isShowing() && !filter.getText().isBlank()) {
            // Reopened, so the list is sized to what is left in it.
            box.hidePopup();
            box.showPopup();
        }
    }

    /** Shows the models that match the box, the current choice first and selected. */
    private void refill() {
        adjusting = true;
        try {
            shown.removeAllElements();
            shown.addAll(AiModel.narrow(models, filter.getText(), choice.chosen()));
            if (shown.getSize() > 0) {
                box.setSelectedIndex(0);
            }
        } finally {
            adjusting = false;
        }
    }

    private void clearFilter() {
        filter.setText("");
        refill();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        box.setEnabled(enabled);
        filter.setEnabled(enabled);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    // For tests.

    JComboBox<AiModel> box() {
        return box;
    }

    DTextField filter() {
        return filter;
    }

    String noteText() {
        return note.isVisible() ? note.getText() : "";
    }
}

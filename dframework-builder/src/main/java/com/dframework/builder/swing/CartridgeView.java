package com.dframework.builder.swing;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.Serial;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.Connector;
import com.dframework.builder.ConnectorKind;
import com.dframework.builder.DesignCheck;
import com.dframework.builder.Template;
import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;

/**
 * A built Cartridge, working: its widgets from top to bottom, its buttons running its connectors on a background
 * thread and showing what comes back. Cartridge Builder's Try it tab shows one.
 */
final class CartridgeView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient CartridgeDesign design;
    private final transient CartridgeEngine engine;
    private final transient PluginContext context;
    private final transient Map<String, JComponent> controls = new LinkedHashMap<>();
    private final transient List<DCommandPane> hoods = new ArrayList<>();
    private final transient List<JButton> buttons = new ArrayList<>();
    private final JLabel status = new JLabel(" ");
    private transient SwingWorker<CartridgeEngine.Result, Void> running;

    CartridgeView(CartridgeDesign design, CartridgeEngine engine, PluginContext context) {
        super(new BorderLayout(0, 6));
        this.design = design;
        this.engine = engine;
        this.context = context;
        setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));

        JPanel page = new JPanel(new GridBagLayout());
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = 0;
        at.gridy = 0;
        at.weightx = 1;
        at.fill = GridBagConstraints.HORIZONTAL;
        at.anchor = GridBagConstraints.NORTHWEST;
        at.insets = new Insets(0, 0, 8, 0);
        int labelWidth = Parts.labelWidth(design.widgets());
        boolean grows = false;
        JPanel buttonRow = null;
        DCollapsiblePane hoodPane = null;
        for (Widget w : design.widgets()) {
            Parts.Part part = Parts.build(w, labelWidth, this::hood);
            controls.put(w.id(), part.control());
            if (w.kind() == WidgetKind.UNDER_THE_HOOD) {
                // As in every Cartridge: below the page, in a split that can be dragged.
                hoodPane = hoodPane == null ? (DCollapsiblePane) part.control() : hoodPane;
                continue;
            }
            if (w.kind() == WidgetKind.BUTTON) {
                JButton b = (JButton) part.control();
                b.addActionListener(e -> press(w));
                buttons.add(b);
                if (buttonRow == null) {
                    buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                    buttonRow.setOpaque(false);
                    at.weighty = 0;
                    at.fill = GridBagConstraints.HORIZONTAL;
                    page.add(buttonRow, at);
                    at.gridy++;
                } else {
                    buttonRow.add(Box.createHorizontalStrut(8));
                }
                buttonRow.add(b);
                continue;
            }
            buttonRow = null;
            at.weighty = w.kind().grows() ? 1 : 0;
            at.fill = w.kind().grows() ? GridBagConstraints.BOTH : GridBagConstraints.HORIZONTAL;
            grows |= w.kind().grows();
            page.add(part.row(), at);
            at.gridy++;
        }
        if (!grows) {
            at.weighty = 1;
            page.add(Box.createVerticalGlue(), at);
        }
        if (design.widgets().isEmpty()) {
            JLabel empty = new JLabel("Nothing on the page yet. Drag widgets onto it on the Design tab.");
            empty.setEnabled(false);
            add(empty, BorderLayout.NORTH);
        }
        add(hoodPane == null ? page : DCollapsiblePane.splitBelow(page, hoodPane), BorderLayout.CENTER);
        status.setEnabled(false);
        add(status, BorderLayout.SOUTH);
    }

    /** What's in each widget that has a value, by its name: a field's text, a choice, a switch's true or false. */
    String valueOf(String widgetId) {
        JComponent c = controls.get(widgetId);
        return switch (c) {
            case DToggleSwitch s -> Boolean.toString(s.isSelected());
            case DTextField f -> f.getText();
            case JComboBox<?> box -> box.getSelectedItem() == null ? "" : box.getSelectedItem().toString();
            case null, default -> "";
        };
    }

    /** The component for a widget, by its name: what holds its value or shows what comes back. */
    Optional<JComponent> control(String widgetId) {
        return Optional.ofNullable(controls.get(widgetId));
    }

    /** The line under the page, saying how the last run went. */
    String status() {
        return status.getText();
    }

    /** Whether a connector is running. */
    boolean isRunning() {
        return running != null && !running.isDone();
    }

    void dispose() {
        if (running != null) {
            engine.stop();
            running.cancel(true);
        }
        hoods.forEach(DCommandPane::dispose);
    }

    private JComponent hood() {
        if (!hoods.isEmpty()) {
            return new JLabel();   // one is enough; DesignCheck says so
        }
        DCommandPane pane = new DCommandPane(context.auditLog(), context.plugin().id(), BuilderInfo.RUN_ACTIONS);
        pane.setCaption("This is what the last button ran:");
        hoods.add(pane);
        return new DCollapsiblePane("Under the hood", pane, false);
    }

    private void press(Widget button) {
        switch (button.value("action")) {
            case "run" -> run(button);
            case "message" -> DToast.info(this, button.value("message"));
            case "clear" -> clear();
            case "open" -> {
                String id = button.value("cartridge").strip();
                if (!context.open(id, Map.of()) && !(id.matches(DesignCheck.ID_PATTERN)
                        && context.open(BuilderInfo.builtId(id), Map.of()))) {
                    DToast.warning(this, "There's no Cartridge called " + id + " here to open.");
                }
            }
            default -> DToast.warning(this, "This button doesn't do anything yet.");
        }
    }

    private void run(Widget button) {
        Optional<Connector> found = design.connector(button.value("connector"));
        JComponent target = controls.get(button.value("show"));
        if (found.isEmpty() || !(target instanceof DTable || target instanceof JTextArea)) {
            DToast.warning(this, "This button isn't finished: it needs a connector to run and a table or output "
                    + "to show what comes back. The Design tab says what's missing.");
            return;
        }
        Connector connector = found.get();
        for (String name : names(connector)) {
            if (controls.get(name) instanceof DTextField f && !f.validateInput()) {
                f.requestFocusInWindow();
                DToast.warning(this, f.getValidationMessage().orElse("Check what's typed here."));
                return;
            }
        }
        Function<String, String> values = this::valueOf;
        hoods.forEach(h -> h.setCommand(engine.preview(connector, values)));
        buttons.forEach(b -> b.setEnabled(false));
        status.setText("Running " + connector.id() + "…");
        running = new SwingWorker<>() {
            @Override
            protected CartridgeEngine.Result doInBackground() throws Exception {
                return engine.run(connector, values);
            }

            @Override
            protected void done() {
                buttons.forEach(b -> b.setEnabled(true));
                if (isCancelled()) {
                    return;
                }
                try {
                    show(get(), target);
                } catch (ExecutionException e) {
                    String message = e.getCause() == null ? e.getMessage() : e.getCause().getMessage();
                    status.setText(message);
                    DToast.error(CartridgeView.this, message);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        running.execute();
    }

    private void show(CartridgeEngine.Result r, JComponent target) {
        hoods.forEach(h -> h.setCommand(r.shown()));
        String summary = r.summary();
        if (target instanceof DTable table) {
            DefaultTableModel model = new DefaultTableModel(r.columns().toArray(), 0) {
                @Serial
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            r.rows().forEach(row -> model.addRow(row.toArray()));
            table.setModel(model);
            table.packColumns(320);
            if (!r.hasRows()) {
                table.setEmptyText("What came back isn't rows, so there's nothing to show here. An output shows "
                        + "it as text.");
            }
        } else if (target instanceof JTextArea text) {
            text.setText(r.text());
            text.setCaretPosition(0);
        }
        status.setText(summary);
    }

    private void clear() {
        for (Widget w : design.widgets()) {
            switch (controls.get(w.id())) {
                case DTextField f -> {
                    f.setText(w.value("value"));
                    f.resetValidation();
                }
                case JComboBox<?> box when box.getItemCount() > 0 -> box.setSelectedIndex(0);
                case DToggleSwitch s -> s.setSelected(w.isOn("on"));
                case DTable t -> {
                    t.setModel(new DefaultTableModel());
                    t.setEmptyText(Parts.TABLE_EMPTY);
                }
                case JTextArea text when w.kind() == WidgetKind.OUTPUT -> text.setText("");
                case null, default -> {
                    // nothing to clear
                }
            }
        }
        status.setText(" ");
    }

    private static Set<String> names(Connector c) {
        Set<String> out = new LinkedHashSet<>();
        if (c.kind() == ConnectorKind.SQL) {
            out.addAll(Template.names(c.value("sql")));
        } else {
            out.addAll(Template.names(c.value("address")));
            out.addAll(Template.names(c.value("headers")));
            out.addAll(Template.names(c.value("body")));
        }
        return out;
    }
}

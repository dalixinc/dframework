package com.dframework.relativity.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.dframework.relativity.Relativity;
import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

/**
 * A tutorial's How it works window: for Special Relativity, how it works, its equations and the Lorentz factor,
 * ending with the equations at the speed chosen. It doesn't block the screen behind it, so the speed can change
 * while it's open, and its last section follows. Escape Velocity uses it too.
 */
public final class BackgroundWindow extends JDialog {

    private static final long serialVersionUID = 1L;

    private final JEditorPane text = new JEditorPane();

    /** Special Relativity's. */
    BackgroundWindow(Window owner) {
        this(owner, RelativityBackground.TITLE);
    }

    /** A window called {@code title}, over {@code owner}. */
    public BackgroundWindow(Window owner, String title) {
        super(owner, title, ModalityType.MODELESS);
        // A title bar like the window it opens from: the look and feel's own, if that window has one.
        if (owner instanceof java.awt.Frame frame && frame.isUndecorated() && owner instanceof javax.swing.RootPaneContainer
                container && container.getRootPane().getWindowDecorationStyle() != javax.swing.JRootPane.NONE) {
            setUndecorated(true);
            getRootPane().setWindowDecorationStyle(javax.swing.JRootPane.PLAIN_DIALOG);
        }
        text.setContentType("text/html");
        text.setEditable(false);
        text.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        text.setFont(UIManager.getFont("Label.font"));
        text.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        text.getAccessibleContext().setAccessibleName(title);
        JScrollPane scroll = new JScrollPane(text);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        JButton close = new JButton("Close");
        close.addActionListener(e -> setVisible(false));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(close);

        JPanel content = new JPanel(new BorderLayout());
        content.add(scroll, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        content.registerKeyboardAction(e -> setVisible(false), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setContentPane(content);
        getRootPane().setDefaultButton(close);
        setDefaultCloseOperation(HIDE_ON_CLOSE);
        // Smaller than a 1000 × 640 window, so it opens over the screen without hiding all of it.
        setSize(new Dimension(620, 520));
        setLocationRelativeTo(owner);
    }

    /** Shows the background, with its last section at {@code at}, keeping the place it was scrolled to. */
    void show(Relativity at) {
        show(RelativityBackground.sections(at));
    }

    /** Shows {@code sections}, keeping the place it was scrolled to. */
    public void show(List<Section> sections) {
        int scrolled = text.getVisibleRect().y;
        text.setText(html(sections));
        SwingUtilities.invokeLater(() -> text.scrollRectToVisible(
                new java.awt.Rectangle(0, scrolled, 1, text.getVisibleRect().height)));
    }

    /** What it says, as plain text. */
    public String text() {
        try {
            return text.getDocument().getText(0, text.getDocument().getLength());
        } catch (javax.swing.text.BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The sections as HTML, in the theme's colours and font. */
    static String html(List<Section> sections) {
        Font font = UIManager.getFont("Label.font");
        int size = font == null ? 13 : font.getSize();
        String accent = hex(UIManager.getColor("Component.accentColor"), "#3B82F6");
        StringBuilder html = new StringBuilder("<html><body>");
        for (Section section : sections) {
            html.append("<h2 style='font-size:").append(size + 4).append("pt; margin-top:12px; margin-bottom:4px'>")
                    .append(escape(section.heading())).append("</h2>");
            boolean inList = false;
            for (Part part : section.parts()) {
                boolean item = part.kind() == RelativityBackground.Kind.ITEM;
                if (item && !inList) {
                    html.append("<ul style='margin-top:2px; margin-bottom:2px'>");
                } else if (!item && inList) {
                    html.append("</ul>");
                }
                inList = item;
                switch (part.kind()) {
                    case ITEM -> html.append("<li style='margin-bottom:3px'>").append(escape(part.text())).append("</li>");
                    case EQUATION -> html.append("<p style='margin-left:24px; margin-top:6px; margin-bottom:6px; font-size:")
                            .append(size + 3).append("pt; color:").append(accent).append("'><b>")
                            .append(escape(part.text())).append("</b></p>");
                    case PARAGRAPH -> html.append("<p style='margin-top:4px; margin-bottom:4px'>")
                            .append(escape(part.text())).append("</p>");
                }
            }
            if (inList) {
                html.append("</ul>");
            }
        }
        return html.append("</body></html>").toString();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String hex(Color colour, String otherwise) {
        return colour == null ? otherwise : String.format("#%02X%02X%02X", colour.getRed(), colour.getGreen(), colour.getBlue());
    }
}

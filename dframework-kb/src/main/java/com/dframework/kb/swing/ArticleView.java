package com.dframework.kb.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Point;
import java.awt.geom.Rectangle2D;
import java.io.Serial;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;

import com.dframework.kb.Article;
import com.dframework.kb.Block;
import com.dframework.swing.util.SwingIcons;

/**
 * An article: a line about it, its contents on the left, and the article on the right. Picking a heading in the
 * contents, or a link in the article, goes to that heading. With no article, the line is all there is. The Knowledge
 * Base's entries use it, and so can an application's own help.
 */
public class ArticleView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient Article article;
    private final transient Consumer<String> elsewhere;
    private final JList<Block.Heading> contents = new JList<>();
    private final JEditorPane page = new JEditorPane();
    private final JScrollPane pageScroll = new JScrollPane(page);
    private final transient Map<String, Integer> anchorOffsets = new HashMap<>();
    private final JTextArea source = note();
    private boolean built;

    /**
     * @param article what to show, or null if there's only a note
     * @param note a line to go above it, or an empty one for none
     * @param elsewhere follows a link that isn't to a heading in this article, given as it's written. With null, such
     *     links are shown but not followed
     */
    public ArticleView(Article article, String note, Consumer<String> elsewhere) {
        super(new BorderLayout(0, 6));
        this.article = article;
        this.elsewhere = elsewhere;
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        source.setText(note);
        if (!note.isEmpty()) {
            add(source, BorderLayout.NORTH);
        }

        if (article != null) {
            contents.setListData(article.contents().toArray(Block.Heading[]::new));
            contents.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            contents.setCellRenderer(new HeadingRenderer());
            contents.getAccessibleContext().setAccessibleName("Contents");
            contents.addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting() && contents.getSelectedValue() != null) {
                    goTo(contents.getSelectedValue().anchor());
                }
            });
            JPanel left = new JPanel(new BorderLayout(0, 4));
            left.add(new JLabel("Contents"), BorderLayout.NORTH);
            left.add(new JScrollPane(contents), BorderLayout.CENTER);

            page.setEditable(false);
            page.setEditorKit(new HTMLEditorKit());
            page.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
            page.getAccessibleContext().setAccessibleName(article.title());
            page.addHyperlinkListener(e -> {
                if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED && e.getDescription() != null) {
                    if (e.getDescription().startsWith("#")) {
                        goTo(e.getDescription().substring(1));
                    } else if (elsewhere != null) {
                        elsewhere.accept(e.getDescription());
                    }
                }
            });
            pageScroll.getVerticalScrollBar().setUnitIncrement(16);

            JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, pageScroll);
            split.setResizeWeight(0.25);
            split.setDividerLocation(260);
            split.setContinuousLayout(true);
            add(split, BorderLayout.CENTER);
        }
        built = true;
        restyle();
    }

    /** Shows the article in the theme's colours; done again when the look and feel changes. */
    private void restyle() {
        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = getFont();
        }
        source.setFont(base);
        // With no article, the note is the screen's message, so it isn't greyed.
        source.setForeground(article == null ? colour("Label.foreground", Color.BLACK) : muted());
        if (article == null) {
            return;
        }
        Point at = pageScroll.getViewport().getViewPosition();
        page.setFont(base);
        Color text = colour("EditorPane.foreground", colour("Label.foreground", Color.BLACK));
        Color background = colour("EditorPane.background", Color.WHITE);
        boolean dark = SwingIcons.isDark();
        ArticleHtml.Style style = new ArticleHtml.Style(text, muted(),
                dark ? new Color(0x6CB6FF) : new Color(0x0B5CAD),
                dark ? blend(background, Color.WHITE, 0.08) : blend(background, Color.BLACK, 0.05),
                dark ? blend(background, Color.WHITE, 0.25) : blend(background, Color.BLACK, 0.2),
                Math.round(base.getSize2D()));
        page.setText(ArticleHtml.render(article, style, elsewhere != null));
        findAnchors();
        SwingUtilities.invokeLater(() -> pageScroll.getViewport().setViewPosition(at));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (built) {
            restyle();
        }
    }

    private void findAnchors() {
        anchorOffsets.clear();
        HTMLDocument doc = (HTMLDocument) page.getDocument();
        for (HTMLDocument.Iterator it = doc.getIterator(HTML.Tag.A); it.isValid(); it.next()) {
            AttributeSet attributes = it.getAttributes();
            Object name = attributes.getAttribute(HTML.Attribute.NAME);
            if (name != null) {
                anchorOffsets.putIfAbsent(name.toString(), it.getStartOffset());
            }
        }
    }

    /** Scrolls the article so the heading with this anchor is at the top. */
    public final void goTo(String anchor) {
        Integer offset = anchorOffsets.get(anchor);
        if (offset == null) {
            return;
        }
        try {
            Rectangle2D where = page.modelToView2D(offset);
            if (where == null) {
                return;
            }
            JViewport viewport = pageScroll.getViewport();
            int bottom = Math.max(0, page.getHeight() - viewport.getExtentSize().height);
            viewport.setViewPosition(new Point(0, Math.min(bottom, Math.max(0, (int) where.getY() - 4))));
        } catch (BadLocationException e) {
            // the article changed under it: nothing to scroll to
        }
    }

    /** Back to the start of the article. */
    public final void toTop() {
        if (article != null) {
            contents.clearSelection();
            pageScroll.getViewport().setViewPosition(new Point(0, 0));
        }
    }

    /** Puts the keyboard in the contents list, when there's an article. */
    public final void focusContents() {
        if (article != null) {
            contents.requestFocusInWindow();
        }
    }

    /** What it shows, if it isn't only a note. */
    public final Optional<Article> article() {
        return Optional.ofNullable(article);
    }

    // ---- for tests ---------------------------------------------------------------------------

    JList<Block.Heading> contentsList() {
        return contents;
    }

    /** The article itself, for tests. */
    public final JEditorPane page() {
        return page;
    }

    /** How far down it's scrolled, in pixels, for tests. */
    public final int scrollTop() {
        return pageScroll.getViewport().getViewPosition().y;
    }

    String sourceText() {
        return source.getText();
    }

    // ---- pieces --------------------------------------------------------------------------

    private static JTextArea note() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setFocusable(false);
        return area;
    }

    private static Color muted() {
        return colour("Label.disabledForeground", Color.GRAY);
    }

    private static Color colour(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c == null ? fallback : new Color(c.getRGB());
    }

    private static Color blend(Color from, Color to, double amount) {
        return new Color(
                (int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * amount),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * amount),
                (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * amount));
    }

    /** Sections indented under their chapters. */
    private static final class HeadingRenderer extends DefaultListCellRenderer {
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                boolean focused) {
            Component c = super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof Block.Heading h) {
                setText(h.plainText());
                setToolTipText(h.plainText());
                setBorder(BorderFactory.createEmptyBorder(2, 4 + (h.level() - 2) * 14, 2, 4));
                if (h.level() == 2) {
                    setFont(getFont().deriveFont(Font.BOLD));
                }
            }
            return c;
        }
    }
}

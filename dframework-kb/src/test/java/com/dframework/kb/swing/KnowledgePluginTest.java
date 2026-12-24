package com.dframework.kb.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.kb.Article;
import com.dframework.kb.Block;
import com.dframework.kb.KnowledgeArticle;
import com.dframework.kb.KnowledgeBaseInfo;
import com.dframework.kb.MarkdownReader;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** The Knowledge Base entries' Swing screens. */
class KnowledgePluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/kb-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    private KnowledgeView view(DPlugin plugin) throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            KnowledgeView view = (KnowledgeView) pane.getView().orElseThrow();
            view.setSize(1000, 640);
            layOut(view);
            layOut(view);   // twice: the article's height depends on the width it was given
            return view;
        });
    }

    /** Lays a screen out with no window, as a window would. */
    private static void layOut(Component c) {
        if (c instanceof Container container) {
            container.doLayout();
            for (Component child : container.getComponents()) {
                layOut(child);
            }
        }
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(work.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    @Test
    void bothEntriesAreListedUnderKnowledgeBase() {
        List<DPlugin> plugins = List.of(new ControlMKnowledgePlugin(), new JavaKnowledgePlugin(),
                new SecurityKnowledgePlugin());
        assertThat(plugins).extracting(DPlugin::name)
                .containsExactly("Control-M Knowledge", "Java Knowledge", "Security Knowledge");
        assertThat(plugins).extracting(DPlugin::category).containsOnly(KnowledgeBaseInfo.CATEGORY);
        assertThat(KnowledgeBaseInfo.CATEGORY).isEqualTo("Knowledge Base");
        assertThat(plugins).extracting(DPlugin::id)
                .containsExactly("com.dframework.kb.controlm", "com.dframework.kb.java", "com.dframework.kb.security");
        assertThat(plugins).allSatisfy(p -> {
            assertThat(p.iconUrl()).isNotNull();
            assertThat(p.description()).isNotBlank();
        });
    }

    @Test
    void javaKnowledgeOpensTheJavaArticle() throws Exception {
        KnowledgeView view = view(new JavaKnowledgePlugin());
        onEdt(() -> {
            assertThat(view.article().orElseThrow().title()).isEqualTo("Java History from Java 1.0 to Java 27 (Version 1)");
            assertThat(view.sourceText()).contains("Una").contains(KnowledgeBaseInfo.REPOSITORY);
            assertThat(view.contentsList().getModel().getSize()).isGreaterThan(40);
            String text = view.page().getDocument().getText(0, view.page().getDocument().getLength());
            assertThat(text).contains("How Java Releases Work", "Vector<String> items = new Vector<String>();",
                    "Long-Term Support");
            return null;
        });
    }

    @Test
    void pickingAHeadingGoesToIt() throws Exception {
        KnowledgeView view = view(new JavaKnowledgePlugin());
        int[] tops = onEdt(() -> {
            assertThat(view.scrollTop()).isZero();
            Block.Heading sources = view.article().orElseThrow().contents().getLast();
            assertThat(sources.plainText()).isEqualTo("10. Sources");
            int index = view.article().orElseThrow().contents().size() - 1;
            int middle = index / 2;
            view.contentsList().setSelectedIndex(middle);
            int atMiddle = view.scrollTop();
            view.contentsList().setSelectedIndex(index);
            int atEnd = view.scrollTop();
            view.toTop();
            return new int[] { atMiddle, atEnd, view.scrollTop() };
        });
        assertThat(tops[0]).isPositive();
        assertThat(tops[1]).isGreaterThan(tops[0]);
        assertThat(tops[2]).isZero();
    }

    @Test
    void securityKnowledgeOpensTheSecurityArticle() throws Exception {
        KnowledgeView view = view(new SecurityKnowledgePlugin());
        onEdt(() -> {
            assertThat(view.article().orElseThrow().title())
                    .isEqualTo("A History of Computer Security: From SSL to Post-Quantum TLS (Version 1)");
            assertThat(view.sourceText()).contains("Una").contains("security-history-v1.md");
            assertThat(view.contentsList().getModel().getSize()).isGreaterThan(30);
            String text = view.page().getDocument().getText(0, view.page().getDocument().getLength());
            assertThat(text).contains("When SSL Kicks Off", "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384",
                    "Harvest Now, Decrypt Later");
            return null;
        });
    }

    @Test
    void controlMKnowledgeOpensTheControlMArticle() throws Exception {
        KnowledgeView view = view(new ControlMKnowledgePlugin());
        onEdt(() -> {
            assertThat(view.article().orElseThrow().title())
                    .isEqualTo("Control-M: BMC's Workload Orchestration System (Version 2)");
            assertThat(view.sourceText()).contains("Una").contains("control-m/control-m-v2.md");
            assertThat(view.contentsList().getModel().getSize()).isGreaterThan(60);
            String text = view.page().getDocument().getText(0, view.page().getDocument().getLength());
            assertThat(text).contains("A Short History of Control-M", "\"Type\": \"Job:FileTransfer\"",
                    "ctm run <jobDefinitionsFile>", "foo: command not found");
            return null;
        });
    }

    @Test
    void anEntryWithNoArticleYetSaysSo() throws Exception {
        KnowledgeView view = view(new KnowledgePlugin(new KnowledgeArticle("test.unwritten", "Unwritten", "Not written yet.",
                "notes", null, "This article isn't in the knowledge base yet.")) { });
        onEdt(() -> {
            assertThat(view.article()).isEmpty();
            assertThat(view.sourceText()).contains("isn't in the knowledge base yet");
            return null;
        });
    }

    @Test
    void anArticlesTextIsNeverReadAsHtml() {
        Article article = MarkdownReader.read("""
                # A <script>alert(1)</script> title
                Text with <img src=x onerror=alert(1)> and `List<String>` & "quotes".
                [a link](https://example.com/?a=1&b=2)

                ```html
                <iframe src="https://example.com"></iframe>
                ```
                """, "Test");
        String html = ArticleHtml.render(article, new ArticleHtml.Style(Color.BLACK, Color.GRAY, Color.BLUE,
                Color.LIGHT_GRAY, Color.GRAY, 13));
        assertThat(html).doesNotContain("<script", "<img", "<iframe", "href=\"https");
        assertThat(html).contains("&lt;script&gt;", "&lt;img src=x", "List&lt;String&gt;", "&amp; &quot;quotes&quot;",
                "a link (https://example.com/?a=1&amp;b=2)", "&lt;iframe");
    }

    @Test
    void everyArticleLinkHasAHeadingToGoTo() throws Exception {
        KnowledgeView view = view(new JavaKnowledgePlugin());
        String html = onEdt(() -> view.page().getText());
        Article java = KnowledgeArticle.JAVA.read().orElseThrow();
        assertThat(java.contents()).allSatisfy(h -> assertThat(html).contains("name=\"" + h.anchor() + "\""));
    }
}

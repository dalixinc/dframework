package com.dframework.kb.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.text.Text;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.kb.KnowledgeArticle;
import com.dframework.kb.KnowledgeBaseInfo;

/** The Knowledge Base entries' JavaFX screens. */
class KnowledgePluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/kb-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    @AfterEach
    void forget() throws Exception {
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        settings.removeNode();
    }

    /** The entry's screen, in a scene at the size people use, laid out. */
    private KnowledgeView view(FxPlugin plugin) throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            KnowledgeView view = (KnowledgeView) pane.getView().orElseThrow();
            Scene scene = new Scene(pane, 1000, 640);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            scene.getRoot().layout();
            return view;
        });
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);
    }

    @Test
    void bothEntriesAreListedUnderKnowledgeBase() {
        List<FxPlugin> plugins = List.of(new ControlMKnowledgePlugin(), new JavaKnowledgePlugin(),
                new SecurityKnowledgePlugin());
        assertThat(plugins).extracting(FxPlugin::name)
                .containsExactly("Control-M Knowledge", "Java Knowledge", "Security Knowledge");
        assertThat(plugins).extracting(FxPlugin::category).containsOnly(KnowledgeBaseInfo.CATEGORY);
        assertThat(plugins).extracting(FxPlugin::id)
                .containsExactly("com.dframework.kb.controlm", "com.dframework.kb.java", "com.dframework.kb.security");
        assertThat(plugins).allSatisfy(p -> assertThat(p.iconUrl()).isNotNull());
    }

    @Test
    void javaKnowledgeOpensTheJavaArticle() throws Exception {
        KnowledgeView view = view(new JavaKnowledgePlugin());
        String text = onFx(() -> {
            assertThat(view.article().orElseThrow().title()).isEqualTo("Java History from Java 1.0 to Java 27 (Version 1)");
            assertThat(view.sourceText()).contains("Una").contains(KnowledgeBaseInfo.REPOSITORY);
            assertThat(view.contentsList().getItems()).hasSizeGreaterThan(40);
            StringBuilder all = new StringBuilder();
            collectText(view.body(), all);
            return all.toString();
        });
        assertThat(text).contains("How Java Releases Work", "Vector<String> items = new Vector<String>();",
                "Long-Term Support", KnowledgeBaseInfo.DIAGRAM_NOTE);
        assertThat(host.getCommands()).extracting(PluginCommand::category, PluginCommand::name)
                .containsExactly(tuple("Java Knowledge", "Go to Contents"), tuple("Java Knowledge", "Back to Top"));
    }

    @Test
    void pickingAHeadingGoesToIt() throws Exception {
        KnowledgeView view = view(new JavaKnowledgePlugin());
        double[] positions = onFx(() -> {
            double start = view.scrollPosition();
            int last = view.contentsList().getItems().size() - 1;
            view.contentsList().getSelectionModel().select(last / 2);
            double middle = view.scrollPosition();
            view.contentsList().getSelectionModel().select(last);
            double end = view.scrollPosition();
            view.toTop();
            return new double[] { start, middle, end, view.scrollPosition() };
        });
        assertThat(positions[0]).isZero();
        assertThat(positions[1]).isGreaterThan(0.1).isLessThan(0.9);
        assertThat(positions[2]).isGreaterThan(positions[1]);
        assertThat(positions[3]).isZero();
    }

    @Test
    void everyCodeBlockHasACopyButton() throws Exception {
        KnowledgeView view = view(new JavaKnowledgePlugin());
        long buttons = onFx(() -> count(view.body()));
        long codeBlocks = view.article().orElseThrow().blocks().stream()
                .filter(com.dframework.kb.Block.CodeBlock.class::isInstance).count();
        assertThat(buttons).isEqualTo(codeBlocks);
    }

    @Test
    void securityKnowledgeOpensTheSecurityArticle() throws Exception {
        KnowledgeView view = view(new SecurityKnowledgePlugin());
        String text = onFx(() -> {
            assertThat(view.article().orElseThrow().title())
                    .isEqualTo("A History of Computer Security: From SSL to Post-Quantum TLS (Version 1)");
            assertThat(view.sourceText()).contains("Una").contains("security-history-v1.md");
            assertThat(view.contentsList().getItems()).hasSizeGreaterThan(30);
            StringBuilder all = new StringBuilder();
            collectText(view.body(), all);
            return all.toString();
        });
        assertThat(text).contains("When SSL Kicks Off", "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384",
                "Harvest Now, Decrypt Later", KnowledgeBaseInfo.DIAGRAM_NOTE);
        assertThat(host.getCommands()).extracting(PluginCommand::category, PluginCommand::name)
                .containsExactly(tuple("Security Knowledge", "Go to Contents"), tuple("Security Knowledge", "Back to Top"));
    }

    @Test
    void controlMKnowledgeOpensTheControlMArticle() throws Exception {
        KnowledgeView view = view(new ControlMKnowledgePlugin());
        String text = onFx(() -> {
            assertThat(view.article().orElseThrow().title())
                    .isEqualTo("Control-M: BMC's Workload Orchestration System (Version 2)");
            assertThat(view.sourceText()).contains("Una").contains("control-m/control-m-v2.md");
            assertThat(view.contentsList().getItems()).hasSizeGreaterThan(60);
            StringBuilder all = new StringBuilder();
            collectText(view.body(), all);
            return all.toString();
        });
        assertThat(text).contains("A Short History of Control-M", "\"Type\": \"Job:FileTransfer\"",
                "ctm run <jobDefinitionsFile>", "foo: command not found", KnowledgeBaseInfo.DIAGRAM_NOTE);
        assertThat(host.getCommands()).extracting(PluginCommand::category, PluginCommand::name)
                .containsExactly(tuple("Control-M Knowledge", "Go to Contents"),
                        tuple("Control-M Knowledge", "Back to Top"));
    }

    @Test
    void anEntryWithNoArticleYetSaysSo() throws Exception {
        KnowledgeView view = view(new KnowledgePlugin(new KnowledgeArticle("test.unwritten", "Unwritten", "Not written yet.",
                "notes", null, "This article isn't in the knowledge base yet.")) { });
        onFx(() -> {
            assertThat(view.article()).isEmpty();
            assertThat(view.sourceText()).contains("isn't in the knowledge base yet");
            return null;
        });
        assertThat(host.getCommands()).isEmpty();
    }

    private static void collectText(Node node, StringBuilder out) {
        if (node instanceof Text t) {
            out.append(t.getText()).append(' ');
        } else if (node instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(child -> collectText(child, out));
        }
    }

    private static long count(Node node) {
        if (node instanceof Button b && "Copy".equals(b.getText())) {
            return 1;
        }
        if (node instanceof Parent p) {
            return p.getChildrenUnmodifiable().stream().mapToLong(KnowledgePluginTest::count).sum();
        }
        return 0;
    }
}

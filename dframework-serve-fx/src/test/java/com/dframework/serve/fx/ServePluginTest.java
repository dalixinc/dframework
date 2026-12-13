package com.dframework.serve.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.serve.ServeInfo;

class ServePluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/serve-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final List<String> asked = new ArrayList<>();

    @TempDir
    Path site;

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
    void cleanUp() throws Exception {
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        settings.removeNode();
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    private ServeView startView(boolean answer) throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(new ServePlugin());
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            ServeView view = (ServeView) pane.getView().orElseThrow();
            view.ask = (owner, question, title) -> {
                asked.add(question);
                return answer;
            };
            return view;
        });
    }

    /** The audit records of serving, not the host's own records of starting the plugin. */
    private List<AuditLog.Entry> served() {
        return audit.recent(ServeInfo.ID).stream()
                .filter(e -> e.action().equals(ServeInfo.START_ACTION) || e.action().equals(ServeInfo.STOP_ACTION))
                .toList();
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() {
        assertThat(FxPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(ServePlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.serve");
            assertThat(p.iconId()).isEqualTo("d-server");
        });
    }

    @Test
    void servesAFolderListsItsRequestsAndAuditsStartAndStop() throws Exception {
        Files.writeString(site.resolve("index.html"), "<h1>Hi</h1>");
        int port;
        try (ServerSocket probe = new ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        ServeView view = startView(true);
        onFx(() -> {
            view.folderField().setText(site.toString());
            view.portField().setText(String.valueOf(port));
            view.start();
            return null;
        });
        assertThat(view.isServing()).isTrue();
        assertThat(onFx(view::statusText)).startsWith("Serving " + site);

        HttpResponse<String> page = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(page.body()).isEqualTo("<h1>Hi</h1>");
        for (int i = 0; i < 200 && onFx(() -> view.requests().isEmpty()); i++) {
            Thread.sleep(10);
        }
        assertThat(onFx(() -> view.requests().get(0).statusText())).isEqualTo("200 OK");

        onFx(() -> {
            view.stop();
            return null;
        });
        assertThat(view.isServing()).isFalse();
        assertThat(onFx(view::statusText)).endsWith("1 request.");
        assertThat(served()).extracting(AuditLog.Entry::action).containsExactly("serve", "stop-serving");
        assertThat(asked).isEmpty();
    }

    @Test
    void asksBeforeSharingOnTheNetworkAndDoesNothingIfTheAnswerIsNo() throws Exception {
        ServeView view = startView(false);
        onFx(() -> {
            view.folderField().setText(site.toString());
            view.networkSwitch().setSelected(true);
            view.start();
            return null;
        });
        assertThat(asked).singleElement().asString().contains("Anyone on your network");
        assertThat(view.isServing()).isFalse();
        assertThat(served()).isEmpty();
    }

    @Test
    void sharesTheSwingPluginsSettings() throws Exception {
        settings.node(ServeInfo.ID).put("folder", site.toString());
        settings.node(ServeInfo.ID).putInt("port", 9123);
        ServeView view = startView(true);
        assertThat(onFx(() -> view.folderField().getText())).isEqualTo(site.toString());
        assertThat(onFx(() -> view.portField().getText())).isEqualTo("9123");
    }
}

package com.dframework.serve.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandLines;
import com.dframework.serve.ServeInfo;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

class ServePluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final List<String> asked = new ArrayList<>();

    @TempDir
    Path site;

    @AfterEach
    void forgetSettings() throws Exception {
        Preferences parent = settings.parent();
        settings.removeNode();
        if (parent.childrenNames().length == 0) {
            parent.removeNode();
        }
    }

    private ServeView view(boolean answer) {
        DPluginPane pane = new DPluginHost(audit, settings).mount(new ServePlugin());
        pane.start();
        assertThat(pane.isFailed()).isFalse();
        ServeView view = (ServeView) pane.getView().orElseThrow();
        view.ask = (parent, question, title) -> {
            asked.add(question);
            return answer;
        };
        return view;
    }

    /** The audit records of serving, not the host's own records of starting the plugin. */
    private List<AuditLog.Entry> served() {
        return audit.recent(ServeInfo.ID).stream()
                .filter(e -> e.action().equals(ServeInfo.START_ACTION) || e.action().equals(ServeInfo.STOP_ACTION))
                .toList();
    }

    private static void onEdt(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    @Test
    void isFoundByTheHostThroughItsServiceFile() {
        assertThat(DPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(ServePlugin.class);
            assertThat(p.name()).isEqualTo("D Server");
            assertThat(p.icon()).isNotNull();
        });
    }

    @Test
    void servesAFolderListsItsRequestsAndAuditsStartAndStop() throws Exception {
        Files.writeString(site.resolve("index.html"), "<h1>Hi</h1>");
        ServeView[] view = new ServeView[1];
        onEdt(() -> {
            view[0] = view(true);
            view[0].folderField().setText(site.toString());
        });
        // Port 8000 may be taken on a developer's machine, so let the test pick a free one.
        int free;
        try (java.net.ServerSocket probe = new java.net.ServerSocket(0)) {
            free = probe.getLocalPort();
        }
        int port = free;
        onEdt(() -> {
            view[0].portField().setText(String.valueOf(port));
            view[0].start();
        });
        assertThat(view[0].isServing()).isTrue();
        assertThat(view[0].statusText()).startsWith("Serving " + site);
        assertThat(asked).as("nothing risky to ask about").isEmpty();

        HttpResponse<String> page = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(page.body()).isEqualTo("<h1>Hi</h1>");
        for (int i = 0; i < 200 && view[0].requests().getRowCount() == 0; i++) {
            Thread.sleep(10);
            onEdt(() -> { });   // let the row arrive on the Swing thread
        }
        assertThat(view[0].requests().getValueAt(0, 3)).isEqualTo("/");
        assertThat(view[0].requests().getValueAt(0, 4)).isEqualTo("200 OK");

        onEdt(view[0]::stop);
        assertThat(view[0].isServing()).isFalse();
        assertThat(view[0].statusText()).startsWith("Stopped after").endsWith("1 request.");
        assertThat(served()).extracting(AuditLog.Entry::action).containsExactly("serve", "stop-serving");
        assertThat(served().get(0).details().get("command"))
                .isEqualTo("jwebserver -b 127.0.0.1 -p " + port + " -d " + CommandLines.quote(site.toString()));
    }

    @Test
    void asksBeforeSharingOnTheNetworkAndDoesNothingIfTheAnswerIsNo() throws Exception {
        ServeView[] view = new ServeView[1];
        onEdt(() -> {
            view[0] = view(false);
            view[0].folderField().setText(site.toString());
            view[0].networkSwitch().setSelected(true);
            view[0].start();
        });
        assertThat(asked).singleElement().asString().contains("Anyone on your network");
        assertThat(view[0].isServing()).isFalse();
        assertThat(served()).isEmpty();
    }

    @Test
    void warnsBeforeServingTheWholeHomeFolder() throws Exception {
        ServeView[] view = new ServeView[1];
        onEdt(() -> {
            view[0] = view(false);
            view[0].folderField().setText("~");
            view[0].start();
        });
        assertThat(asked).singleElement().asString().contains("whole home folder");
        assertThat(view[0].isServing()).isFalse();
    }

    @Test
    void refusesAMissingFolderWithoutAsking() throws Exception {
        ServeView[] view = new ServeView[1];
        onEdt(() -> {
            view[0] = view(true);
            view[0].folderField().setText(site.resolve("not-there").toString());
            view[0].start();
        });
        assertThat(view[0].isServing()).isFalse();
        assertThat(asked).isEmpty();
    }
}

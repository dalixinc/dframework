package com.dframework.core.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;

class PluginRuntimeTest {

    private final AuditLog audit = AuditLog.inMemory();
    private final List<String> calls = new ArrayList<>();

    /** A plugin that records each lifecycle call. */
    private class Recording implements Plugin {
        private final String id;

        Recording(String id) {
            this.id = id;
        }

        public String id() { return id; }
        public String name() { return "Recording " + id; }
        public void onShow() { calls.add("show"); }
        public void onHide() { calls.add("hide"); }
        public void dispose() { calls.add("dispose"); }
    }

    private PluginServices services(Plugin plugin) {
        return new PluginServices() {
            public Plugin plugin() { return plugin; }
            public AuditLog auditLog() { return audit; }
            public Preferences preferences() { throw new UnsupportedOperationException(); }
            public void addCommand(String category, String name, Runnable action) { }
        };
    }

    private PluginRuntime<String> runtime(Plugin plugin, java.util.function.Supplier<String> view) {
        return new PluginRuntime<>(plugin, services(plugin), () -> {
            calls.add("create");
            return view.get();
        });
    }

    @Test
    void createsTheViewOnceWhenFirstShownThenReportsOnlyChanges() {
        PluginRuntime<String> runtime = runtime(new Recording("p"), () -> "view");
        assertThat(runtime.isStarted()).isFalse();

        runtime.setShowing(true);
        runtime.setShowing(true);
        runtime.setShowing(false);
        runtime.setShowing(true);

        assertThat(calls).containsExactly("create", "show", "hide", "show");
        assertThat(runtime.view()).contains("view");
        assertThat(runtime.start()).as("already started").isFalse();
        assertThat(audit.recent("p")).extracting(AuditLog.Entry::action).containsExactly("start");
    }

    @Test
    void aPluginThatThrowsOrReturnsNullIsContainedAndNeverCalledAgain() {
        PluginRuntime<String> throwing = runtime(new Recording("t"), () -> {
            throw new IllegalStateException("database driver missing");
        });
        PluginRuntime<String> empty = runtime(new Recording("n"), () -> null);

        assertThat(throwing.start()).isTrue();
        empty.start();
        throwing.setShowing(true);
        throwing.dispose();

        assertThat(throwing.isFailed()).isTrue();
        assertThat(throwing.view()).isEmpty();
        assertThat(throwing.failureMessage()).contains("Recording t could not start", "database driver missing");
        assertThat(empty.failure()).get().asString().contains("returned null");
        assertThat(calls).containsExactly("create", "create");   // no show, no dispose
        assertThat(audit.recent("t")).singleElement().satisfies(e -> {
            assertThat(e.action()).isEqualTo("start-failed");
            assertThat(e.details().get("error")).contains("database driver missing");
        });
    }

    @Test
    void disposesOnlyAStartedPluginAndOnlyOnce() {
        PluginRuntime<String> started = runtime(new Recording("s"), () -> "view");
        PluginRuntime<String> neverShown = runtime(new Recording("u"), () -> "view");
        started.start();

        started.dispose();
        started.dispose();
        neverShown.dispose();
        neverShown.setShowing(true);

        assertThat(calls).containsExactly("create", "dispose");
        assertThat(neverShown.isStarted()).as("a disposed plugin is not started later").isFalse();
        assertThat(audit.recent("s")).extracting(AuditLog.Entry::action).containsExactly("start", "stop");
    }

    @Test
    void discoveryValidatesIdsAndSortsByCategoryThenName() {
        assertThatThrownBy(() -> PluginEnvironment.validateId("has/slash")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PluginEnvironment.validateId(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PluginEnvironment.validateId("x".repeat(81))).isInstanceOf(IllegalArgumentException.class);
        PluginEnvironment.validateId("com.dframework.dig");

        Plugin b = new Recording("b");
        Plugin a = new Recording("a") {
            public String category() { return "Tools"; }
        };
        Plugin c = new Recording("c") {
            public String name() { return "another"; }
        };
        List<Plugin> sorted = new ArrayList<>(List.of(a, b, c));
        sorted.sort(PluginEnvironment.ORDER);

        assertThat(sorted).containsExactly(c, b, a);

        // A plugin's order comes before its name, within its group.
        Plugin second = new Recording("e") {
            public String name() { return "Aardvark"; }
            public int order() { return 1; }
        };
        sorted = new ArrayList<>(List.of(second, a, b, c));
        sorted.sort(PluginEnvironment.ORDER);
        assertThat(sorted).containsExactly(c, b, second, a);
    }
}

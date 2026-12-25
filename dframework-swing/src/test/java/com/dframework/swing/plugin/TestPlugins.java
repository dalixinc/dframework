package com.dframework.swing.plugin;

import java.util.Map;

import javax.swing.JComponent;
import javax.swing.JLabel;

/** Plugins used by the tests, registered in META-INF/services under src/test/resources. */
final class TestPlugins {

    private TestPlugins() {
    }

    /** Works, and counts its lifecycle calls. */
    public static final class Good implements DPlugin {
        static int created;
        static int shown;
        static int disposed;

        @Override
        public String id() {
            return "test.good";
        }

        @Override
        public String name() {
            return "Good Plugin";
        }

        @Override
        public String category() {
            return "Tests";
        }

        @Override
        public JComponent createView(PluginContext context) {
            created++;
            context.audit("hello", Map.of("from", "good"));
            return new JLabel("good plugin view");
        }

        @Override
        public void onShow() {
            shown++;
        }

        @Override
        public void dispose() {
            disposed++;
        }
    }

    /** Throws while starting, as a buggy plugin might. */
    public static final class Broken implements DPlugin {
        @Override
        public String id() {
            return "test.broken";
        }

        @Override
        public String name() {
            return "Broken Plugin";
        }

        @Override
        public String category() {
            return "Tests";
        }

        @Override
        public JComponent createView(PluginContext context) {
            throw new IllegalStateException("database driver missing");
        }
    }

    /** A plugin a {@link Source} makes, keeping the context it's given. */
    static final class Made implements DPlugin {
        static PluginContext context;
        private final String id;

        Made(String id) {
            this.id = id;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public String name() {
            return "Made " + id;
        }

        @Override
        public String category() {
            return "Made";
        }

        @Override
        public JComponent createView(PluginContext given) {
            context = given;
            return new JLabel(id);
        }
    }

    /** Gives a {@link Made} plugin for each id in {@link #ids}, and says it skipped "half.json". */
    public static final class Source implements DPluginSource {
        static final java.util.List<String> ids = new java.util.ArrayList<>();

        @Override
        public java.util.List<DPlugin> plugins(java.util.function.Consumer<String> skipped) {
            skipped.accept("half.json: it isn't finished");
            return ids.stream().<DPlugin>map(Made::new).toList();
        }
    }

    /** Fails, as a broken source might. */
    public static final class FailingSource implements DPluginSource {
        @Override
        public java.util.List<DPlugin> plugins(java.util.function.Consumer<String> skipped) {
            throw new IllegalStateException("can't read its folder");
        }
    }
}

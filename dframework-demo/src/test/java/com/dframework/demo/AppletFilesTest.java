package com.dframework.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.plugin.PluginEnvironment;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.plugin.DPlugin;

/** The applets that come with DFramework name real plugins, and settings those plugins have. */
class AppletFilesTest {

    @Test
    void everyAppletFitsTheInstalledPlugins() throws Exception {
        try (Stream<Path> files = Files.list(Path.of("..", "applets"))) {
            List<Path> applets = files.filter(file -> file.toString().endsWith(".json")).toList();
            assertThat(applets).extracting(file -> file.getFileName().toString()).contains("disk-doctor.json");
            for (Path file : applets) {
                AppletConfig applet = AppletReader.read(file);
                List<Optional<DPlugin>> plugins = PluginEnvironment.pluginsFor(applet, DPluginHost::discover);
                assertThat(plugins).as(applet.name()).allMatch(Optional::isPresent);
                assertThat(plugins.stream().map(Optional::get).distinct()).as("a copy each").hasSameSizeAs(applet.items());
                assertThat(getClass().getResource("/applets/" + file.getFileName())).as("in the demo's jar").isNotNull();
            }
        }
    }

    @Test
    void theGuidesSampleWorks() throws Exception {
        String guide = Files.readString(Path.of("..", "docs", "USER_GUIDE.md"));
        String section = guide.substring(guide.indexOf("### An application from a file"));
        int start = section.indexOf("```json") + "```json".length();
        AppletConfig applet = AppletReader.read("guide", section.substring(start, section.indexOf("```", start)));
        assertThat(PluginEnvironment.pluginsFor(applet, DPluginHost::discover)).hasSize(3).allMatch(Optional::isPresent);
        assertThat(DTheme.values()).extracting(DTheme::displayName).contains(applet.swingTheme());
    }
}

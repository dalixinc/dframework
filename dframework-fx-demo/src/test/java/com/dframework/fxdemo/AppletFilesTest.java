package com.dframework.fxdemo;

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
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPlugin;

/** The applets that come with DFramework name real plugins, and settings those plugins have. */
class AppletFilesTest {

    @Test
    void everyAppletFitsTheInstalledPlugins() throws Exception {
        try (Stream<Path> files = Files.list(Path.of("..", "applets"))) {
            List<Path> applets = files.filter(file -> file.toString().endsWith(".json")).toList();
            assertThat(applets).extracting(file -> file.getFileName().toString()).contains("disk-doctor.json");
            for (Path file : applets) {
                AppletConfig applet = AppletReader.read(file);
                List<Optional<FxPlugin>> plugins = PluginEnvironment.pluginsFor(applet, FxPluginHost::discover);
                assertThat(plugins).as(applet.name()).allMatch(Optional::isPresent);
                assertThat(plugins.stream().map(Optional::get).distinct()).as("a copy each").hasSameSizeAs(applet.items());
                assertThat(getClass().getResource("/applets/" + file.getFileName())).as("in the demo's jar").isNotNull();
            }
        }
    }
}

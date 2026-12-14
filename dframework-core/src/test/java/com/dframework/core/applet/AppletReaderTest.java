package com.dframework.core.applet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;

class AppletReaderTest {

    private static final String DISKS = """
            {
              "format": 1,
              "name": "Disk Doctor",
              "global": {"theme": "Primer Light", "breadcrumbs": false, "iconSet": "jewels"},
              "bar": [
                {"group": "Look", "items": [
                  {"plugin": "com.dframework.os", "as": "Disks and logs", "with": "disks-only"},
                  {"plugin": "com.dframework.os", "as": "Everything", "colour": "ruby"},
                  {"plugin": "com.dframework.apps"},   // a comment, and a comma after the last
                ]},
              ],
              "plugins": {
                "com.dframework.os": {"disks-only": {"allow": ["Disks", "Logs"], "limit.seconds": 60, "fixed": ["allow"]}}
              }
            }""";

    @TempDir
    Path folder;

    private static void refuses(String text, String because) {
        assertThatThrownBy(() -> AppletReader.read("mine.json", text)).as(text).isInstanceOf(AppletException.class)
                .hasMessageStartingWith("mine.json: ").hasMessageContaining(because);
    }

    /** An applet with one plugin, and {@code more} fields at the end. */
    private static String with(String item, String more) {
        return "{\"format\": 1, \"name\": \"X\", \"bar\": [{\"group\": \"G\", \"items\": [" + item + "]}]" + more + "}";
    }

    @Test
    void readsAnAppletFromAFile() throws Exception {
        Path file = Files.writeString(folder.resolve("disks.json"), DISKS);
        AppletConfig applet = AppletReader.read(file);
        assertThat(applet.name()).isEqualTo("Disk Doctor");
        assertThat(applet.id()).as("made from the name").isEqualTo("disk-doctor");
        assertThat(applet.fxTheme()).isEqualTo("Primer Light");
        assertThat(applet.breadcrumbs()).isFalse();
        assertThat(applet.iconSet()).contains(IconSet.JEWELS);
        assertThat(applet.bar()).singleElement().satisfies(group -> assertThat(group.title()).isEqualTo("Look"));
        assertThat(applet.items()).extracting(AppletConfig.Item::instance)
                .containsExactly("com.dframework.os#disks-only", "com.dframework.os", "com.dframework.apps");
        assertThat(applet.items()).extracting(AppletConfig.Item::colour)
                .containsExactly(IconColour.DEFAULT, IconColour.RUBY, IconColour.DEFAULT);
        assertThat(applet.items().get(0).settings()).isEqualTo(new PluginConfig(
                Map.of("allow", List.of("Disks", "Logs"), "limit.seconds", 60L), Set.of("allow")));
        assertThat(applet.items().get(1).settings()).isEqualTo(PluginConfig.NONE);
    }

    @Test
    void mostThingsCanBeLeftOut() throws Exception {
        AppletConfig applet = AppletReader.read("x", with("{\"plugin\": \"a.b\"}", ", \"id\": \"my-own\""));
        assertThat(applet.id()).isEqualTo("my-own");
        assertThat(applet.swingTheme()).isEmpty();
        assertThat(applet.breadcrumbs()).isTrue();
        assertThat(applet.iconSet()).isEmpty();
        assertThat(applet.items().get(0).title()).isEmpty();
    }

    @Test
    void eachToolkitCanHaveItsOwnTheme() throws Exception {
        AppletConfig applet = AppletReader.read("x", with("{\"plugin\": \"a.b\"}",
                ", \"global\": {\"theme\": {\"swing\": \"FlatLaf Dark\", \"javafx\": \"Dracula\"}}"));
        assertThat(applet.swingTheme()).isEqualTo("FlatLaf Dark");
        assertThat(applet.fxTheme()).isEqualTo("Dracula");
        refuses(with("{\"plugin\": \"a\"}", ", \"global\": {\"theme\": {\"swig\": \"x\"}}"), "\"swig\" isn't something");
    }

    @Test
    void saysWhatIsWrong() {
        refuses("{", "Line 1");
        refuses("[]", "should be something in { }");
        refuses("{\"name\": \"X\"}", "\"format\": 1");
        refuses("{\"format\": 2, \"name\": \"X\"}", "\"format\": 1");
        refuses("{\"format\": 1}", "needs \"name\"");
        refuses("{\"format\": 1, \"name\": \"X\"}", "needs a \"bar\"");
        refuses("{\"format\": 1, \"name\": \"É\"}", "needs an \"id\"");
        refuses(with("", ""), "needs \"items\"");
        refuses(with("{\"plugin\": 5}", ""), "should be text");
        refuses(with("{\"plugin\": \"a/b\"}", ""), "isn't a plugin's id");
        refuses(with("{\"plugin\": \"a\"}", ", \"them\": \"x\""), "\"them\" isn't something the file can have");
        refuses(with("{\"plugin\": \"a\", \"wiht\": \"x\"}", ""), "\"wiht\" isn't something");
        refuses(with("{\"plugin\": \"a\"}", ", \"global\": {\"iconSet\": \"shiny\"}"), "jewels, spectrum, classic, not \"shiny\"");
        refuses(with("{\"plugin\": \"a\"}", ", \"global\": {\"breadcrumbs\": \"yes\"}"), "true or false");
        refuses(with("{\"plugin\": \"a\", \"colour\": \"pink\"}", ""), "cyan, amber, emerald, ruby, not \"pink\"");
        refuses(with("{\"window\": \"b.json\"}", ""), "isn't possible yet");
    }

    /** Each of these would otherwise leave something out, or allow more than was meant, without a word. */
    @Test
    void refusesSettingsThatWouldDoNothing() {
        String item = "{\"plugin\": \"a\", \"with\": \"x\"}";
        refuses(with(item, ""), "no settings called \"x\" for a");
        refuses(with("{\"plugin\": \"a\"}", ", \"plugins\": {\"a\": {\"x\": {}}}"), "nothing on the bar uses the settings \"x\" for a");
        refuses(with(item, ", \"plugins\": {\"a\": {\"x\": {\"fixed\": [\"allow\"]}}}"), "fixed in a, x, but not given a value");
        refuses(with(item, ", \"plugins\": {\"a\": {\"x\": {\"allow\": null}}}"), "should be text, a whole number");
        refuses(with(item, ", \"plugins\": {\"a\": {\"x\": {\"allow\": [1]}}}"), "list of texts");
        refuses(with(item + "," + item, ", \"plugins\": {\"a\": {\"x\": {}}}"), "twice with the same settings");
    }

    @Test
    void saysWhenTheFileCantBeRead() {
        assertThatThrownBy(() -> AppletReader.read(folder.resolve("none.json"))).isInstanceOf(AppletException.class)
                .hasMessageContaining("couldn't be read");
    }
}

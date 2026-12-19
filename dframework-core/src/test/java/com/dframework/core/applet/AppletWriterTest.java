package com.dframework.core.applet;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.core.json.Json;

/** Writing an applet as a person would, so that reading it back gives the same applet. */
class AppletWriterTest {

    @TempDir
    Path folder;

    /** Reads {@code text}, writes it, and reads that: the applet should be the same. */
    private static AppletConfig roundTrip(String name, String text) throws Exception {
        AppletConfig first = AppletReader.read(name, text);
        String written = AppletWriter.write(AppletDraft.of(first));
        AppletConfig again = AppletReader.read(name, written);
        assertThat(again).as(written).isEqualTo(first);
        return again;
    }

    @Test
    void diskDoctorComesBackTheSame() throws Exception {
        String text = Files.readString(Path.of("..", "applets", "disk-doctor.json"));
        AppletConfig applet = roundTrip("disk-doctor.json", text);
        assertThat(applet.items()).extracting(AppletConfig.Item::colour).contains(IconColour.AMBER, IconColour.EMERALD);
    }

    @Test
    void theGuidesSampleComesBackTheSame() throws Exception {
        String guide = Files.readString(Path.of("..", "docs", "USER_GUIDE.md"));
        String section = guide.substring(guide.indexOf("### An application from a file"));
        int start = section.indexOf("```json") + "```json".length();
        roundTrip("guide", section.substring(start, section.indexOf("```", start)));
    }

    @Test
    void laysItOutAsAPersonWould() throws Exception {
        AppletDraft draft = AppletDraft.create("Disk Doctor");
        draft.setSwingTheme("FlatLaf Light");
        draft.setFxTheme("Primer Light");
        draft.setIconSet(IconSet.JEWELS);
        AppletDraft.Group examine = draft.groups().get(0);
        examine.setTitle("Examine");
        AppletDraft.Item disks = examine.add("com.dframework.os");
        disks.setTitle("Disks");
        disks.setColour(IconColour.AMBER);
        disks.setWith("disks");
        disks.set("allow", List.of("Disks"));
        disks.set("limit.seconds", 300L);
        disks.set("safety.level", "look");
        disks.setFixed("safety.level", true);
        draft.addGroup("Tools").add("com.dframework.apps");

        assertThat(AppletWriter.write(draft)).isEqualTo("""
                {
                  "format": 1,
                  "name": "Disk Doctor",
                  "global": {
                    "theme": {"swing": "FlatLaf Light", "javafx": "Primer Light"},
                    "iconSet": "jewels"
                  },
                  "bar": [
                    {"group": "Examine", "items": [
                      {"plugin": "com.dframework.os", "as": "Disks", "colour": "amber", "with": "disks"}
                    ]},
                    {"group": "Tools", "items": [
                      {"plugin": "com.dframework.apps"}
                    ]}
                  ],
                  "plugins": {
                    "com.dframework.os": {
                      "disks": {"allow": ["Disks"], "limit.seconds": 300, "safety.level": "look", "fixed": ["safety.level"]}
                    }
                  }
                }
                """);
    }

    @Test
    void leavesOutWhatIsAtItsUsualValue() throws Exception {
        AppletDraft draft = AppletDraft.create("Plain");
        draft.groups().get(0).add("a.b");
        String text = AppletWriter.write(draft);
        assertThat(text).doesNotContain("global", "as", "colour", "with", "plugins", "\"id\"");
        assertThat(AppletReader.read("plain", text).breadcrumbs()).isTrue();

        draft.setSwingTheme("Dracula");
        draft.setFxTheme("Dracula");
        draft.setBreadcrumbs(false);
        draft.setId("my-own");
        text = AppletWriter.write(draft);
        assertThat(text).as("one theme for both").contains("\"theme\": \"Dracula\"", "\"breadcrumbs\": false", "\"id\": \"my-own\"");
        assertThat(AppletReader.read("plain", text).id()).isEqualTo("my-own");

        draft.setSwingTheme("");
        assertThat(AppletWriter.write(draft)).as("only JavaFX's").contains("\"theme\": {\"javafx\": \"Dracula\"}");
    }

    @Test
    void anIdMadeFromTheNameIsNotWrittenOut() throws Exception {
        AppletConfig applet = AppletReader.read("x", "{\"format\": 1, \"name\": \"Disk Doctor\", \"id\": \"disk-doctor\","
                + " \"bar\": [{\"group\": \"G\", \"items\": [{\"plugin\": \"a.b\"}]}]}");
        assertThat(AppletDraft.of(applet).id()).isEmpty();
        assertThat(AppletWriter.write(AppletDraft.of(applet))).doesNotContain("\"id\"");
    }

    @Test
    void writesHalfFinishedAppletsToo() {
        AppletDraft draft = new AppletDraft();
        assertThat(AppletWriter.write(draft)).contains("\"name\": \"\"", "\"bar\": []");
        draft.addGroup("Empty");
        assertThat(AppletWriter.write(draft)).contains("{\"group\": \"Empty\", \"items\": []}");
    }

    @Test
    void textIsQuotedProperly() throws Exception {
        AppletDraft draft = AppletDraft.create("Quotes \"and\" \\ slashes, é");
        draft.groups().get(0).add("a.b").setTitle("Ünïcode // not a comment");
        AppletConfig read = AppletReader.read("q", AppletWriter.write(draft));
        assertThat(read.name()).isEqualTo("Quotes \"and\" \\ slashes, é");
        assertThat(read.items().get(0).title()).isEqualTo("Ünïcode // not a comment");
        assertThat(Json.hasComments(AppletWriter.write(draft))).as("// inside quotes isn't a comment").isFalse();
    }

    @Test
    void savesAsUtf8() throws Exception {
        AppletDraft draft = AppletDraft.create("Café");
        draft.groups().get(0).add("a.b");
        Path file = folder.resolve("cafe.json");
        AppletWriter.save(draft, file);
        assertThat(AppletReader.read(file).name()).isEqualTo("Café");
    }

    @Test
    void knowsWhenAFileHasComments() throws Exception {
        assertThat(Json.hasComments(Files.readString(Path.of("..", "applets", "disk-doctor.json")))).isTrue();
        assertThat(Json.hasComments("{\"a\": \"http://example.com\"}")).isFalse();
        assertThat(Json.hasComments("{\"a\": \"say \\\"hi\\\" // still text\"}")).isFalse();
        assertThat(Json.hasComments("{\"a\": 1} // after")).isTrue();
    }
}

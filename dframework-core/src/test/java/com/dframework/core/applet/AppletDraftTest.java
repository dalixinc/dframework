package com.dframework.core.applet;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.core.icon.IconColour;

/** Building an applet's bar a piece at a time, as the Meta Creator does. */
class AppletDraftTest {

    @Test
    void aNewAppletHasOneEmptyGroup() {
        AppletDraft draft = AppletDraft.create("Mine");
        assertThat(draft.name()).isEqualTo("Mine");
        assertThat(draft.groups()).singleElement().satisfies(group -> assertThat(group.items()).isEmpty());
        assertThat(draft.breadcrumbs()).isTrue();
        assertThat(draft.iconSet()).isEmpty();
    }

    @Test
    void groupsAndItemsMove() {
        AppletDraft draft = AppletDraft.create("Mine");
        AppletDraft.Group first = draft.groups().get(0);
        AppletDraft.Group second = draft.addGroup("Second");
        AppletDraft.Item a = first.add("a.a");
        AppletDraft.Item b = first.add("b.b");

        draft.move(second, -1);
        assertThat(draft.groups()).containsExactly(second, first);
        draft.move(second, -1);
        assertThat(draft.groups()).as("no room to go further").containsExactly(second, first);

        draft.move(b, -1);
        assertThat(first.items()).containsExactly(b, a);
        draft.moveTo(b, second);
        assertThat(draft.groupOf(b)).isSameAs(second);
        assertThat(draft.items()).containsExactly(b, a);

        draft.remove(a);
        draft.remove(first);
        assertThat(draft.groups()).containsExactly(second);
    }

    @Test
    void theSamePluginAgainGetsItsOwnSettings() {
        AppletDraft draft = AppletDraft.create("Mine");
        AppletDraft.Item disks = draft.groups().get(0).add("com.dframework.os");
        disks.setTitle("Disks");
        disks.setColour(IconColour.AMBER);
        disks.set("allow", List.of("Disks"));

        AppletDraft.Item logs = draft.addAgain(disks, "Logs");
        assertThat(disks.with()).as("the first one now needs a name too").isEqualTo("disks");
        assertThat(logs.with()).isEqualTo("logs");
        assertThat(logs.values()).as("a copy to start from").isEqualTo(disks.values());
        assertThat(draft.groups().get(0).items()).containsExactly(disks, logs);

        logs.set("allow", List.of("Logs"));
        assertThat(disks.values().get("allow")).as("each has its own").isEqualTo(List.of("Disks"));

        AppletDraft.Item more = draft.addAgain(logs, "Logs");
        assertThat(more.with()).as("not the same as another copy's").isEqualTo("logs-2");
        assertThat(draft.suggestWith("com.dframework.os", "!!!", null)).isEqualTo("settings");

        draft.retitle(more, "Errors");
        assertThat(more.with()).as("still the suggested one, so it follows").isEqualTo("errors");
        more.setWith("my-own");
        draft.retitle(more, "Warnings");
        assertThat(more.with()).as("chosen, so it stays").isEqualTo("my-own");
    }

    @Test
    void onlyASettingWithAValueCanBeFixed() {
        AppletDraft.Item item = AppletDraft.create("Mine").groups().get(0).add("a.b");
        item.setFixed("size", true);
        assertThat(item.fixed()).isEmpty();
        item.set("size", 5L);
        item.setFixed("size", true);
        assertThat(item.fixed()).containsExactly("size");
        item.set("size", null);
        assertThat(item.values()).isEmpty();
        assertThat(item.fixed()).as("gone with its value").isEmpty();
    }

    @Test
    void anotherPluginTakesItsPlaceWithoutTheOldSettings() {
        AppletDraft.Item item = AppletDraft.create("Mine").groups().get(0).add("a.b");
        item.set("size", 5L);
        item.setPlugin("a.b");
        assertThat(item.values()).as("the same one keeps them").isNotEmpty();
        item.setPlugin("c.d");
        assertThat(item.values()).isEmpty();
    }
}

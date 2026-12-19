package com.dframework.core.applet;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.core.plugin.Plugin;
import com.dframework.core.plugin.PluginSetting;

/** Everything wrong with an applet before it's saved, at once, each with where it is. */
class AppletCheckTest {

    /** A plugin with a time limit, a choice and a list only a file can give. */
    private static final Plugin SIZED = new Plugin() {
        @Override
        public String id() {
            return "test.sized";
        }

        @Override
        public String name() {
            return "Sized";
        }

        @Override
        public List<PluginSetting> settings() {
            return List.of(PluginSetting.whole("size", "Size", "How big.", 10, 1, 99),
                    PluginSetting.choice("mood", "Mood", "How it feels.", "calm", Map.of("calm", "Calm", "cross", "Cross")),
                    PluginSetting.namesFromFile("allow", "Allow", "What to offer."));
        }
    };

    private static List<AppletCheck.Problem> check(AppletDraft draft) {
        return AppletCheck.check(draft, List.of(SIZED));
    }

    private static AppletDraft good() {
        AppletDraft draft = AppletDraft.create("Good");
        AppletDraft.Item item = draft.groups().get(0).add("test.sized");
        item.setWith("big");
        item.set("size", 50L);
        item.set("mood", "cross");
        item.setFixed("mood", true);
        return draft;
    }

    @Test
    void aGoodAppletHasNoProblems() {
        assertThat(check(good())).isEmpty();
    }

    @Test
    void findsEveryProblemAndSaysWhere() {
        AppletDraft draft = good();
        draft.setName("");
        draft.addGroup("Empty");
        AppletDraft.Item wrong = draft.groups().get(0).add("test.sized");
        wrong.setTitle("Wrong");
        wrong.setWith("Not A Name");
        AppletDraft.Item tooBig = draft.groups().get(0).add("test.sized");
        tooBig.setTitle("Too big");
        tooBig.setWith("too-big");
        tooBig.set("size", 500L);
        tooBig.set("mood", "sleepy");

        List<AppletCheck.Problem> problems = check(draft);
        assertThat(problems).allMatch(AppletCheck.Problem::error);
        assertThat(problems).extracting(AppletCheck.Problem::where).containsExactly("The applet",
                "\"Wrong\" in Plugins", "\"Too big\" in Plugins", "\"Too big\" in Plugins", "Group \"Empty\"");
        assertThat(problems.get(0).message()).contains("needs \"name\"");
        assertThat(problems.get(1).message()).contains("can't name settings");
        assertThat(problems.get(1).part()).contains(wrong);
        assertThat(problems.get(2).message()).contains("\"size\"", "from 1 to 99");
        assertThat(problems.get(3).message()).contains("\"mood\"", "calm", "cross");
        assertThat(problems.get(4).message()).contains("needs \"items\"");
        assertThat(problems.get(4).part()).contains(draft.groups().get(1));
        assertThat(AppletCheck.hasErrors(problems)).isTrue();
    }

    @Test
    void findsWhatIsWrongBetweenParts() {
        AppletDraft draft = good();
        draft.addGroup("Plugins").add("test.sized");
        draft.groups().get(1).add("other.thing");
        assertThat(check(draft)).filteredOn(AppletCheck.Problem::error).singleElement()
                .satisfies(problem -> assertThat(problem.message()).contains("two groups are both called \"Plugins\""));

        AppletDraft twice = good();
        twice.groups().get(0).add("test.sized").setWith("big");
        assertThat(check(twice)).singleElement().satisfies(problem -> {
            assertThat(problem.where()).isEqualTo("The applet");
            assertThat(problem.message()).contains("on the bar twice with the same settings");
        });
    }

    @Test
    void settingsNeedANameToBeKeptUnder() {
        AppletDraft draft = AppletDraft.create("X");
        draft.groups().get(0).add("test.sized").set("size", 5L);
        assertThat(check(draft)).singleElement().satisfies(problem -> assertThat(problem.message()).contains("\"with\""));
    }

    @Test
    void aFixedSettingNeedsAValueAndAnEmptyAllowIsRefused() {
        AppletDraft draft = good();
        AppletDraft.Item item = draft.items().get(0);
        item.set("allow", List.of());
        assertThat(check(draft)).singleElement().satisfies(problem -> assertThat(problem.message()).contains("\"allow\"",
                "something in it"));
    }

    @Test
    void warnsWithoutStoppingTheSave() {
        AppletDraft draft = good();
        draft.setIconSet(IconSet.CLASSIC);
        draft.items().get(0).setColour(IconColour.RUBY);
        draft.groups().get(0).add("not.here").setTitle("Elsewhere");

        List<AppletCheck.Problem> problems = check(draft);
        assertThat(problems).noneMatch(AppletCheck.Problem::error);
        assertThat(AppletCheck.hasErrors(problems)).isFalse();
        assertThat(problems).extracting(AppletCheck.Problem::message).containsExactly(
                "the Classic icons come in one colour only, so it won't look ruby.",
                "not.here isn't installed here. The applet still runs, and shows that it's missing.");
        assertThat(problems.get(1).where()).isEqualTo("\"Elsewhere\" in Plugins");
    }

    @Test
    void aSettingThePluginDoesNotHaveIsAnError() {
        AppletDraft draft = good();
        draft.items().get(0).set("colour", "blue");
        assertThat(check(draft)).singleElement().satisfies(problem -> {
            assertThat(problem.message()).contains("\"colour\"", "Sized has no setting called that");
            assertThat(problem.part()).isEqualTo(Optional.of(draft.items().get(0)));
        });
    }
}

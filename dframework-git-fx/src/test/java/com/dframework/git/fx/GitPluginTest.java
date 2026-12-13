package com.dframework.git.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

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
import javafx.scene.Scene;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.core.graph.GraphCommit;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.git.GitInfo;
import com.dframework.git.GitPreset;

/** Drives the JavaFX Git Browser with real git against a throwaway repository. */
class GitPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/git-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

    @TempDir
    Path repo;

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

    @BeforeEach
    void createRepository() throws Exception {
        assumeTrue(CommandRunner.locate("git").isPresent(), "needs git");
        Files.writeString(repo.resolve("README.md"), "# Hello\n");
        Files.createDirectories(repo.resolve("docs"));
        Files.writeString(repo.resolve("docs/notes.txt"), "notes\n");
        git("init", "-q", "-b", "main");
        git("add", ".");
        git("-c", "user.name=Test", "-c", "user.email=test@example.com", "commit", "-q", "-m", "First commit");
        Files.writeString(repo.resolve("README.md"), "# Hello again\n");
        git("-c", "user.name=Test", "-c", "user.email=test@example.com", "commit", "-q", "-am", "Second commit");
        git("tag", "v1.0");
    }

    @AfterEach
    void cleanUp() throws Exception {
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        settings.removeNode();
    }

    private void git(String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git", "-C", repo.toString()));
        command.addAll(List.of(args));
        CommandRunner.Outcome outcome = new CommandRunner().run(command, line -> { });
        assertThat(outcome.exitCode()).as(String.join(" ", args) + ": " + outcome.lines()).isZero();
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    private static void onFx(Runnable work) throws Exception {
        onFx(() -> {
            work.run();
            return null;
        });
    }

    /** Waits until the view has run every command it started, chained ones included. */
    private static void awaitIdle(GitView view) throws Exception {
        long deadline = System.currentTimeMillis() + 60_000;
        while (onFx(view::isBusy)) {
            assertThat(System.currentTimeMillis()).as("git finished in time").isLessThan(deadline);
            Thread.sleep(30);
        }
    }

    private GitView openView() throws Exception {
        GitView view = onFx(() -> {
            FxPluginPane pane = host.mount(new GitPlugin());
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            GitView v = (GitView) pane.getView().orElseThrow();
            new Scene(pane, 1000, 640);
            v.setRepositoryText(repo.resolve("docs").toString());   // any folder inside finds the repository
            v.openRepository();
            return v;
        });
        awaitIdle(view);
        return view;
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() throws Exception {
        List<FxPlugin> plugins = FxPluginHost.discover();
        assertThat(plugins).anySatisfy(p -> {
            assertThat(p).isInstanceOf(GitPlugin.class);
            assertThat(p.id()).isEqualTo(GitInfo.ID);
            assertThat(p.name()).isEqualTo("Git Browser");
            assertThat(p.iconUrl()).isNotNull();
        });

        openView();
        assertThat(host.getCommands()).extracting(PluginCommand::name)
                .contains("Open Repository", "Run Command", "Copy Command", "Show or Hide Under the Hood");
    }

    @Test
    void opensTheRepositoryFromAFolderInsideIt() throws Exception {
        GitView view = openView();
        assertThat(onFx(view::repository)).isEqualTo(repo.toRealPath());
        // The host records the plugin starting; then rev-parse, the branch and the refs.
        assertThat(audit.recent(GitInfo.ID)).extracting(AuditLog.Entry::action)
                .containsExactly("start", GitInfo.OPEN_ACTION, GitInfo.OPEN_ACTION, GitInfo.OPEN_ACTION);
        assertThat(settings.node(GitInfo.ID).get("repository", "")).isEqualTo(repo.toRealPath().toString());
    }

    @Test
    void runsAPresetShowingItsOutputAndStatus() throws Exception {
        GitView view = openView();
        onFx(() -> {
            view.choosePreset(GitPreset.LOG, "");
            view.runPreset();
        });
        awaitIdle(view);

        assertThat(onFx(view::outputText)).startsWith("$ GIT_OPTIONAL_LOCKS=0").contains("Second commit", "First commit");
        assertThat(onFx(view::statusText)).startsWith("Recent commits  ·  ");
        AuditLog.Entry run = audit.recent(GitInfo.ID).stream().filter(e -> e.action().equals(GitInfo.RUN_ACTION))
                .findFirst().orElseThrow();
        assertThat(run.details()).containsEntry("preset", "Recent commits").containsEntry("outcome", "ok");
    }

    @Test
    void drawsTheGraphWhenItsTabIsShownAndOffersItsCommitsToInspect() throws Exception {
        GitView view = openView();
        onFx(view::selectGraphTab);
        awaitIdle(view);

        List<GraphCommit> commits = onFx(() -> view.graph().getCommits());
        assertThat(commits).extracting(GraphCommit::subject).containsExactly("Second commit", "First commit");
        assertThat(commits.get(0).refs()).extracting(GraphCommit.Ref::name).contains("main", "v1.0");
        assertThat(onFx(view::graphStatusText)).startsWith("2 commits  ·  0 merges");
        assertThat(onFx(() -> view.objectChoices().size())).as("HEAD shortcuts, main, v1.0 and two commits")
                .isGreaterThanOrEqualTo(6);
    }

    @Test
    void inspectsACommitThenFollowsItsTreeLinkIntoTheTrail() throws Exception {
        GitView view = openView();
        onFx(() -> view.inspect("HEAD", true));
        awaitIdle(view);

        assertThat(onFx(view::objectHeaderText)).startsWith("commit   ");
        assertThat(onFx(view::objectText)).contains("Second commit");
        assertThat(onFx(view::trailTexts)).containsExactly("HEAD");
        assertThat(onFx(view::links)).extracting(b -> b.getText().split(" ")[0]).containsExactly("tree", "parent");

        onFx(() -> view.links().get(0).fire());
        awaitIdle(view);

        assertThat(onFx(view::showsTree)).isTrue();
        assertThat(onFx(() -> view.tree().getSourceItems().stream().map(e -> e.name()).toList()))
                .containsExactly("README.md", "docs");
        assertThat(onFx(view::trailTexts)).hasSize(2).first().isEqualTo("HEAD");
        assertThat(audit.recent(GitInfo.ID)).filteredOn(e -> e.action().equals(GitInfo.INSPECT_ACTION)).hasSize(8);
    }

    @Test
    void saysWhenAnObjectDoesNotExist() throws Exception {
        GitView view = openView();
        onFx(() -> view.inspect("nope", true));
        awaitIdle(view);
        assertThat(onFx(view::objectHeaderText)).startsWith("No such object: nope");
    }
}

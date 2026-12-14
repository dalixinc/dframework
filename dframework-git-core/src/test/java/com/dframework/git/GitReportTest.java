package com.dframework.git;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.dframework.core.exec.CommandLines;
import com.dframework.core.exec.CommandRunner;
import com.dframework.core.graph.GraphCommit;
import com.dframework.core.graph.GraphCommit.Kind;
import com.dframework.core.graph.GraphCommit.Ref;

class GitReportTest {

    private static CommandRunner.Outcome ok(String... lines) {
        return new CommandRunner.Outcome(0, 12, false, false, List.of(lines));
    }

    private static final CommandRunner.Outcome FAILED =
            new CommandRunner.Outcome(128, 5, false, false, List.of("fatal: bad revision 'nope'"));
    private static final CommandRunner.Outcome CANCELLED = new CommandRunner.Outcome(-1, 40, true, false, List.of());

    @Test
    void presetStatusSaysWhatHappenedWithItsNote() {
        assertThat(GitReport.presetFinished(GitPreset.LOG, ok("a", "b"))).isEqualTo(
                new GitReport.Status(GitReport.Tone.GOOD, "Recent commits  ·  2 lines  ·  12 ms"));
        assertThat(GitReport.presetFinished(GitPreset.STATUS, ok("## main")).text())
                .startsWith("Status  ·  Nothing to commit");
        assertThat(GitReport.presetNote(GitPreset.STATUS, ok("## main")))
                .contains("\n(Nothing to commit: the working tree is clean.)\n");
        assertThat(GitReport.presetNote(GitPreset.TAGS, ok())).contains("(No tags.)\n");

        assertThat(GitReport.presetFinished(GitPreset.SHOW, FAILED)).isEqualTo(new GitReport.Status(GitReport.Tone.BAD,
                "git reported an error (exit code 128): fatal: bad revision 'nope'"));
        assertThat(GitReport.presetNote(GitPreset.SHOW, FAILED)).isEmpty();
        assertThat(GitReport.presetFinished(GitPreset.LOG, CANCELLED).text()).isEqualTo("Stopped after 40 ms.");
    }

    @Test
    void graphStatusCountsCommitsAndMergesAndSaysWhenTheLimitIsReached() {
        GraphCommit merge = new GraphCommit("c3", List.of("c2", "c1"), List.of(), "Merge", "Ann", Instant.EPOCH);
        GraphCommit plain = new GraphCommit("c2", List.of("c1"), List.of(), "Fix", "Ann", Instant.EPOCH);

        assertThat(GitReport.graphFinished(ok(), List.of(merge, plain), 100).text())
                .isEqualTo("2 commits  ·  1 merge  ·  12 ms  ·  double-click a commit to inspect it");
        assertThat(GitReport.graphFinished(ok(), List.of(merge, plain), 2).text()).contains("limit reached");

        CommandRunner.Outcome noCommits = new CommandRunner.Outcome(128, 3, false, false,
                List.of("fatal: your current branch 'main' does not have any commits yet"));
        assertThat(GitReport.graphFinished(noCommits, List.of(), 100))
                .isEqualTo(new GitReport.Status(GitReport.Tone.NEUTRAL, "No commits yet."));
        assertThat(GitReport.graphFinished(FAILED, List.of(), 100).tone()).isEqualTo(GitReport.Tone.BAD);
    }

    @Test
    void auditRecordsTheCommandAndHowItWent() {
        List<String> command = GitPreset.STATUS.command(Path.of("/repo"), "", 10);
        assertThat(GitReport.auditDetails(command, "Status", ok("## main"))).containsExactly(
                java.util.Map.entry("command", GitReport.display(command)),
                java.util.Map.entry("preset", "Status"),
                java.util.Map.entry("outcome", "ok"),
                java.util.Map.entry("exitCode", 0),
                java.util.Map.entry("durationMs", 12L),
                java.util.Map.entry("outputLines", 1));
        assertThat(GitReport.auditDetails(command, null, CANCELLED)).doesNotContainKey("preset")
                .containsEntry("outcome", "cancelled");
        assertThat(GitReport.display(command))
                .isEqualTo("GIT_OPTIONAL_LOCKS=0 GIT_TERMINAL_PROMPT=0 git -C " + CommandLines.quote(Path.of("/repo").toString()) + " --no-pager status --short --branch");
    }

    @Test
    void previewsUsePlaceholdersUntilTheFormIsComplete() {
        Path repo = GitReport.previewRepository(null, " ");
        assertThat(repo).isEqualTo(Path.of("REPOSITORY"));
        assertThat(GitReport.previewRepository(null, " /work ")).isEqualTo(Path.of("/work"));
        assertThat(GitReport.preview(GitPreset.BLAME, repo, "", 50)).endsWith("-- PATH");
        assertThat(GitReport.preview(GitPreset.BLAME, repo, "README.md", 50)).endsWith("-- README.md");
    }

    @Test
    void describesTheGraphReadablyForTheAi() {
        GraphCommit head = new GraphCommit("abcdef1234", List.of("1234567890"),
                List.of(new Ref("main", Kind.HEAD), new Ref("v1.0", Kind.TAG)), "Add docs", "Ann", Instant.EPOCH);
        GraphCommit root = new GraphCommit("1234567890", List.of(), List.of(), "First", "Bob", Instant.EPOCH);

        assertThat(GitReport.describe(List.of(head, root))).containsExactly(
                "abcdef1 (HEAD -> main, tag: v1.0) Add docs  [parents: 1234567; Ann]",
                "1234567 First  [parents: none; Bob]");
    }

    @Test
    void fillsInTheStepsAStopCutShort() {
        // Stopped during the first of three inspection steps: one outcome came back.
        List<CommandRunner.Outcome> all = GitReport.everyStep(List.of(CANCELLED), 3);

        assertThat(all).hasSize(3).allMatch(CommandRunner.Outcome::cancelled);
        assertThat(all.get(0)).isSameAs(CANCELLED);
        assertThat(GitReport.anyCancelled(all)).isTrue();
        assertThat(GitReport.everyStep(List.of(ok("x")), 1)).containsExactly(ok("x"));
        assertThat(GitReport.anyCancelled(List.of(ok(), FAILED))).isFalse();
    }

    @Test
    void smallWordsAndHeaders() {
        assertThat(GitReport.count(1, "line")).isEqualTo("1 line");
        assertThat(GitReport.count(0, "merge")).isEqualTo("0 merges");
        assertThat(GitReport.shortId("ab", 7)).isEqualTo("ab");
        assertThat(GitReport.opened(Path.of("/repo"), Optional.empty())).isEqualTo("Open: " + Path.of("/repo") + "   ·   branch ?");
        assertThat(GitReport.lastLine(ok())).isEqualTo("no output");
        assertThat(GitReport.MISSING_GIT).startsWith("git was not found").contains("sudo apt install git");
    }
}

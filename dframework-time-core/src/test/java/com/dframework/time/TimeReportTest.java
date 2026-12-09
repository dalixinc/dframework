package com.dframework.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.util.List;

import org.junit.jupiter.api.Test;

class TimeReportTest {

    private static final List<Lesson> LESSONS = Lessons.all();
    /** 1234 as this machine's locale writes it: "1,234" in English. */
    private static final String THOUSANDS = java.text.NumberFormat.getIntegerInstance().format(1234);

    private static SnippetRunner.Result result(SnippetRunner.Status status, String... errors) {
        return new SnippetRunner.Result(status, List.of(), List.of(errors), List.of("printed"), 1234, 5);
    }

    @Test
    void headingsCountLessonsFromOne() {
        Lesson first = LESSONS.get(0);
        assertThat(TimeReport.title(0, first)).isEqualTo("1.  " + first.title());
        assertThat(TimeReport.position(2, 34)).isEqualTo("3 of 34");
        assertThat(TimeReport.eraLine(Lesson.Era.DATE)).isEqualTo("1996  ·  java.util.Date  ·  "
                + Lesson.Era.DATE.summary());
    }

    @Test
    void findsWhereEachEraStarts() {
        assertThat(TimeReport.startsEra(LESSONS, 0)).isTrue();
        for (Lesson.Era era : Lesson.Era.values()) {
            int first = TimeReport.firstOf(LESSONS, era);
            assertThat(first).as(era.name()).isNotNegative();
            assertThat(LESSONS.get(first).era()).isEqualTo(era);
            assertThat(TimeReport.startsEra(LESSONS, first)).isTrue();
            if (first + 1 < LESSONS.size() && LESSONS.get(first + 1).era() == era) {
                assertThat(TimeReport.startsEra(LESSONS, first + 1)).isFalse();
            }
        }
    }

    @Test
    void labelsAndTimesAResult() {
        assertThat(TimeReport.errorLabel(SnippetRunner.Status.THREW)).isEqualTo("threw ");
        assertThat(TimeReport.errorLabel(SnippetRunner.Status.COMPILE_ERROR)).isEqualTo("compile error, ");
        assertThat(TimeReport.errorLabel(SnippetRunner.Status.TIMED_OUT)).isEmpty();
        assertThat(TimeReport.timing(result(SnippetRunner.Status.OK))).isEqualTo("compiled in " + THOUSANDS + " ms, ran in 5 ms");
        assertThat(TimeReport.timing(result(SnippetRunner.Status.COMPILE_ERROR))).isEqualTo("compiled in " + THOUSANDS + " ms");
        assertThat(TimeReport.timing(result(SnippetRunner.Status.NO_COMPILER))).isEmpty();
    }

    @Test
    void theJavacCommandNamesOnlyTheJars() {
        String classPath = "/home/me/lib/joda-time-2.14.4.jar" + File.pathSeparator + " " + File.pathSeparator
                + "/opt/app/classes";
        assertThat(TimeReport.javacCommand(classPath)).isEqualTo("javac " + String.join(" ", SnippetRunner.OPTIONS)
                + " -classpath joda-time-2.14.4.jar" + File.pathSeparator + "classes Snippet.java");
        assertThat(TimeReport.wholeFile("out.println(1);", "javac X")).startsWith("// javac X\n")
                .contains("public static void run(PrintStream out)", "out.println(1);");
    }

    @Test
    void auditRecordsTheLessonExampleAndOutcome() {
        Lesson lesson = LESSONS.get(1);
        assertThat(TimeReport.auditDetails(1, lesson, lesson.before(), true,
                result(SnippetRunner.Status.THREW, "java.lang.IllegalArgumentException (line 2)")))
                .containsEntry("command", "2. " + lesson.title() + " › " + lesson.before().heading())
                .containsEntry("edited", true)
                .containsEntry("outcome", "threw")
                .containsEntry("durationMs", 1239L)
                .containsEntry("outputLines", 1)
                .containsEntry("error", "java.lang.IllegalArgumentException (line 2)");
        assertThat(TimeReport.auditDetails(1, lesson, lesson.after(), false, result(SnippetRunner.Status.OK)))
                .doesNotContainKey("error").containsEntry("outcome", "ok");
    }

    @Test
    void theIconLoads() {
        assertThat(TimeInfo.iconUrl()).isNotNull();
    }
}

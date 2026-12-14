package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.os.Commander.Ending;
import com.dframework.os.Commander.Result;

/**
 * Runs the bundled operations for real, on whatever system this is. They only
 * look, so it's safe, but it takes a minute, so it's for GitHub's builds, which
 * set {@code CI}. To run it at home: {@code CI=true ./gradlew :dframework-os-core:test}.
 */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true", disabledReason = "runs every operation for real: set CI=true")
class RealOperationsTest {

    /** For the inputs with no default. */
    private static final Map<String, String> TYPED = Map.of("name", "java", "service", "dbus");

    /** winget won't list anything until someone has agreed to its terms, which isn't a test's to do. */
    private static final Set<String> NEEDS_AGREEMENT = Set.of("windows.apps.winget", "windows.packages.winget-updates");

    @TempDir
    Path folder;

    @Test
    void everyOperationThatCanRunHereWorks() throws Exception {
        Commander commander = new Commander();
        List<String> all = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        for (Operation operation : OperationLibrary.load(folder).operations()) {
            if (!operation.os().contains(commander.os().family())) {
                continue;
            }
            Commander.Readiness readiness = commander.readiness(operation);
            if (!readiness.ready()) {
                all.add(operation.id() + ": not run. " + readiness.reason());
                continue;
            }
            if (NEEDS_AGREEMENT.contains(operation.id())) {
                all.add(operation.id() + ": not run. Someone has to agree to winget's terms first.");
                continue;
            }
            Result result = commander.run(operation, new Choices(Map.of(), TYPED), new Probe.Limits(20_000, 120));
            String line = operation.id() + ": " + result.ending() + " in " + result.outcome().durationMs() + " ms. " + result.message();
            all.add(line);
            boolean tableMissing = result.ending() == Ending.OK && operation.output() instanceof Operation.Output.Table
                    && result.table().isEmpty();
            if (tableMissing || result.ending() == Ending.FAILED || result.ending() == Ending.TIMED_OUT) {
                wrong.add(line + "\n    " + result.prepared().exactly() + "\n    "
                        + String.join("\n    ", result.outcome().lines().stream().limit(15).toList()));
            }
        }
        System.out.println(commander.os().name() + "\n" + String.join("\n", all));   // in the test report
        assertThat(all).as("operations for " + commander.os().name()).isNotEmpty();
        assertThat(wrong).as("operations that didn't work on " + commander.os().name()).isEmpty();
    }
}

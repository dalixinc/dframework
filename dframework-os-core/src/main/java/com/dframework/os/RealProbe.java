package com.dframework.os;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.dframework.core.exec.CommandRunner;

/** {@link Probe} on the computer this is running on. */
final class RealProbe implements Probe {

    /** English, so it can be parsed, but with every letter intact: plain C turns some into question marks. */
    private static final Map<String, String> ENGLISH = Map.of("LC_ALL", "C.UTF-8", "LANGUAGE", "en");

    private volatile CommandRunner current;

    @Override
    public String property(String name) {
        return System.getProperty(name, "");
    }

    @Override
    public String env(String name) {
        String value = System.getenv(name);
        return value == null ? "" : value;
    }

    @Override
    public Optional<String> read(String path) {
        try {
            return Optional.of(Files.readString(Path.of(path)));
        } catch (IOException | RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<String> realPath(String path) {
        try {
            return Optional.of(Path.of(path).toRealPath().toString());
        } catch (IOException | RuntimeException missing) {
            return Optional.empty();
        }
    }

    @Override
    public List<String> list(String folder) {
        try (Stream<Path> paths = Files.list(Path.of(folder))) {
            return paths.map(p -> p.getFileName().toString()).sorted().toList();
        } catch (IOException | RuntimeException missing) {
            return List.of();
        }
    }

    @Override
    public boolean has(String program) {
        return CommandRunner.locate(program).isPresent();
    }

    @Override
    public Space space(String path) {
        File file = new File(path);
        return new Space(file.getTotalSpace(), file.getFreeSpace(), file.getUsableSpace());
    }

    @Override
    public CommandRunner.Outcome run(List<String> command, Limits limits) throws IOException, InterruptedException {
        CommandRunner runner = new CommandRunner(limits.lines());
        current = runner;
        CompletableFuture<Void> limit = CompletableFuture.runAsync(runner::cancel,
                CompletableFuture.delayedExecutor(limits.seconds(), TimeUnit.SECONDS));
        try {
            return runner.run(command, ENGLISH, line -> { });
        } finally {
            limit.cancel(false);
            current = null;
        }
    }

    @Override
    public void cancel() {
        CommandRunner runner = current;
        if (runner != null) {
            runner.cancel();
        }
    }
}

package com.dframework.os;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import com.dframework.core.exec.CommandRunner;

/** A made-up computer: whatever isn't described isn't there. */
final class FakeComputer implements Probe {

    final Map<String, String> properties = new HashMap<>(Map.of("user.name", "dale", "user.home", "/home/dale",
            "java.version", "21.0.5", "java.vendor", "Oracle Corporation", "java.home", "/jdk"));
    final Map<String, String> env = new HashMap<>();
    final Map<String, String> files = new HashMap<>();
    final Map<String, String> links = new HashMap<>();
    final Map<String, Space> spaces = new HashMap<>();
    final Map<String, List<String>> programs = new HashMap<>();
    /** For programs that don't simply print something and end well. */
    final Map<String, CommandRunner.Outcome> outcomes = new HashMap<>();
    final List<List<String>> ran = new ArrayList<>();
    final List<String> measured = new ArrayList<>();

    FakeComputer(String osName, String osVersion) {
        properties.put("os.name", osName);
        properties.put("os.version", osVersion);
        properties.put("os.arch", "amd64");
    }

    @Override
    public String property(String name) {
        return properties.getOrDefault(name, "");
    }

    @Override
    public String env(String name) {
        return env.getOrDefault(name, "");
    }

    @Override
    public Optional<String> read(String path) {
        return Optional.ofNullable(files.get(path));
    }

    @Override
    public Optional<String> realPath(String path) {
        return Optional.ofNullable(links.get(path));
    }

    @Override
    public List<String> list(String folder) {
        TreeSet<String> names = new TreeSet<>();
        files.keySet().stream().filter(f -> f.startsWith(folder + "/"))
                .forEach(f -> names.add(f.substring(folder.length() + 1).split("/")[0]));
        return List.copyOf(names);
    }

    @Override
    public boolean has(String program) {
        return programs.containsKey(program) || outcomes.containsKey(program);
    }

    @Override
    public Space space(String path) {
        measured.add(path);
        return spaces.getOrDefault(path, new Space(0, 0, 0));
    }

    @Override
    public CommandRunner.Outcome run(List<String> command, Limits limits) throws IOException {
        ran.add(command);
        if (outcomes.containsKey(command.get(0))) {
            return outcomes.get(command.get(0));
        }
        List<String> output = programs.get(command.get(0));
        if (output == null) {
            throw new IOException("Cannot run program \"" + command.get(0) + "\": No such file or directory");
        }
        return new CommandRunner.Outcome(0, 5, false, false, output);
    }
}

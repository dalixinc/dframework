package com.dframework.os;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.os.Operation.Column;
import com.dframework.os.Operation.Origin;
import com.dframework.os.Operation.Output;
import com.dframework.os.Operation.Risk;
import com.dframework.os.Operation.Split;

/**
 * Reads one file of operations, and is strict about it: a misspelt name, a
 * missing explanation or a placeholder that goes nowhere is reported, with the
 * operation it's in, rather than guessed at. One bad operation doesn't spoil
 * the others in its file.
 */
final class OperationReader {

    /** The only version of the format so far. */
    static final long FORMAT = 1;

    /** Programs that run other commands, or run them with more rights: operations can't go through them. */
    private static final Set<String> SHELLS = Set.of("sh", "bash", "zsh", "dash", "fish", "ksh", "cmd", "powershell", "pwsh",
            "wsl", "env", "xargs");
    private static final Set<String> ELEVATORS = Set.of("sudo", "su", "doas", "pkexec", "run0", "runas", "gsudo");

    /** A problem in plain words. */
    private static final class Wrong extends Exception {

        @Serial
        private static final long serialVersionUID = 1L;

        Wrong(String message) {
            super(message);
        }
    }

    private final String fileName;
    private final Function<String, Origin> origins;
    private final List<Operation> operations = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();

    private OperationReader(String fileName, Function<String, Origin> origins) {
        this.fileName = fileName;
        this.origins = origins;
    }

    /**
     * Reads {@code text}. What's good is in {@link #operations()}, what isn't in {@link #problems()}.
     *
     * @param origins says where the operation with an id came from
     */
    static OperationReader read(String fileName, String text, Function<String, Origin> origins) {
        OperationReader reader = new OperationReader(fileName, origins);
        try {
            reader.file(new Item(Json.parse(text)));
        } catch (JsonException | Wrong e) {
            reader.problems.add(fileName + ": " + e.getMessage());
        }
        return reader;
    }

    List<Operation> operations() {
        return operations;
    }

    List<String> problems() {
        return problems;
    }

    private void file(Item file) throws Wrong {
        if (!(file.value("format") instanceof Long format) || format != FORMAT) {
            throw new Wrong("it needs \"format\": " + FORMAT + " at the top");
        }
        String category = file.text("category");
        List<String> os = file.list("os");
        List<String> distributions = file.list("distributions");
        List<Item> items = file.items("operations");
        file.done();
        for (int i = 0; i < items.size(); i++) {
            Object id = items.get(i).map.get("id");
            try {
                operations.add(operation(items.get(i), category, os, distributions));
            } catch (Wrong e) {
                problems.add(fileName + ": " + (id instanceof String s ? s : "operation " + (i + 1)) + ": " + e.getMessage());
            }
        }
    }

    private Operation operation(Item item, String category, List<String> fileOs, List<String> fileDistributions)
            throws Wrong {
        String id = id(item);
        Risk risk = named("risk", item.text("risk"), List.of(Risk.values()), Risk::word);
        boolean script = item.map.containsKey("powershell");
        if (script == item.map.containsKey("command")) {
            throw new Wrong("it needs either \"command\" or \"powershell\"");
        }
        List<String> command = item.list(script ? "powershell" : "command");
        List<Operation.Option> options = new ArrayList<>();
        for (Item option : item.items("options")) {
            options.add(new Operation.Option(id(option), option.text("label"), option.text("plain"),
                    option.flag("default"), option.list("on"), option.list("off")));
            option.done();
        }
        List<Operation.Input> inputs = new ArrayList<>();
        for (Item input : item.items("inputs")) {
            inputs.add(input(input));
        }
        checkCommand(command, script, options, inputs);

        List<String> os = item.map.containsKey("os") ? item.list("os") : fileOs;
        Set<OperatingSystem.Family> families = new LinkedHashSet<>();
        for (String name : os) {
            families.add(named("os", name, List.of(OperatingSystem.Family.WINDOWS, OperatingSystem.Family.LINUX,
                    OperatingSystem.Family.MACOS), family -> family.name().toLowerCase(Locale.ROOT)));
        }
        if (families.isEmpty()) {
            throw new Wrong("it needs \"os\": which systems it's for");
        }
        Map<String, String> install = new LinkedHashMap<>();
        if (item.value("install") instanceof Map<?, ?> packages) {
            packages.forEach((manager, name) -> install.put(String.valueOf(manager), String.valueOf(name)));
        }
        Operation.Nothing nothing = null;
        if (item.map.containsKey("nothing")) {
            Item none = new Item(item.value("nothing"));
            nothing = new Operation.Nothing(none.text("text"), none.numbers("exitCodes"), none.list("says"));
            none.done();
        }
        Operation operation = new Operation(id, item.text("title"),
                item.map.containsKey("category") ? item.text("category") : category, item.text("plain"), families,
                item.map.containsKey("distributions") ? item.list("distributions") : fileDistributions,
                script, command, options, inputs, risk, item.list("needs"), install, output(item, script),
                item.numbers("okExitCodes"), nothing, (int) item.number("maxLines", 0, 0, 1_000_000),
                item.optional("tryThis"), item.optional("aiHint"), item.optional("related"), origins.apply(id));
        item.done();
        return operation;
    }

    private static Operation.Input input(Item item) throws Wrong {
        String id = id(item);
        String kind = item.text("kind");
        InputRule rule = switch (kind) {
            case "number" -> new InputRule.Number((int) item.number("min", 1, 0, 999_999_999),
                    (int) item.number("max", 999_999_999, 0, 999_999_999));
            case "name" -> new InputRule.Name();
            case "drive" -> new InputRule.Drive();
            case "folder" -> new InputRule.Folder();
            case "choice" -> new InputRule.Choice(item.list("choices"));
            default -> throw new Wrong("\"kind\" can be number, name, drive, folder or choice, not \"" + kind + "\"");
        };
        Object byDefault = item.value("default");
        String value = byDefault == null ? "" : byDefault.toString();
        if (!value.isEmpty() && rule.problem(value).isPresent()) {
            throw new Wrong("the default for \"" + id + "\" isn't allowed: " + rule.problem(value).get());
        }
        Operation.Input input = new Operation.Input(id, item.text("label"), item.text("plain"), rule, value);
        item.done();
        return input;
    }

    /** Short names that can go in {@code {{…}}} and in a history file. */
    private static String id(Item item) throws Wrong {
        String id = item.text("id");
        if (!id.matches("[a-z0-9]+([.-][a-z0-9]+)*")) {
            throw new Wrong("\"id\" is small letters, digits, dots and hyphens, not \"" + id + "\"");
        }
        return id;
    }

    private static void checkCommand(List<String> command, boolean script, List<Operation.Option> options,
            List<Operation.Input> inputs) throws Wrong {
        if (command.isEmpty() || command.get(0).isBlank()) {
            throw new Wrong("the command is empty");
        }
        Set<String> names = new HashSet<>();
        for (String name : Stream.concat(options.stream().map(Operation.Option::id),
                inputs.stream().map(Operation.Input::id)).toList()) {
            if (!names.add(name)) {
                throw new Wrong("two choices are both called \"" + name + "\"");
            }
        }
        Set<String> used = new HashSet<>();
        for (String word : command) {
            Matcher matcher = Operation.PLACEHOLDER.matcher(word);
            while (matcher.find()) {
                String name = matcher.group(1);
                if (!names.contains(name)) {
                    throw new Wrong("{{" + name + "}} isn't one of its options or inputs");
                }
                used.add(name);
                // A typed value is put in quotes for PowerShell; inside quotes already, that would let it out of them.
                if (script && word.substring(0, matcher.start()).chars().filter(c -> c == '\'').count() % 2 == 1) {
                    throw new Wrong("{{" + name + "}} can't be inside quotes: PowerShell gets it quoted already");
                }
            }
        }
        names.removeAll(used);
        if (!names.isEmpty()) {
            throw new Wrong("the command never uses {{" + names.iterator().next() + "}}");
        }
        if (script) {
            List<String> all = new ArrayList<>(command);
            options.forEach(option -> {
                all.addAll(option.on());
                all.addAll(option.off());
            });
            if (all.stream().anyMatch(line -> line.contains("\""))) {
                throw new Wrong("a PowerShell script here can't contain double quotes. Use single ones");
            }
            if (all.stream().anyMatch(line -> line.toLowerCase(Locale.ROOT).contains("runas"))) {
                throw new Wrong("OS Commander never asks for administrator rights. Leave out RunAs");
            }
            return;
        }
        String program = command.get(0).replaceFirst(".*[/\\\\]", "").replaceFirst("(?i)\\.exe$", "")
                .toLowerCase(Locale.ROOT);
        if (ELEVATORS.contains(program)) {
            throw new Wrong("OS Commander never asks for administrator rights. Leave out " + program
                    + " and say \"risk\": \"needs-elevation\"");
        }
        if (SHELLS.contains(program)) {
            throw new Wrong("a command can't go through " + program + (Set.of("cmd", "powershell", "pwsh").contains(program)
                    ? ". Use \"powershell\" instead of \"command\"" : ". Name the program itself"));
        }
        if (program.contains("{{")) {
            throw new Wrong("the program itself can't be a choice");
        }
    }

    private static Output output(Item operation, boolean script) throws Wrong {
        if (!operation.map.containsKey("table")) {
            return new Output.Text();
        }
        Item table = new Item(operation.value("table"));
        Split split = named("split", table.text("split"), List.of(Split.values()),
                value -> value.name().toLowerCase(Locale.ROOT));
        if (split == Split.CSV && !script) {
            throw new Wrong("only PowerShell operations can split as csv");
        }
        List<Column> columns = new ArrayList<>();
        for (Object column : table.array("columns")) {
            columns.add(column(column));
        }
        if (columns.stream().allMatch(Objects::isNull)) {
            throw new Wrong("a table needs \"columns\"");
        }
        Pattern pattern = null;
        if (split == Split.PATTERN) {
            pattern = pattern(table, "pattern");
            int groups = pattern.matcher("").groupCount();
            if (groups != columns.size()) {
                throw new Wrong("the pattern has " + groups + " groups for " + columns.size() + " columns");
            }
        }
        String sort = table.optional("sort");
        boolean descending = sort.startsWith("-");
        String by = descending ? sort.substring(1) : sort;
        if (!by.isEmpty() && columns.stream().noneMatch(c -> c != null && c.title().equals(by))) {
            throw new Wrong("it sorts by \"" + by + "\", which isn't a column");
        }
        Output.Table result = new Output.Table(Collections.unmodifiableList(columns), split, pattern,
                table.map.containsKey("after") ? pattern(table, "after") : null,
                (int) table.number("skip", 0, 0, 100), by, descending);
        table.done();
        return result;
    }

    private static Pattern pattern(Item table, String name) throws Wrong {
        try {
            return Pattern.compile(table.text(name));
        } catch (PatternSyntaxException e) {
            throw new Wrong("\"" + name + "\" isn't a regular expression: " + e.getDescription());
        }
    }

    /** {@code "Name"}, {@code {"title": "Size", "kind": "bytes"}}, or null for a field to leave out. */
    private static Column column(Object value) throws Wrong {
        if (value == null) {
            return null;
        }
        if (value instanceof String title) {
            return new Column(title, Column.Kind.TEXT);
        }
        Item item = new Item(value);
        Column column = new Column(item.text("title"), named("kind", item.text("kind"), List.of(Column.Kind.values()),
                kind -> kind.name().toLowerCase(Locale.ROOT)));
        item.done();
        return column;
    }

    private static <T> T named(String what, String word, List<T> all, Function<T, String> name) throws Wrong {
        for (T one : all) {
            if (name.apply(one).equals(word)) {
                return one;
            }
        }
        throw new Wrong("\"" + what + "\" can be " + all.stream().map(name).collect(Collectors.joining(", "))
                + ", not \"" + word + "\"");
    }

    /** A JSON object that remembers which of its names were asked for, so leftovers can be reported. */
    private static final class Item {

        private final Map<String, Object> map = new LinkedHashMap<>();
        private final Set<String> asked = new HashSet<>();

        Item(Object value) throws Wrong {
            if (!(value instanceof Map<?, ?> object)) {
                throw new Wrong("expected something in { }");
            }
            object.forEach((name, v) -> map.put((String) name, v));
        }

        Object value(String name) {
            asked.add(name);
            return map.get(name);
        }

        String text(String name) throws Wrong {
            String text = optional(name);
            if (text.isBlank()) {
                throw new Wrong("it needs \"" + name + "\"");
            }
            return text;
        }

        String optional(String name) throws Wrong {
            Object value = value(name);
            if (value != null && !(value instanceof String)) {
                throw new Wrong("\"" + name + "\" should be text in double quotes");
            }
            return value == null ? "" : (String) value;
        }

        boolean flag(String name) throws Wrong {
            if (value(name) instanceof Boolean flag) {
                return flag;
            }
            throw new Wrong("\"" + name + "\" should be true or false");
        }

        long number(String name, long otherwise, long min, long max) throws Wrong {
            Object value = value(name);
            if (value == null) {
                return otherwise;
            }
            if (value instanceof Long number && number >= min && number <= max) {
                return number;
            }
            throw new Wrong("\"" + name + "\" should be a whole number from " + min + " to " + max);
        }

        List<Object> array(String name) throws Wrong {
            Object value = value(name);
            if (value == null) {
                return List.of();
            }
            if (value instanceof List<?> list) {
                return new ArrayList<>(list);
            }
            throw new Wrong("\"" + name + "\" should be a list in [ ]");
        }

        List<String> list(String name) throws Wrong {
            List<String> words = new ArrayList<>();
            for (Object value : array(name)) {
                if (!(value instanceof String word)) {
                    throw new Wrong("\"" + name + "\" should be a list of texts in double quotes");
                }
                words.add(word);
            }
            return words;
        }

        Set<Integer> numbers(String name) throws Wrong {
            Set<Integer> numbers = new LinkedHashSet<>();
            for (Object value : array(name)) {
                if (!(value instanceof Long number)) {
                    throw new Wrong("\"" + name + "\" should be a list of whole numbers");
                }
                numbers.add(number.intValue());
            }
            return numbers;
        }

        List<Item> items(String name) throws Wrong {
            List<Item> items = new ArrayList<>();
            for (Object value : array(name)) {
                items.add(new Item(value));
            }
            return items;
        }

        /** Once everything has been read: anything left over is a spelling mistake. */
        void done() throws Wrong {
            for (String name : map.keySet()) {
                if (!asked.contains(name)) {
                    throw new Wrong("\"" + name + "\" isn't a name OS Commander knows");
                }
            }
        }
    }
}

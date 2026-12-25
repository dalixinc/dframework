package com.dframework.builder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

import com.dframework.connectors.ApiDesk;
import com.dframework.connectors.ConnectorsReport;
import com.dframework.connectors.DbTarget;
import com.dframework.connectors.QueryResult;
import com.dframework.connectors.RestCall;
import com.dframework.connectors.SampleDatabase;
import com.dframework.connectors.Secrets;
import com.dframework.connectors.SqlDesk;
import com.dframework.connectors.SqlProblem;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.core.plugin.PluginServices;

/**
 * Runs a built Cartridge's connectors, through Connectors Demo's engine: SQL read-only, always, and REST as it's
 * written. Each run is recorded in the audit log under the Cartridge's id, as Connectors Demo's are, so Under the
 * hood can show it. Run it on a background thread; {@link #stop} may be called from any.
 */
public final class CartridgeEngine implements AutoCloseable {

    /** What came back: rows for a table, text for an output, and a line saying how it went. */
    public record Result(List<String> columns, List<List<String>> rows, String text, String summary, String shown) {
        public Result {
            columns = List.copyOf(columns);
            rows = rows.stream().map(List::copyOf).toList();
        }

        /** Whether it came back as rows. */
        public boolean hasRows() {
            return !columns.isEmpty();
        }
    }

    /** A run that couldn't be done, said plainly. */
    public static final class Problem extends Exception {
        private static final long serialVersionUID = 1L;

        public Problem(String message) {
            super(message);
        }
    }

    private final SqlDesk sql;
    private final ApiDesk api;
    private final Path sampleFile;
    private final Function<String, String> environment;

    /**
     * @param services    the built Cartridge's, for its audit log
     * @param sampleFile  the sample bookshop that {@code "database": "sample"} means
     * @param environment where {@code {env:NAME}} is read from, such as {@code System::getenv}
     */
    public CartridgeEngine(PluginServices services, Path sampleFile, Function<String, String> environment) {
        this.sql = new SqlDesk(services);
        this.api = new ApiDesk(services);
        this.sampleFile = Objects.requireNonNull(sampleFile, "sampleFile");
        this.environment = Objects.requireNonNull(environment, "environment");
    }

    /** One for {@code services}, with Connectors Demo's own sample bookshop and the real environment. */
    public CartridgeEngine(PluginServices services) {
        this(services, SampleDatabase.defaultFile(), System::getenv);
    }

    /**
     * Runs {@code connector}, with {@code values} giving what's in each widget by its name.
     *
     * @throws Problem saying why it couldn't be run, or what went wrong
     */
    public Result run(Connector connector, Function<String, String> values) throws Problem, InterruptedException {
        return switch (connector.kind()) {
            case SQL -> sql(connector, values);
            case REST -> rest(connector, values);
        };
    }

    /** What {@code connector} would run with these values, as Under the hood shows it. */
    public String preview(Connector connector, Function<String, String> values) {
        return switch (connector.kind()) {
            case SQL -> {
                Template.Sql t = Template.sql(connector.value("sql"), values);
                yield ConnectorsReport.oneLine(ConnectorsReport.withValues(t.sql(), t.values()));
            }
            case REST -> connector.value("method") + " " + Template.address(connector.value("address"), values);
        };
    }

    /** Asks a query that's running to stop. */
    public void stop() {
        sql.stop();
    }

    @Override
    public void close() {
        sql.close();
        api.close();
    }

    private Result sql(Connector c, Function<String, String> values) throws Problem {
        String database = c.value("database").strip();
        Path file = database.equals("sample") ? sampleFile : Path.of(database);
        if (!database.equals("sample") && !Files.isRegularFile(file)) {
            // Connectors Demo makes its sample in a file that isn't there; a built Cartridge only reads what is.
            throw new Problem("There's no database at " + file + ". Check the connector's Database, or write sample "
                    + "for Connectors Demo's bookshop.");
        }
        DbTarget target = DbTarget.sqlite(file);
        Template.Sql t = Template.sql(c.value("sql"), values);
        try {
            QueryResult r = sql.run(target, null, false, t.sql(), t.values());
            String shown = ConnectorsReport.oneLine(ConnectorsReport.withValues(t.sql(), t.values()));
            return new Result(r.columns(), r.rows(), asText(r.columns(), r.rows()), r.summary(), shown);
        } catch (SqlProblem p) {
            throw new Problem(p.getMessage());
        }
    }

    private Result rest(Connector c, Function<String, String> values) throws Problem, InterruptedException {
        String address = Template.address(c.value("address"), values);
        RestCall call;
        try {
            String headers = Template.headers(c.value("headers"), values, environment);
            call = new RestCall(c.value("method"), address, RestCall.parseHeaders(headers),
                    Template.text(c.value("body"), values));
            call.uri();
        } catch (IllegalStateException e) {
            throw new Problem(e.getMessage());
        } catch (RestCall.Problem p) {
            throw new Problem(p.getMessage());
        }
        RestCall.Response r;
        try {
            r = api.send(call);
        } catch (RestCall.Problem p) {
            throw new Problem(p.getMessage());
        }
        String shown = call.method() + " " + Secrets.address(address);
        List<String> columns = new ArrayList<>();
        List<List<String>> rows = new ArrayList<>();
        asRows(r.body(), columns, rows);
        return new Result(columns, rows, readable(r.body()), r.summary(), shown);
    }

    /** A JSON answer indented, an item a line, so it can be read; anything else as it came. */
    static String readable(String body) {
        Object parsed;
        try {
            parsed = Json.parse(body);
        } catch (JsonException | RuntimeException e) {
            return body;
        }
        if (!(parsed instanceof Map<?, ?>) && !(parsed instanceof List<?>)) {
            return body;
        }
        StringBuilder out = new StringBuilder();
        indent(parsed, "", out);
        return out.append('\n').toString();
    }

    private static void indent(Object value, String in, StringBuilder out) {
        String deeper = in + "  ";
        if (value instanceof Map<?, ?> map && !map.isEmpty()) {
            out.append("{\n");
            int n = 0;
            for (Map.Entry<?, ?> e : map.entrySet()) {
                out.append(deeper).append(Json.write(String.valueOf(e.getKey()))).append(": ");
                indent(e.getValue(), deeper, out);
                out.append(++n < map.size() ? ",\n" : "\n");
            }
            out.append(in).append('}');
        } else if (value instanceof List<?> list && !list.isEmpty()) {
            out.append("[\n");
            for (int i = 0; i < list.size(); i++) {
                out.append(deeper);
                indent(list.get(i), deeper, out);
                out.append(i < list.size() - 1 ? ",\n" : "\n");
            }
            out.append(in).append(']');
        } else {
            out.append(Json.write(value));
        }
    }

    /**
     * Reads a JSON answer as rows, when it's a list of objects (a row each) or one object (one row): a column for
     * each name in them, in the order first seen. Anything else gives no rows.
     */
    static void asRows(String body, List<String> columns, List<List<String>> rows) {
        Object parsed;
        try {
            parsed = Json.parse(body);
        } catch (JsonException | RuntimeException e) {
            return;
        }
        List<?> items = parsed instanceof List<?> list ? list : parsed instanceof Map<?, ?> ? List.of(parsed) : List.of();
        Set<String> names = new LinkedHashSet<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> m)) {
                return;
            }
            m.keySet().forEach(k -> names.add(String.valueOf(k)));
        }
        columns.addAll(names);
        for (Object item : items) {
            Map<?, ?> m = (Map<?, ?>) item;
            List<String> row = new ArrayList<>();
            for (String name : names) {
                Object v = m.get(name);
                row.add(v == null ? "" : v instanceof String s ? s : Json.write(v));
            }
            rows.add(row);
        }
    }

    /** Rows as text, a tab between columns, for an output. */
    static String asText(List<String> columns, List<List<String>> rows) {
        if (columns.isEmpty()) {
            return "";
        }
        StringBuilder b = new StringBuilder(String.join("\t", columns)).append('\n');
        for (List<String> row : rows) {
            b.append(String.join("\t", row)).append('\n');
        }
        return b.toString();
    }
}

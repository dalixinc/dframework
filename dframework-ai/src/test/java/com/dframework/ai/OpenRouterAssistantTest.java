package com.dframework.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiModel;
import com.dframework.core.ai.AiModelList;
import com.dframework.core.ai.AiPrompt;
import com.dframework.core.ai.ExplainReport;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Runs the OpenRouter route against a fake OpenRouter on this computer, so no
 * key, internet or credit is needed. The key used is made up.
 */
class OpenRouterAssistantTest {

    private static final String KEY = "sk-or-v1-made-up-test-key-0000";
    private static final AiPrompt PROMPT = new AiPrompt("Explain DNS.", "Explain this dig result.");

    private static final String ANSWER = """
            event: message_start
            data: {"type":"message_start","message":{"id":"gen-1","type":"message","role":"assistant","model":"anthropic/claude-opus-5.5","content":[],"stop_reason":null,"stop_sequence":null,"usage":{"input_tokens":42,"output_tokens":0}}}

            event: content_block_start
            data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"MX records "}}

            event: content_block_delta
            data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"route mail."}}

            event: content_block_stop
            data: {"type":"content_block_stop","index":0}

            event: message_delta
            data: {"type":"message_delta","delta":{"stop_reason":"end_turn","stop_sequence":null},"usage":{"output_tokens":7}}

            event: message_stop
            data: {"type":"message_stop"}

            """;

    private static final String MODELS = """
            {"data":[
              {"id":"openai/gpt-6.2-astra","name":"OpenAI: GPT-6.2 Astra"},
              {"id":"anthropic/claude-opus-5.5","name":"Anthropic: Claude Opus 5.5"},
              {"id":"anthropic/claude-opus-5.5:batch","name":"Anthropic: Claude Opus 5.5 (batch)"},
              {"id":"google/gemini-4-neon","name":"Google: Gemini 4 Neon"},
              {"id":"google/gemini-4-neon:batch","name":"Google: Gemini 4 Neon (batch)"},
              {"id":"deepseek/deepseek-v4.1-flash-1214"}
            ]}
            """;

    private final Preferences preferences = Preferences.userRoot().node("com/dframework/test/openrouter-" + UUID.randomUUID());
    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private HttpServer server;

    private record Request(String path, String authorization, String apiKeyHeader, String beta, String body) {
    }

    @AfterEach
    void cleanUp() throws BackingStoreException {
        if (server != null) {
            server.stop(0);
        }
        preferences.removeNode();
    }

    /** A fake OpenRouter: answers /api/v1/messages and /api/v1/models with what it is given. */
    private OpenRouterAssistant against(int status, String contentType, String body, String models) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/messages", exchange -> respond(exchange, status, contentType, body));
        server.createContext("/api/v1/models", exchange -> respond(exchange, models == null ? 500 : 200,
                "application/json", models == null ? "{}" : models));
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/api";
        return new OpenRouterAssistant(KEY, base, URI.create(base + "/v1/models"), preferences);
    }

    private void respond(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        requests.add(new Request(exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                exchange.getRequestHeaders().getFirst("x-api-key"),
                exchange.getRequestHeaders().getFirst("anthropic-beta"),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String error(String type, String message) {
        return "{\"type\":\"error\",\"error\":{\"type\":\"" + type + "\",\"message\":\"" + message + "\"}}";
    }

    @Test
    void theRequestGoesToOpenRouterWithTheChosenModelAndTheKeyAsABearerToken() throws Exception {
        OpenRouterAssistant openRouter = against(200, "text/event-stream", ANSWER, MODELS);
        openRouter.choose("openai/gpt-6.2-astra");
        List<String> streamed = new ArrayList<>();

        AiAnswer answer = openRouter.ask(PROMPT, streamed::add);

        assertThat(streamed).containsExactly("MX records ", "route mail.");
        assertThat(answer.text()).isEqualTo("MX records route mail.");
        assertThat(answer.model()).isEqualTo("anthropic/claude-opus-5.5");
        assertThat(answer.inputTokens()).isEqualTo(42);
        assertThat(answer.outputTokens()).isEqualTo(7);
        Request sent = requests.get(0);
        assertThat(sent.path()).isEqualTo("/api/v1/messages");
        assertThat(sent.authorization()).isEqualTo("Bearer " + KEY);
        assertThat(sent.apiKeyHeader()).as("no Anthropic key header").isNull();
        assertThat(sent.beta()).as("no Anthropic beta header").isNull();
        assertThat(sent.body()).contains("\"model\":\"openai/gpt-6.2-astra\"")
                .contains("\"system\":\"Explain DNS.\"")
                .contains("\"effort\":\"medium\"")
                .doesNotContain("fallbacks");
    }

    @Test
    void itSaysThePromptGoesThroughOpenRouter() throws Exception {
        OpenRouterAssistant openRouter = against(200, "text/event-stream", ANSWER, MODELS);

        assertThat(openRouter.gateway()).contains("OpenRouter");
        assertThat(openRouter.modelChoice()).containsSame(openRouter);
        assertThat(ExplainReport.disclosure(openRouter)).contains("anthropic/claude-opus-5.5").contains("to OpenRouter");
    }

    @Test
    void theListLeavesOutBatchModelsAndIsSortedByCompany() throws Exception {
        OpenRouterAssistant openRouter = against(200, "text/event-stream", ANSWER, MODELS);

        AiModelList list = openRouter.load();

        assertThat(list.problem()).isEmpty();
        assertThat(list.models()).extracting(AiModel::id).containsExactly("anthropic/claude-opus-5.5",
                "deepseek/deepseek-v4.1-flash-1214", "google/gemini-4-neon", "openai/gpt-6.2-astra");
        assertThat(list.models().get(1).name()).as("a model without a name").isEqualTo("deepseek/deepseek-v4.1-flash-1214");
        assertThat(requests).allSatisfy(r -> assertThat(r.authorization()).as("the list needs no key").isNull());
        openRouter.load();
        assertThat(requests).as("loaded once").hasSize(1);
    }

    @Test
    void theChosenModelIsRememberedForNextTime() throws Exception {
        OpenRouterAssistant first = against(200, "text/event-stream", ANSWER, MODELS);
        assertThat(first.chosen()).isEqualTo(OpenRouterAssistant.DEFAULT_MODEL);

        first.choose("google/gemini-4-neon");
        OpenRouterAssistant reopened = new OpenRouterAssistant(KEY, "http://127.0.0.1:1/api",
                URI.create("http://127.0.0.1:1/api/v1/models"), preferences);

        assertThat(reopened.chosen()).isEqualTo("google/gemini-4-neon");
        assertThat(reopened.model()).isEqualTo("google/gemini-4-neon");
        assertThat(preferences.get(OpenRouterAssistant.MODEL_KEY, null)).isEqualTo("google/gemini-4-neon");
        assertThat(String.join(",", preferences.keys())).doesNotContain(KEY);
    }

    @Test
    void whenTheListCantBeLoadedTheBuiltInOneIsShown() throws Exception {
        OpenRouterAssistant failing = against(200, "text/event-stream", ANSWER, null);
        AiModelList list = failing.load();

        assertThat(list.models()).isEqualTo(OpenRouterAssistant.BUILT_IN);
        assertThat(list.models()).extracting(AiModel::id).contains(OpenRouterAssistant.DEFAULT_MODEL)
                .noneMatch(id -> id.endsWith(":batch"));
        assertThat(list.problem()).get().asString().startsWith("The full model list couldn't be loaded (127.0.0.1 answered 500)");

        int closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = socket.getLocalPort();
        }
        OpenRouterAssistant unreachable = new OpenRouterAssistant(KEY, "http://127.0.0.1:" + closed + "/api",
                URI.create("http://127.0.0.1:" + closed + "/api/v1/models"), preferences);
        assertThat(unreachable.load().problem()).get().asString().contains("no answer from 127.0.0.1");
    }

    @Test
    void aListThatIsntJsonAlsoFallsBack() throws Exception {
        OpenRouterAssistant openRouter = against(200, "text/event-stream", ANSWER, "<html>not a list</html>");

        assertThat(openRouter.load().problem()).get().asString().contains("couldn't be read");
    }

    @Test
    void aRejectedKeyIsReportedPlainlyAndTheKeyIsNeverShown() throws Exception {
        // A server that echoes the key back must not get it into the message, the audit entry or the cause.
        OpenRouterAssistant openRouter = against(401, "application/json",
                error("authentication_error", "No auth credentials found for " + KEY), MODELS);

        AiException e = askAndFail(openRouter);

        assertThat(e.kind()).isEqualTo(AiException.Kind.UNAUTHORIZED);
        assertThat(e.getMessage()).isEqualTo("OpenRouter rejected the key. Check OPENROUTER_API_KEY and try again.");
        assertKeyNowhere(openRouter, e);
    }

    @Test
    void noCreditIsReportedPlainly() throws Exception {
        OpenRouterAssistant openRouter = against(402, "application/json",
                error("payment_required", "Insufficient credits for key " + KEY), MODELS);

        AiException e = askAndFail(openRouter);

        assertThat(e.getMessage()).startsWith("OpenRouter says the account has no credit left.");
        assertKeyNowhere(openRouter, e);
    }

    @Test
    void anUnknownModelIsReportedPlainly() throws Exception {
        OpenRouterAssistant openRouter = against(400, "application/json",
                error("invalid_request_error", "someone/nothing is not a valid model ID"), MODELS);
        openRouter.choose("someone/nothing");

        AiException e = askAndFail(openRouter);

        assertThat(e.getMessage()).isEqualTo(
                "OpenRouter doesn't know the model \"someone/nothing\". Choose another in the Model list.");

        OpenRouterAssistant notFound = against(404, "application/json", error("not_found_error", "No such model"), MODELS);
        assertThat(askAndFail(notFound).getMessage()).startsWith("OpenRouter doesn't know the model");
    }

    @Test
    void anOtherErrorKeepsOpenRoutersWordsButNotTheKey() throws Exception {
        OpenRouterAssistant openRouter = against(500, "application/json",
                error("api_error", "Upstream failed for " + KEY), MODELS);

        AiException e = askAndFail(openRouter);

        assertThat(e.getMessage()).startsWith("OpenRouter returned an error:").contains("Upstream failed");
        assertKeyNowhere(openRouter, e);
    }

    @Test
    void noAnswerIsReportedPlainly() throws Exception {
        int closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = socket.getLocalPort();
        }
        OpenRouterAssistant openRouter = new OpenRouterAssistant(KEY, "http://127.0.0.1:" + closed + "/api",
                URI.create("http://127.0.0.1:" + closed + "/api/v1/models"), preferences);

        AiException e = askAndFail(openRouter);

        assertThat(e.kind()).isEqualTo(AiException.Kind.NETWORK);
        assertThat(e.getMessage()).isEqualTo("Couldn't reach OpenRouter. Check the internet connection and try again.");
    }

    @Test
    void withoutAKeyItSendsNothing() throws Exception {
        against(200, "text/event-stream", ANSWER, MODELS);
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/api";
        OpenRouterAssistant keyless = new OpenRouterAssistant("  ", base, URI.create(base + "/v1/models"), preferences);

        assertThat(keyless.setupHint()).get().asString().contains("OPENROUTER_API_KEY");
        assertThatThrownBy(() -> keyless.ask(PROMPT, text -> { }))
                .isInstanceOfSatisfying(AiException.class, e -> assertThat(e.kind()).isEqualTo(AiException.Kind.NOT_CONFIGURED));
        assertThat(requests).isEmpty();
    }

    // The route: OpenRouter with its key, Claude otherwise.

    @Test
    void withTheKeySetExplainUsesOpenRouter() throws Exception {
        OpenRouterAssistant openRouter = against(200, "text/event-stream", ANSWER, MODELS);
        AtomicReference<Boolean> claudeMade = new AtomicReference<>(false);

        AutoAssistant auto = new AutoAssistant(openRouter, () -> {
            claudeMade.set(true);
            return stub(Optional.empty(), new ArrayList<>());
        });

        assertThat(auto.chosen()).isSameAs(openRouter);
        assertThat(claudeMade.get()).isFalse();
        assertThat(auto.name()).isEqualTo("OpenRouter");
        assertThat(auto.gateway()).contains("OpenRouter");
        assertThat(auto.modelChoice()).isPresent();
        assertThat(auto.setupHint()).isEmpty();
        assertThat(auto.ask(PROMPT, text -> { }).text()).isEqualTo("MX records route mail.");
        assertThat(requests).extracting(Request::path).containsExactly("/api/v1/messages");
    }

    @Test
    void withoutTheKeyClaudeIsUsedAsBefore() {
        OpenRouterAssistant keyless = new OpenRouterAssistant(null, "http://127.0.0.1:1/api",
                URI.create("http://127.0.0.1:1/api/v1/models"), preferences);

        ClaudeAssistant claude = new ClaudeAssistant(null, "", preferences);
        AutoAssistant auto = new AutoAssistant(keyless, () -> claude);

        assertThat(auto.chosen()).isInstanceOf(ClaudeAssistant.class);
        assertThat(auto.name()).isEqualTo("Claude");
        assertThat(auto.provider()).isEqualTo("Anthropic");
        assertThat(auto.model()).isEqualTo(ClaudeAssistant.DEFAULT_MODEL);
        assertThat(auto.gateway()).isEmpty();
        assertThat(auto.modelChoice()).as("the Model row, as OpenRouter has").containsSame(claude);
        assertThat(ExplainReport.disclosure(auto))
                .isEqualTo("Claude (claude-opus-5-5). Explaining sends the command and its output to Anthropic.");
    }

    @Test
    void withNeitherKeyTheHintNamesBothAndNothingIsSent() {
        OpenRouterAssistant keyless = new OpenRouterAssistant(null, "http://127.0.0.1:1/api",
                URI.create("http://127.0.0.1:1/api/v1/models"), preferences);
        List<AiPrompt> asked = new ArrayList<>();

        AutoAssistant auto = new AutoAssistant(keyless, () -> stub(Optional.of("Claude needs a key."), asked));

        assertThat(auto.setupHint()).get().asString().contains("OPENROUTER_API_KEY").contains("ANTHROPIC_API_KEY");
        assertThat(ExplainReport.idle(auto)).contains("OPENROUTER_API_KEY").contains("ANTHROPIC_API_KEY");
        assertThatThrownBy(() -> auto.ask(PROMPT, text -> { }))
                .isInstanceOfSatisfying(AiException.class, e -> assertThat(e.kind()).isEqualTo(AiException.Kind.NOT_CONFIGURED));
        assertThat(asked).isEmpty();
    }

    @Test
    void theRouteIsWhatDiscoveryFinds() {
        assertThat(AiAssistant.discover()).get().isInstanceOf(AutoAssistant.class);
    }

    private static AiException askAndFail(OpenRouterAssistant openRouter) {
        try {
            openRouter.ask(PROMPT, text -> { });
        } catch (AiException e) {
            return e;
        }
        throw new AssertionError("expected the request to fail");
    }

    private static void assertKeyNowhere(OpenRouterAssistant openRouter, AiException e) {
        assertThat(e.getMessage()).doesNotContain(KEY);
        for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
            assertThat(String.valueOf(cause.getMessage())).doesNotContain(KEY);
        }
        ExplainReport report = new ExplainReport("dig", openRouter, PROMPT);
        report.failed(e);
        assertThat(report.details().toString()).doesNotContain(KEY);
        assertThat(report.details()).containsEntry("gateway", "OpenRouter");
    }

    private static AiAssistant stub(Optional<String> hint, List<AiPrompt> asked) {
        return new AiAssistant() {
            @Override
            public String name() {
                return "Claude";
            }

            @Override
            public String model() {
                return "claude-opus-5-5";
            }

            @Override
            public String provider() {
                return "Anthropic";
            }

            @Override
            public Optional<String> setupHint() {
                return hint;
            }

            @Override
            public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) {
                asked.add(prompt);
                return new AiAnswer("", "claude-opus-5-5", 0, 0, "end_turn", 0);
            }
        };
    }
}

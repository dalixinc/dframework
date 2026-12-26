package com.dframework.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiModel;
import com.dframework.core.ai.AiModelList;
import com.dframework.core.ai.AiPrompt;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Runs the real SDK code path against a local fake of the Messages API, so no
 * API key, network or money is needed.
 */
class ClaudeAssistantTest {

    private static final AiPrompt PROMPT = new AiPrompt("Explain DNS.", "Explain this dig result.");

    private HttpServer server;
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> betaHeader = new AtomicReference<>();

    private final Preferences preferences = Preferences.userRoot().node("com/dframework/ai-test-" + UUID.randomUUID());

    /** Two models as the Models API lists them: one that takes effort, and one that doesn't. */
    private static final String MODELS = "{\"data\":[" + model("claude-sonnet-5-6", "Claude Sonnet 5.6", true) + ","
            + model("claude-haiku-4-5", "Claude Haiku 4.5", false)
            + "],\"has_more\":false,\"first_id\":\"claude-sonnet-5-6\",\"last_id\":\"claude-haiku-4-5\"}";

    private static String model(String id, String name, boolean effort) {
        String can = "{\"supported\":" + effort + "}";
        return "{\"type\":\"model\",\"id\":\"" + id + "\",\"display_name\":\"" + name
                + "\",\"created_at\":\"2026-01-01T00:00:00Z\",\"capabilities\":{\"effort\":{\"supported\":" + effort
                + ",\"low\":" + can + ",\"medium\":" + can + ",\"high\":" + can + ",\"max\":" + can + "}}}";
    }

    /** Has the server answer GET /v1/models. */
    private void listModels(int status, String body) {
        server.createContext("/v1/models", exchange -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
    }

    @AfterEach
    void forgetTheChoice() throws Exception {
        preferences.removeNode();
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    /** Serves one canned response to POST /v1/messages and records what was sent. */
    private ClaudeAssistant assistantAgainst(int status, String contentType, String body, long delayBetweenEventsMs)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/messages", exchange -> respond(exchange, status, contentType, body, delayBetweenEventsMs));
        server.start();
        var client = AnthropicOkHttpClient.builder()
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .apiKey("test-key")
                .maxRetries(0)
                .build();
        return new ClaudeAssistant(client, "", preferences);
    }

    private void respond(HttpExchange exchange, int status, String contentType, String body, long delayMs) throws IOException {
        requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        betaHeader.set(exchange.getRequestHeaders().getFirst("anthropic-beta"));
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, 0);
        try (OutputStream out = exchange.getResponseBody()) {
            for (String event : body.split("(?<=\\n\\n)")) {
                out.write(event.getBytes(StandardCharsets.UTF_8));
                out.flush();
                if (delayMs > 0) {
                    try {
                        Thread.sleep(delayMs);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        } catch (IOException clientWentAway) {
            // expected when the request is cancelled
        }
    }

    private static String sse(String type, String json) {
        return "event: " + type + "\ndata: " + json + "\n\n";
    }

    private static String streamOf(String stopReason, String... texts) {
        StringBuilder s = new StringBuilder();
        s.append(sse("message_start", """
                {"type":"message_start","message":{"id":"msg_test","type":"message","role":"assistant",\
                "model":"claude-opus-5-5","content":[],"stop_reason":null,"stop_sequence":null,\
                "usage":{"input_tokens":321,"output_tokens":1}}}"""));
        s.append(sse("content_block_start", """
                {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}"""));
        for (String text : texts) {
            s.append(sse("content_block_delta", "{\"type\":\"content_block_delta\",\"index\":0,"
                    + "\"delta\":{\"type\":\"text_delta\",\"text\":\"" + text + "\"}}"));
        }
        s.append(sse("content_block_stop", "{\"type\":\"content_block_stop\",\"index\":0}"));
        s.append(sse("message_delta", "{\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"" + stopReason
                + "\",\"stop_sequence\":null},\"usage\":{\"output_tokens\":42}}"));
        s.append(sse("message_stop", "{\"type\":\"message_stop\"}"));
        return s.toString();
    }

    @Test
    void streamsTheAnswerAndReportsUsage() throws Exception {
        ClaudeAssistant claude = assistantAgainst(200, "text/event-stream",
                streamOf("end_turn", "gmail.com has ", "five mail servers."), 0);
        List<String> pieces = new ArrayList<>();

        AiAnswer answer = claude.ask(PROMPT, pieces::add);

        assertThat(pieces).containsExactly("gmail.com has ", "five mail servers.");
        assertThat(answer.text()).isEqualTo("gmail.com has five mail servers.");
        assertThat(answer.model()).isEqualTo("claude-opus-5-5");
        assertThat(answer.inputTokens()).isEqualTo(321);
        assertThat(answer.outputTokens()).isEqualTo(42);
        assertThat(answer.stopReason()).isEqualTo("end_turn");
    }

    @Test
    void sendsTheModelPromptEffortAndFallbackSettings() throws Exception {
        ClaudeAssistant claude = assistantAgainst(200, "text/event-stream", streamOf("end_turn", "ok"), 0);

        claude.ask(PROMPT, text -> { });

        assertThat(requestBody.get()).contains(
                "\"model\":\"claude-opus-5-5\"",
                "\"stream\":true",
                "\"system\":\"Explain DNS.\"",
                "Explain this dig result.",
                "\"effort\":\"medium\"",
                "\"fallbacks\":\"default\"");
        assertThat(betaHeader.get()).contains("server-side-fallback-2026-07-01");
    }

    @Test
    void offersTheModelsTheKeyCanUse() throws Exception {
        ClaudeAssistant claude = assistantAgainst(200, "text/event-stream", streamOf("end_turn", "ok"), 0);
        listModels(200, MODELS);

        assertThat(claude.modelChoice()).containsSame(claude);
        assertThat(claude.chosen()).isEqualTo(ClaudeAssistant.DEFAULT_MODEL);
        AiModelList list = claude.load();
        assertThat(list.problem()).isEmpty();
        assertThat(list.models()).containsExactly(new AiModel("claude-sonnet-5-6", "Claude Sonnet 5.6"),
                new AiModel("claude-haiku-4-5", "Claude Haiku 4.5"));
    }

    @Test
    void theChosenModelIsSentAndRemembered() throws Exception {
        ClaudeAssistant claude = assistantAgainst(200, "text/event-stream", streamOf("end_turn", "ok"), 0);
        listModels(200, MODELS);

        claude.choose("claude-sonnet-5-6");
        claude.ask(PROMPT, text -> { });

        assertThat(requestBody.get()).contains("\"model\":\"claude-sonnet-5-6\"", "\"effort\":\"medium\"");
        assertThat(new ClaudeAssistant(null, "", preferences).model()).isEqualTo("claude-sonnet-5-6");
    }

    @Test
    void effortIsLeftOutForAModelThatDoesntTakeIt() throws Exception {
        ClaudeAssistant claude = assistantAgainst(200, "text/event-stream", streamOf("end_turn", "ok"), 0);
        listModels(200, MODELS);

        claude.choose("claude-haiku-4-5");
        claude.ask(PROMPT, text -> { });   // without the Model row having loaded the list first

        assertThat(requestBody.get()).contains("\"model\":\"claude-haiku-4-5\"").doesNotContain("effort");
    }

    @Test
    void theSystemPropertyHoldsUntilTheUserChooses() {
        preferences.put(ClaudeAssistant.MODEL_KEY, "claude-sonnet-5-6");
        ClaudeAssistant claude = new ClaudeAssistant(null, "claude-opus-5-6", preferences);

        assertThat(claude.model()).isEqualTo("claude-opus-5-6");
        claude.choose("claude-haiku-5-5");
        assertThat(claude.model()).isEqualTo("claude-haiku-5-5");
    }

    @Test
    void aListThatCantBeLoadedGivesAShortOneAndSaysWhy() throws Exception {
        ClaudeAssistant claude = assistantAgainst(200, "text/event-stream", streamOf("end_turn", "ok"), 0);
        listModels(401, "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"no\"}}");

        AiModelList list = claude.load();

        assertThat(list.models()).isEqualTo(ClaudeAssistant.BUILT_IN);
        assertThat(list.problem()).get().asString().contains("Anthropic answered 401");
    }

    @Test
    void anUnknownModelSaysToChooseAnother() throws Exception {
        ClaudeAssistant claude = assistantAgainst(404, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"not_found_error\",\"message\":\"model: gone\"}}", 0);

        assertThatThrownBy(() -> claude.ask(PROMPT, text -> { })).hasMessageContaining("Choose another in the Model list");
    }

    @Test
    void aRefusalIsReportedAsSuch() throws Exception {
        ClaudeAssistant claude = assistantAgainst(200, "text/event-stream", streamOf("refusal"), 0);

        assertThatThrownBy(() -> claude.ask(PROMPT, text -> { }))
                .isInstanceOfSatisfying(AiException.class, e -> assertThat(e.kind()).isEqualTo(AiException.Kind.REFUSED));
    }

    @Test
    void aRejectedKeyBecomesAFriendlyUnauthorizedError() throws Exception {
        ClaudeAssistant claude = assistantAgainst(401, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"invalid x-api-key\"}}", 0);

        assertThatThrownBy(() -> claude.ask(PROMPT, text -> { }))
                .isInstanceOfSatisfying(AiException.class, e -> {
                    assertThat(e.kind()).isEqualTo(AiException.Kind.UNAUTHORIZED);
                    assertThat(e.getMessage()).contains("ANTHROPIC_API_KEY");
                });
    }

    @Test
    void rateLimitingIsReportedAsSuch() throws Exception {
        ClaudeAssistant claude = assistantAgainst(429, "application/json",
                "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\",\"message\":\"slow down\"}}", 0);

        assertThatThrownBy(() -> claude.ask(PROMPT, text -> { }))
                .isInstanceOfSatisfying(AiException.class, e -> assertThat(e.kind()).isEqualTo(AiException.Kind.RATE_LIMITED));
    }

    @Test
    void interruptingStopsTheRequestPromptlyEvenWhenNoTextArrives() throws Exception {
        // One event every 2 seconds, as during a long silent think.
        ClaudeAssistant claude = assistantAgainst(200, "text/event-stream",
                streamOf("end_turn", "a", "b", "c", "d", "e"), 2_000);
        AtomicReference<Throwable> outcome = new AtomicReference<>();
        Thread caller = new Thread(() -> {
            try {
                claude.ask(PROMPT, text -> { });
            } catch (Throwable t) {
                outcome.set(t);
            }
        });
        caller.start();
        Thread.sleep(600);

        long start = System.nanoTime();
        caller.interrupt();
        caller.join(5_000);

        assertThat(caller.isAlive()).isFalse();
        assertThat((System.nanoTime() - start) / 1_000_000).as("ms to stop").isLessThan(1_500);
        assertThat(outcome.get()).isInstanceOfSatisfying(AiException.class,
                e -> assertThat(e.kind()).isEqualTo(AiException.Kind.CANCELLED));
    }

    @Test
    void isFoundOnTheClasspathWhenOpenRouterIsntSetUp() {
        assertThat(AiAssistant.discover()).get().isInstanceOf(AutoAssistant.class);
        String openRouterKey = System.getenv(OpenRouterAssistant.KEY_VARIABLE);
        if (openRouterKey == null || openRouterKey.isBlank()) {
            assertThat(((AutoAssistant) AiAssistant.discover().get()).chosen()).isInstanceOf(ClaudeAssistant.class);
        }
    }

    @Test
    void withoutCredentialsItExplainsHowToSetUpAndSendsNothing() throws Exception {
        if (ClaudeAssistant.hasCredentials()) {
            return;   // this machine has a key; nothing to check
        }
        ClaudeAssistant claude = new ClaudeAssistant();

        assertThat(claude.setupHint()).get().asString().contains("ANTHROPIC_API_KEY");
        assertThat(claude.modelChoice()).as("no Model row without a key").isEmpty();
        assertThatThrownBy(() -> claude.ask(PROMPT, text -> { }))
                .isInstanceOfSatisfying(AiException.class, e -> assertThat(e.kind()).isEqualTo(AiException.Kind.NOT_CONFIGURED));
    }
}

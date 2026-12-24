package com.dframework.ai;

import java.io.IOException;
import java.net.URI;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.BadRequestException;
import com.anthropic.errors.NotFoundException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.RawMessageStreamEvent;
import com.anthropic.models.messages.StopReason;
import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiModel;
import com.dframework.core.ai.AiModelChoice;
import com.dframework.core.ai.AiModelList;
import com.dframework.core.ai.AiPrompt;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;

/**
 * An {@link AiAssistant} that sends the prompt through
 * <a href="https://openrouter.ai">OpenRouter</a>, which passes it to the
 * company whose model the user chose.
 *
 * <ul>
 * <li><b>Key:</b> the {@code OPENROUTER_API_KEY} environment variable. It is
 * only ever sent to OpenRouter, as a bearer token, and is not stored, logged or
 * shown.
 * <li><b>Requests:</b> the Anthropic Java SDK, pointed at OpenRouter's
 * Anthropic-style Messages API ({@code https://openrouter.ai/api}). Anthropic's
 * beta options, such as its server-side fallback, aren't sent: OpenRouter's
 * {@code fallbacks} means something else.
 * <li><b>Models:</b> OpenRouter's public list
 * ({@code https://openrouter.ai/api/v1/models}, no key needed), without the
 * {@code :batch} entries. If it can't be loaded, a short built-in list.
 * <li><b>Choice:</b> remembered in the user's preferences, under
 * {@code com/dframework/ai}, key {@value #MODEL_KEY}.
 * </ul>
 */
public final class OpenRouterAssistant implements AiAssistant, AiModelChoice {

    /** The environment variable the key is read from. */
    public static final String KEY_VARIABLE = "OPENROUTER_API_KEY";

    /** The model used until the user chooses another. */
    public static final String DEFAULT_MODEL = "anthropic/claude-opus-5.5";

    /** Where requests go; the SDK adds {@code /v1/messages}. */
    public static final String API_BASE = "https://openrouter.ai/api";

    /** OpenRouter's public list of models. */
    public static final URI MODELS = URI.create("https://openrouter.ai/api/v1/models");

    /** The preference key the chosen model is remembered under. */
    public static final String MODEL_KEY = "openrouter.model";

    /** Shown when the full list can't be loaded. Model ids change, so this is only a starting point. */
    static final List<AiModel> BUILT_IN = List.of(
            new AiModel(DEFAULT_MODEL, "Anthropic: Claude Opus 5.5"),
            new AiModel("anthropic/claude-opus-5.6", "Anthropic: Claude Opus 5.6"),
            new AiModel("anthropic/claude-sonnet-5.6", "Anthropic: Claude Sonnet 5.6"),
            new AiModel("deepseek/deepseek-v4.1-flash-1214", "DeepSeek: DeepSeek V4.1 Flash 1214"),
            new AiModel("google/gemini-4-neon", "Google: Gemini 4 Neon"),
            new AiModel("meta-llama/llama-4-maverick", "Meta: Llama 4 Maverick"),
            new AiModel("mistralai/mistral-large-4-0", "Mistral: Mistral Large 4"),
            new AiModel("openai/gpt-6.2-astra", "OpenAI: GPT-6.2 Astra"),
            new AiModel("x-ai/grok-4.7", "SpaceXSI: Grok 4.7"));

    private static final long MAX_TOKENS = 64_000L;
    private static final int MAX_LIST_BYTES = 16 * 1024 * 1024;

    private static final ScheduledExecutorService WATCHDOG = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "dframework-openrouter-cancel-watchdog");
        t.setDaemon(true);
        return t;
    });

    private final String key;
    private final String apiBase;
    private final URI models;
    private final Preferences preferences;
    private volatile AnthropicClient client;
    private volatile AiModelList loaded;

    /** Reads the key from {@value #KEY_VARIABLE}; remembers the model in the user's preferences. */
    public OpenRouterAssistant() {
        this(System.getenv(KEY_VARIABLE), API_BASE, MODELS, Preferences.userRoot().node("com/dframework/ai"));
    }

    /** For tests: a fake server on this computer, and preferences of their own. */
    OpenRouterAssistant(String key, String apiBase, URI models, Preferences preferences) {
        this.key = key == null ? "" : key.strip();
        this.apiBase = apiBase;
        this.models = models;
        this.preferences = preferences;
    }

    /** Whether a key is set, so this assistant can be used. */
    boolean hasKey() {
        return !key.isEmpty();
    }

    @Override
    public String name() {
        return "OpenRouter";
    }

    @Override
    public String model() {
        return chosen();
    }

    @Override
    public String provider() {
        return "OpenRouter";
    }

    @Override
    public Optional<String> gateway() {
        return Optional.of("OpenRouter");
    }

    @Override
    public Optional<AiModelChoice> modelChoice() {
        return Optional.of(this);
    }

    @Override
    public Optional<String> setupHint() {
        return hasKey() ? Optional.empty() : Optional.of(
                "To use OpenRouter, set the " + KEY_VARIABLE + " environment variable to your OpenRouter key"
                + " and restart the application.");
    }

    @Override
    public String chosen() {
        String id = preferences.get(MODEL_KEY, DEFAULT_MODEL);
        return id.isBlank() ? DEFAULT_MODEL : id;
    }

    @Override
    public void choose(String id) {
        if (id != null && !id.isBlank()) {
            preferences.put(MODEL_KEY, id.strip());
            try {
                preferences.flush();
            } catch (java.util.prefs.BackingStoreException e) {
                // Still chosen for this run; it just may not be remembered.
            }
        }
    }

    @Override
    public AiModelList load() {
        AiModelList list = loaded;
        if (list == null) {
            synchronized (this) {
                if (loaded == null) {
                    loaded = fetch();
                }
                list = loaded;
            }
        }
        return list;
    }

    private AiModelList fetch() {
        String host = models.getHost();
        // HttpURLConnection, not java.net.http: it is in java.base, so an App Deck started on the module path
        // has it even when nothing else asks for Java's newer HTTP client.
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) models.toURL().openConnection();
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(20_000);
            connection.setInstanceFollowRedirects(true);
            // The list is public, so the key isn't sent with it.
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            if (status != 200) {
                return builtIn(host + " answered " + status);
            }
            byte[] body;
            try (InputStream in = connection.getInputStream()) {
                body = in.readNBytes(MAX_LIST_BYTES + 1);
            }
            if (body.length > MAX_LIST_BYTES) {
                return builtIn(host + " sent more than expected");
            }
            List<AiModel> parsed = parse(new String(body, StandardCharsets.UTF_8));
            return parsed.isEmpty() ? builtIn(host + " listed no models") : new AiModelList(parsed, Optional.empty());
        } catch (JsonException | ClassCastException e) {
            return builtIn(host + " sent a list that couldn't be read");
        } catch (IOException e) {
            return builtIn("no answer from " + host);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** The models in OpenRouter's list, without {@code :batch} entries, sorted by id so each company's are together. */
    static List<AiModel> parse(String json) throws JsonException {
        Object data = ((Map<?, ?>) Json.parse(json)).get("data");
        List<AiModel> found = new ArrayList<>();
        if (data instanceof List<?> entries) {
            for (Object entry : entries) {
                if (entry instanceof Map<?, ?> model && model.get("id") instanceof String id && !id.isBlank()
                        && !id.endsWith(":batch")) {
                    found.add(new AiModel(id, model.get("name") instanceof String name ? name : null));
                }
            }
        }
        found.sort(Comparator.comparing(m -> m.id().toLowerCase(Locale.ROOT)));
        return found;
    }

    private static AiModelList builtIn(String why) {
        return new AiModelList(BUILT_IN, Optional.of("The full model list couldn't be loaded (" + why
                + "), so only a short built-in list is shown."));
    }

    @Override
    public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) throws AiException {
        Optional<String> hint = setupHint();
        if (hint.isPresent()) {
            throw new AiException(AiException.Kind.NOT_CONFIGURED, hint.get(), null);
        }
        String model = chosen();
        MessageCreateParams params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(MAX_TOKENS)
                .system(prompt.system())
                .addUserMessage(prompt.user())
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.MEDIUM).build())
                .build();

        long start = System.nanoTime();
        StringBuilder text = new StringBuilder();
        Usage usage = new Usage(model);
        Thread caller = Thread.currentThread();
        try {
            StreamResponse<RawMessageStreamEvent> stream = client().messages().createStreaming(params);
            // As in ClaudeAssistant: the watchdog closes the connection as soon as Stop is pressed,
            // even while no events are arriving.
            ScheduledFuture<?> watchdog = WATCHDOG.scheduleAtFixedRate(() -> {
                if (caller.isInterrupted()) {
                    stream.close();
                }
            }, 200, 200, TimeUnit.MILLISECONDS);
            try {
                read(stream, onText, text, usage);
            } finally {
                watchdog.cancel(false);
                stream.close();
            }
            if (caller.isInterrupted()) {
                throw new AiException(AiException.Kind.CANCELLED, "Stopped.", null);
            }
        } catch (UnauthorizedException e) {
            throw failure(AiException.Kind.UNAUTHORIZED,
                    "OpenRouter rejected the key. Check " + KEY_VARIABLE + " and try again.", e);
        } catch (PermissionDeniedException e) {
            throw failure(AiException.Kind.UNAUTHORIZED,
                    "OpenRouter refused the request: " + e.getMessage(), e);
        } catch (NotFoundException e) {
            throw failure(AiException.Kind.OTHER, unknownModel(model), e);
        } catch (BadRequestException e) {
            boolean aboutTheModel = String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT).contains("model");
            throw failure(AiException.Kind.OTHER,
                    aboutTheModel ? unknownModel(model) : "OpenRouter couldn't take the request: " + e.getMessage(), e);
        } catch (RateLimitException e) {
            throw failure(AiException.Kind.RATE_LIMITED,
                    "OpenRouter is busy (rate limited). Wait a moment and try again.", e);
        } catch (AnthropicServiceException e) {
            if (e.statusCode() == 402) {
                throw failure(AiException.Kind.OTHER, "OpenRouter says the account has no credit left."
                        + " Add credit at openrouter.ai, then try again.", e);
            }
            throw failure(AiException.Kind.OTHER, "OpenRouter returned an error: " + e.getMessage(), e);
        } catch (AnthropicIoException e) {
            if (caller.isInterrupted()) {
                throw new AiException(AiException.Kind.CANCELLED, "Stopped.", null);
            }
            throw failure(AiException.Kind.NETWORK,
                    "Couldn't reach OpenRouter. Check the internet connection and try again.", e);
        } catch (RuntimeException e) {
            if (caller.isInterrupted()) {
                throw new AiException(AiException.Kind.CANCELLED, "Stopped.", null);
            }
            throw failure(AiException.Kind.OTHER, "Something went wrong talking to OpenRouter: " + e, e);
        }
        if ("refusal".equals(usage.stopReason)) {
            throw new AiException(AiException.Kind.REFUSED, "The model declined to explain this result.", null);
        }
        return new AiAnswer(text.toString(), usage.model, usage.inputTokens, usage.outputTokens, usage.stopReason,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
    }

    private static String unknownModel(String model) {
        return "OpenRouter doesn't know the model \"" + model + "\". Choose another in the Model list.";
    }

    /**
     * A failure whose message never holds the key, even if a server sent it back. When the cause's own message
     * holds it, the cause is left off too.
     */
    private AiException failure(AiException.Kind kind, String message, Throwable cause) {
        boolean leaks = cause != null && String.valueOf(cause.getMessage()).contains(key);
        return new AiException(kind, scrub(message), leaks ? null : cause);
    }

    /** {@code text} with the key, if it appears, replaced. */
    String scrub(String text) {
        return key.isEmpty() || text == null ? text : text.replace(key, "[key hidden]");
    }

    private static final class Usage {
        String model;
        long inputTokens;
        long outputTokens;
        String stopReason;

        Usage(String model) {
            this.model = model;
        }
    }

    private static void read(StreamResponse<RawMessageStreamEvent> stream, Consumer<String> onText,
            StringBuilder text, Usage usage) {
        var events = stream.stream().iterator();
        while (events.hasNext()) {
            RawMessageStreamEvent event = events.next();
            if (event.messageStart().isPresent()) {
                var message = event.messageStart().get().message();
                usage.model = message.model().asString();
                usage.inputTokens = message.usage().inputTokens();
            }
            event.contentBlockDelta()
                    .flatMap(delta -> delta.delta().text())
                    .ifPresent(delta -> {
                        text.append(delta.text());
                        onText.accept(delta.text());
                    });
            if (event.messageDelta().isPresent()) {
                var delta = event.messageDelta().get();
                usage.outputTokens = delta.usage().outputTokens();
                usage.stopReason = delta.delta().stopReason().map(StopReason::asString).orElse(usage.stopReason);
            }
        }
    }

    private AnthropicClient client() {
        AnthropicClient c = client;
        if (c == null) {
            synchronized (this) {
                if (client == null) {
                    // Not fromEnv(): only the OpenRouter key is sent, never an Anthropic credential from the environment.
                    client = AnthropicOkHttpClient.builder()
                            .baseUrl(apiBase)
                            .authToken(key)
                            .build();
                }
                c = client;
            }
        }
        return c;
    }
}

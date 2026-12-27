package com.dframework.ai;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.core.RequestOptions;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.NotFoundException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaRawMessageStreamEvent;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.models.ModelInfo;
import com.anthropic.models.models.ModelListParams;
import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiModel;
import com.dframework.core.ai.AiModelChoice;
import com.dframework.core.ai.AiModelList;
import com.dframework.core.ai.AiPrompt;

/**
 * An {@link AiAssistant} backed by Claude, through the Anthropic Java SDK.
 *
 * <ul>
 * <li><b>Credentials:</b> the SDK's usual ones, normally the
 * {@code ANTHROPIC_API_KEY} environment variable, or a profile from
 * {@code ant auth login}.
 * <li><b>Model:</b> the one the user chose, remembered in their preferences
 * under {@code com/dframework/ai}, key {@value #MODEL_KEY}; Claude Opus 5.5
 * ({@code claude-opus-5-5}) until then. The system property
 * {@code dframework.ai.model} starts the application with another.
 * <li><b>Models offered:</b> those the Models API lists for this key. If it
 * can't be loaded, a short built-in list.
 * <li><b>Effort:</b> medium, which suits short explanations; left out for a
 * model the Models API says doesn't take it.
 * <li><b>Refusals:</b> uses the API's server-side fallback, so a request
 * declined by a safety classifier is retried on a suitable model instead of
 * failing.
 * </ul>
 */
public final class ClaudeAssistant implements AiAssistant, AiModelChoice {

    /** The model used until the user chooses another, unless {@code dframework.ai.model} says otherwise. */
    public static final String DEFAULT_MODEL = "claude-opus-5-5";

    /** The preference key the chosen model is remembered under. */
    public static final String MODEL_KEY = "claude.model";

    /** Shown when the key's own list can't be loaded. All of them take the effort setting. */
    static final List<AiModel> BUILT_IN = List.of(
            new AiModel("claude-fable-5-2", "Claude Fable 5.2"),
            new AiModel("claude-opus-5-6", "Claude Opus 5.6"),
            new AiModel(DEFAULT_MODEL, "Claude Opus 5.5"),
            new AiModel("claude-sonnet-5-6", "Claude Sonnet 5.6"),
            new AiModel("claude-haiku-5-5", "Claude Haiku 5.5"));

    private static final Duration LIST_TIMEOUT = Duration.ofSeconds(20);
    private static final long MAX_TOKENS = 64_000L;
    private static final String FALLBACK_BETA = "server-side-fallback-2026-07-01";

    /** Watches for Stop; one shared daemon thread is plenty. */
    private static final ScheduledExecutorService WATCHDOG = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "dframework-ai-cancel-watchdog");
        t.setDaemon(true);
        return t;
    });

    /** What {@code dframework.ai.model} says, or blank. It holds until the user chooses a model. */
    private final String startWith;
    private final Preferences preferences;
    private final boolean clientSupplied;
    /** Models the Models API says don't take medium effort: sending it to them is an error. */
    private final Set<String> withoutEffort = ConcurrentHashMap.newKeySet();
    private volatile boolean userChose;
    private volatile AnthropicClient client;
    private volatile AiModelList loaded;

    /** Uses the SDK's usual credentials; found by {@link AiAssistant#discover()}. */
    public ClaudeAssistant() {
        this.startWith = System.getProperty("dframework.ai.model", "").strip();
        this.preferences = Preferences.userRoot().node("com/dframework/ai");
        this.clientSupplied = false;
    }

    /** For tests: a client pointed at a test server, what the system property would say, and preferences of their own. */
    ClaudeAssistant(AnthropicClient client, String startWith, Preferences preferences) {
        this.startWith = startWith;
        this.preferences = preferences;
        this.client = client;
        this.clientSupplied = true;
    }

    @Override
    public String name() {
        return "Claude";
    }

    @Override
    public String model() {
        return chosen();
    }

    @Override
    public String provider() {
        return "Anthropic";
    }

    /** A choice once there's a key: without one there is no list to load, and nothing to choose for. */
    @Override
    public Optional<AiModelChoice> modelChoice() {
        return setupHint().isPresent() ? Optional.empty() : Optional.of(this);
    }

    @Override
    public String chosen() {
        if (!startWith.isEmpty() && !userChose) {
            return startWith;
        }
        String id = preferences.get(MODEL_KEY, DEFAULT_MODEL);
        return id.isBlank() ? DEFAULT_MODEL : id;
    }

    @Override
    public void choose(String id) {
        if (id != null && !id.isBlank()) {
            preferences.put(MODEL_KEY, id.strip());
            userChose = true;
            try {
                preferences.flush();
            } catch (BackingStoreException e) {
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
        try {
            List<AiModel> found = new ArrayList<>();
            RequestOptions options = RequestOptions.builder().timeout(LIST_TIMEOUT).build();
            for (ModelInfo model : client().models().list(ModelListParams.none(), options).autoPager()) {
                found.add(new AiModel(model.id(), model.displayName()));
                if (!takesMediumEffort(model)) {
                    withoutEffort.add(model.id());
                }
            }
            return found.isEmpty() ? builtIn("Anthropic listed no models") : new AiModelList(found, Optional.empty());
        } catch (AnthropicServiceException e) {
            return builtIn("Anthropic answered " + e.statusCode());
        } catch (AnthropicIoException e) {
            return builtIn("no answer from Anthropic");
        } catch (AiException | RuntimeException e) {
            return builtIn("Anthropic's list couldn't be read");
        }
    }

    /** Whether the model takes medium effort; yes if the list doesn't say. */
    private static boolean takesMediumEffort(ModelInfo model) {
        try {
            return model.capabilities()
                    .map(can -> can.effort().supported() && can.effort().medium().supported())
                    .orElse(true);
        } catch (RuntimeException notSaid) {
            return true;
        }
    }

    private static AiModelList builtIn(String why) {
        return new AiModelList(BUILT_IN, Optional.of("The full model list couldn't be loaded (" + why
                + "), so only a short built-in list is shown."));
    }

    @Override
    public Optional<String> setupHint() {
        return clientSupplied || hasCredentials() ? Optional.empty() : Optional.of(
                "To use Claude, set the ANTHROPIC_API_KEY environment variable (or run \"ant auth login\")"
                + " and restart the application. Get a key at https://platform.claude.com (Settings, API keys).");
    }

    @Override
    public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) throws AiException {
        Optional<String> hint = setupHint();
        if (hint.isPresent()) {
            throw new AiException(AiException.Kind.NOT_CONFIGURED, hint.get(), null);
        }
        String model = chosen();
        if (!DEFAULT_MODEL.equals(model)) {
            load();   // says whether the model takes effort; the Model row has normally loaded it already
        }
        MessageCreateParams.Builder request = MessageCreateParams.builder()
                .model(model)
                .maxTokens(MAX_TOKENS)
                .system(prompt.system())
                .addUserMessage(prompt.user())
                // If a safety classifier declines, let the API retry on a suitable model. A model with none runs alone.
                .addBeta(FALLBACK_BETA)
                .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"));
        if (!withoutEffort.contains(model)) {
            request.outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).build());
        }
        MessageCreateParams params = request.build();

        long start = System.nanoTime();
        StringBuilder text = new StringBuilder();
        Usage usage = new Usage(model);
        Thread caller = Thread.currentThread();
        try {
            StreamResponse<BetaRawMessageStreamEvent> stream = client().beta().messages().createStreaming(params);
            // While Claude thinks there may be no events for a while, so an interrupt check
            // between events isn't enough: the watchdog closes the connection (from its own
            // thread, which is why this isn't try-with-resources) as soon as Stop is pressed.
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
        } catch (UnauthorizedException | PermissionDeniedException e) {
            throw new AiException(AiException.Kind.UNAUTHORIZED,
                    "Claude rejected the API key. Check ANTHROPIC_API_KEY and try again.", e);
        } catch (NotFoundException e) {
            throw new AiException(AiException.Kind.OTHER,
                    "Anthropic doesn't know the model \"" + model + "\". Choose another in the Model list.", e);
        } catch (RateLimitException e) {
            throw new AiException(AiException.Kind.RATE_LIMITED,
                    "Claude is busy (rate limited). Wait a moment and try again.", e);
        } catch (AnthropicServiceException e) {
            throw new AiException(AiException.Kind.OTHER, "Claude returned an error: " + e.getMessage(), e);
        } catch (AnthropicIoException e) {
            if (caller.isInterrupted()) {
                throw new AiException(AiException.Kind.CANCELLED, "Stopped.", e);
            }
            throw new AiException(AiException.Kind.NETWORK,
                    "Couldn't reach Claude. Check the internet connection and try again.", e);
        } catch (RuntimeException e) {
            // Closing the stream mid-read surfaces as some runtime exception from the HTTP layer.
            if (caller.isInterrupted()) {
                throw new AiException(AiException.Kind.CANCELLED, "Stopped.", e);
            }
            throw new AiException(AiException.Kind.OTHER, "Something went wrong talking to Claude: " + e, e);
        }
        if ("refusal".equals(usage.stopReason)) {
            throw new AiException(AiException.Kind.REFUSED, "Claude declined to explain this result.", null);
        }
        return new AiAnswer(text.toString(), usage.model, usage.inputTokens, usage.outputTokens, usage.stopReason,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
    }

    /** Running totals from the stream's events. */
    private static final class Usage {
        String model;
        long inputTokens;
        long outputTokens;
        String stopReason;

        Usage(String model) {
            this.model = model;
        }
    }

    private static void read(StreamResponse<BetaRawMessageStreamEvent> stream, Consumer<String> onText,
            StringBuilder text, Usage usage) {
        var events = stream.stream().iterator();
        while (events.hasNext()) {
            BetaRawMessageStreamEvent event = events.next();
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
                usage.stopReason = delta.delta().stopReason().map(BetaStopReason::asString).orElse(usage.stopReason);
            }
        }
    }

    private AnthropicClient client() throws AiException {
        AnthropicClient c = client;
        if (c == null) {
            synchronized (this) {
                if (client == null) {
                    try {
                        client = AnthropicOkHttpClient.fromEnv();
                    } catch (RuntimeException e) {
                        throw new AiException(AiException.Kind.NOT_CONFIGURED,
                                "Claude isn't set up: " + e.getMessage(), e);
                    }
                }
                c = client;
            }
        }
        return c;
    }

    /**
     * Whether any credential source the SDK reads is present: an API key or
     * token, a named profile, workload identity federation, or a stored
     * {@code ant auth login} profile.
     */
    static boolean hasCredentials() {
        for (String variable : new String[] {"ANTHROPIC_API_KEY", "ANTHROPIC_AUTH_TOKEN", "ANTHROPIC_PROFILE",
                "ANTHROPIC_FEDERATION_RULE_ID"}) {
            String value = System.getenv(variable);
            if (value != null && !value.isBlank()) {
                return true;
            }
        }
        return Files.isDirectory(Path.of(System.getProperty("user.home"), ".config", "anthropic"));
    }
}

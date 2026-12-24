package com.dframework.core.ai;

import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What an "AI explanation" pane says and records, apart from drawing it: the
 * disclosure, the footer, and the {@code "explain"} audit entry. The Swing and
 * JavaFX explain panes both use it, so they tell the user the same things
 * about where their data goes.
 *
 * <p>Use one per explanation: {@link #ExplainReport(String, AiAssistant, AiPrompt)}
 * when it starts, then exactly one of {@link #answered}, {@link #cancelled} or
 * {@link #failed}, then record {@link #details()}.
 */
public final class ExplainReport {

    /** The audit action for an explanation. */
    public static final String ACTION = "explain";

    /** What the pane shows after a failure: text for the answer area, and the footer. */
    public record Failure(String message, String footer) {
    }

    private final Map<String, Object> details = new LinkedHashMap<>();
    private final String through;

    /** Starts the record of explaining {@code command} by sending {@code prompt} to {@code ai}. */
    public ExplainReport(String command, AiAssistant ai, AiPrompt prompt) {
        details.put("command", command);
        details.put("assistant", ai.name());
        details.put("model", ai.model());
        ai.gateway().ifPresent(gateway -> details.put("gateway", gateway));
        through = ai.gateway().map(gateway -> " through " + gateway).orElse("");
        details.put("promptChars", prompt.system().length() + prompt.user().length());
    }

    /**
     * "Claude (claude-opus-5-5). Explaining sends the command and its output to Anthropic." Through a gateway, short
     * enough for one line: "Explaining sends the command and its output to OpenRouter, for anthropic/claude-opus-5.5."
     */
    public static String disclosure(AiAssistant ai) {
        return ai.gateway().isPresent()
                ? "Explaining sends the command and its output to " + ai.provider() + ", for " + ai.model() + "."
                : ai.name() + " (" + ai.model() + "). Explaining sends the command and its output to " + ai.provider() + ".";
    }

    /**
     * What the pane shows before anything is explained: how to start, or what to set up first. Through a gateway it
     * also says that the gateway passes the prompt on to the model's company.
     */
    public static String idle(AiAssistant ai) {
        return ai.setupHint().orElseGet(() -> ai.gateway()
                .map(gateway -> "Run a command, then press \"Explain with AI\" to have the chosen model explain the"
                        + " result in plain English. The command and its output go to " + gateway
                        + ", which passes them to the company that makes the model.")
                .orElse("Run a command, then press \"Explain with AI\" to have " + ai.name()
                        + " explain the result in plain English."));
    }

    /** The footer while waiting for the answer. */
    public static String asking(AiAssistant ai) {
        return "Asking " + ai.name() + "…";
    }

    /** The title of the section showing exactly what was sent. */
    public static String sentTitle(AiAssistant ai) {
        return "What was sent to " + ai.name();
    }

    /** Records the answer; returns the footer: model, tokens and time. */
    public String answered(AiAnswer answer) {
        details.put("outcome", "ok");
        details.put("answeredBy", answer.model());
        details.put("inputTokens", answer.inputTokens());
        details.put("outputTokens", answer.outputTokens());
        details.put("durationMs", answer.durationMs());
        NumberFormat n = NumberFormat.getIntegerInstance();
        return "Answered by " + answer.model() + through + "  ·  " + n.format(answer.inputTokens()) + " tokens in, "
                + n.format(answer.outputTokens()) + " out  ·  " + String.format("%.1f s", answer.durationMs() / 1000.0);
    }

    /** Records that the user stopped it; returns the footer. */
    public String cancelled() {
        details.put("outcome", "cancelled");
        return "Stopped.";
    }

    /** Records why it failed; returns what to show. */
    public Failure failed(Throwable cause) {
        String message = cause instanceof AiException e ? e.getMessage() : String.valueOf(cause);
        AiException.Kind kind = cause instanceof AiException e ? e.kind() : AiException.Kind.OTHER;
        details.put("outcome", kind.name().toLowerCase());
        details.put("error", message);
        return new Failure(message, kind == AiException.Kind.CANCELLED ? "Stopped." : "No explanation: " + message);
    }

    /** The audit details, to record under {@link #ACTION}. */
    public Map<String, Object> details() {
        return details;
    }
}

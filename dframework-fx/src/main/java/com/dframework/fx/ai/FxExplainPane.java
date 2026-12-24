package com.dframework.fx.ai;

import java.util.Objects;
import java.util.prefs.Preferences;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiPrompt;
import com.dframework.core.ai.ExplainReport;
import com.dframework.core.audit.AuditLog;
import com.dframework.fx.layout.DCollapsiblePane;

/**
 * Shows an AI assistant's explanation of a result as it streams in, with
 * exactly what was sent, and records each explanation in the audit log. The
 * JavaFX twin of Swing's {@code DExplainPane}; both take their wording and
 * audit details from {@link ExplainReport}, so they tell the user the same
 * things about where their data goes. For an assistant that offers a choice of
 * models, such as OpenRouter, a Model dropdown sits at the top, with a box that
 * narrows it as you type.
 *
 * <pre>{@code
 * FxExplainPane explain = new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences());
 * explain.explain("dig example.com A", prompt);
 * }</pre>
 */
public class FxExplainPane extends BorderPane {

    private final AiAssistant ai;
    private final AuditLog log;
    private final String source;
    private final TextArea answer = new TextArea();
    private final TextArea sent = new TextArea();
    private final Label footer = new Label();
    private final Label disclosure;
    private final ModelPicker picker;
    private final ReadOnlyBooleanWrapper running = new ReadOnlyBooleanWrapper(this, "running");
    private Task<AiAnswer> task;

    /**
     * @param ai          the assistant to ask
     * @param log         where each explanation is recorded
     * @param source      the audit source, usually the plugin id
     * @param preferences where to remember whether "What was sent" is open; may be {@code null}
     */
    public FxExplainPane(AiAssistant ai, AuditLog log, String source, Preferences preferences) {
        this.ai = Objects.requireNonNull(ai, "ai");
        this.log = Objects.requireNonNull(log, "log");
        this.source = Objects.requireNonNull(source, "source");
        setPadding(new Insets(8));

        disclosure = new Label(ExplainReport.disclosure(ai));
        disclosure.setOpacity(0.65);
        disclosure.setWrapText(true);
        // An assistant that offers many models, such as OpenRouter, gets a Model row above the disclosure.
        picker = ai.modelChoice().map(choice -> new ModelPicker(choice,
                () -> disclosure.setText(ExplainReport.disclosure(ai)))).orElse(null);
        VBox north = picker == null ? new VBox(disclosure) : new VBox(4, picker, disclosure);
        BorderPane.setMargin(north, new Insets(0, 0, 6, 0));
        setTop(north);

        answer.setEditable(false);
        answer.setWrapText(true);
        answer.setText(ExplainReport.idle(ai));
        answer.setAccessibleText("AI explanation");
        setCenter(answer);

        sent.setEditable(false);
        sent.setWrapText(true);
        sent.setStyle("-fx-font-family: monospace;");
        sent.setPrefRowCount(8);
        DCollapsiblePane sentPane = new DCollapsiblePane(ExplainReport.sentTitle(ai), sent, false);
        if (preferences != null) {
            sentPane.rememberState(preferences, "explain.sent.expanded");
        }
        footer.setOpacity(0.65);
        VBox south = new VBox(4, sentPane, footer);
        BorderPane.setMargin(south, new Insets(6, 0, 0, 0));
        setBottom(south);
    }

    /** Whether an explanation is being fetched. */
    public ReadOnlyBooleanProperty runningProperty() {
        return running.getReadOnlyProperty();
    }

    public boolean isRunning() {
        return running.get();
    }

    /** The assistant used. */
    public AiAssistant getAssistant() {
        return ai;
    }

    /** Shows a message in place of an explanation, e.g. why there's nothing to explain. */
    public void showMessage(String message) {
        answer.setText(message);
        footer.setText("");
    }

    /** The explanation as shown so far. */
    public String getAnswerText() {
        return answer.getText();
    }

    /** The footer: who answered and what it cost, or why there's no answer. */
    public String getFooterText() {
        return footer.getText();
    }

    /**
     * Asks the assistant to explain something. Call on the JavaFX thread.
     *
     * @param command what produced the result, recorded in the audit entry
     * @param prompt  what to send
     */
    public void explain(String command, AiPrompt prompt) {
        if (task != null) {
            return;
        }
        if (ai.setupHint().isPresent()) {
            showMessage(ai.setupHint().get());   // nothing is sent, so there is nothing to audit
            return;
        }
        sent.setText(prompt.describe());
        answer.setText("");
        footer.setText(ExplainReport.asking(ai));
        ExplainReport report = new ExplainReport(command, ai, prompt);

        Task<AiAnswer> current = new Task<>() {
            @Override
            protected AiAnswer call() throws Exception {
                return ai.ask(prompt, text -> Platform.runLater(() -> {
                    if (!isCancelled()) {
                        answer.appendText(text);
                    }
                }));
            }
        };
        current.setOnSucceeded(e -> {
            answer.positionCaret(0);
            footer.setText(report.answered(current.getValue()));
            done(report);
        });
        current.setOnCancelled(e -> {
            footer.setText(report.cancelled());
            done(report);
        });
        current.setOnFailed(e -> {
            ExplainReport.Failure failure = report.failed(current.getException());
            answer.appendText((answer.getText().isEmpty() ? "" : "\n\n") + failure.message());
            footer.setText(failure.footer());
            done(report);
        });
        task = current;
        running.set(true);
        if (picker != null) {
            picker.setDisable(true);
        }
        Thread thread = new Thread(current, "dframework-explain");
        thread.setDaemon(true);
        thread.start();
    }

    /** The line saying where the data goes. */
    public String getDisclosureText() {
        return disclosure.getText();
    }

    /** The Model row, when the assistant offers a choice of models. */
    ModelPicker modelPicker() {
        return picker;
    }

    /** Stops the explanation in progress, if any. */
    public void cancel() {
        if (task != null) {
            task.cancel(true);
        }
    }

    private void done(ExplainReport report) {
        task = null;
        log.record(source, ExplainReport.ACTION, report.details());
        running.set(false);
        if (picker != null) {
            picker.setDisable(false);
        }
    }
}

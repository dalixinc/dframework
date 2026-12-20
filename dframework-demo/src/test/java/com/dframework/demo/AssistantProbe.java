package com.dframework.demo;

import java.util.Optional;

import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiPrompt;

/**
 * Started by {@link AppDeckExportTest} on only an export's jars: finds the assistant as an App Deck would, and asks
 * it something with ANTHROPIC_BASE_URL pointed at a closed port on this computer. Nothing leaves the computer; the
 * question only fails to connect, which shows the SDK and everything it needs are in the export. A missing class
 * would fail differently.
 */
public final class AssistantProbe {

    private AssistantProbe() {
    }

    public static void main(String[] args) {
        Optional<AiAssistant> assistant = AiAssistant.discover();
        if (assistant.isEmpty()) {
            System.out.println("No assistant found");
            System.exit(1);
        }
        System.out.println("Found " + assistant.get().name());
        try {
            assistant.get().ask(new AiPrompt("Say hello.", "Hello"), text -> { });
            System.out.println("It answered, which it can't have");
            System.exit(1);
        } catch (AiException e) {
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof LinkageError) {
                    System.out.println("Missing from the export: " + cause);
                    System.exit(1);
                }
            }
            System.out.println("Couldn't connect, as expected: " + e.kind());
        }
    }
}

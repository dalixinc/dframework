package com.dframework.office.recovery;

import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.Map;

/**
 * A copy that nobody has open.
 *
 * @param path     the copy itself
 * @param state    whether it can be opened, as far as its start says
 * @param program  what can open it, or empty if that can't be read
 * @param name     what the work is called
 * @param original the work's own file, or null if it had none
 * @param when     when that had last been changed, as far as was known, or null
 * @param made     when the copy was made
 * @param details  what else was remembered
 */
public record Found(Path path, State state, String program, String name, Path original, FileTime when, Instant made, Map<?, ?> details) {

    public enum State {
        GOOD,
        /** From a version of this program that keeps them in another way. */
        OTHER_VERSION,
        DAMAGED
    }

    /** What to say before saving over the original. */
    public static final String CHANGED = "The original has changed since this work was opened from it. Saving over it would lose those changes. Save As keeps both.";
    /** What to say if the original is open beside it. */
    public static final String OPEN_TOO = "The original is open in another tab. Save this one under another name, or close that tab first.";

    /** What to say about the original when this is opened, or nothing. */
    public String differs() {
        return gone() ? "The original isn't where it was. Use Save As to choose where to save this."
                : changedSince() ? "The original has changed since this work was opened from it. It's still as it was. To keep both, use Save As." : "";
    }

    /** Whether the work's own file is different from when it was opened or saved there. */
    public boolean changedSince() {
        return original != null && !gone() && when != null && !when.equals(Recovery.when(original));
    }

    /** Whether the work's own file isn't there any more. */
    public boolean gone() {
        return original != null && Recovery.when(original) == null;
    }
}

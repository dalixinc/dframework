package com.dframework.office.recovery;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Some work as it is at one moment. It's written later, on another thread, so nothing it refers to may change.
 *
 * @param program  what can open it
 * @param name     what it's called
 * @param file     its own file, or null if it has none yet
 * @param when     when that file had last been changed, as far as is known, or null
 * @param state    the work itself. Two copies with the same one hold the same work
 * @param details  what else to remember, as {@link com.dframework.core.json.Json} can write it
 * @param contents writes the work
 */
public record Copy(String program, String name, Path file, FileTime when, Object state, Supplier<Map<String, Object>> details, Contents contents) {

    /** What writes the work. */
    @FunctionalInterface
    public interface Contents {
        void to(OutputStream out) throws IOException;
    }

    boolean same(Copy other) {
        return other != null && state == other.state && name.equals(other.name) && Objects.equals(file, other.file) && Objects.equals(when, other.when);
    }
}

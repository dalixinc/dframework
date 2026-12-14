package com.dframework.core.json;

import java.io.Serial;

/** Text that isn't JSON, with where it went wrong, counted from 1. */
public final class JsonException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int line;
    private final int column;

    JsonException(String problem, int line, int column) {
        super("Line " + line + ", character " + column + ": " + problem);
        this.line = line;
        this.column = column;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }
}

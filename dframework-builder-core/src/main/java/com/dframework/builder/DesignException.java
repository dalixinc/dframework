package com.dframework.builder;

import java.io.Serial;

/** A design file that can't be read, or saved, said plainly. */
public final class DesignException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    public DesignException(String message) {
        super(message);
    }

    public DesignException(String message, Throwable cause) {
        super(message, cause);
    }
}

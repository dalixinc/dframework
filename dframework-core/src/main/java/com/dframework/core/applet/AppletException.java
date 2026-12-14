package com.dframework.core.applet;

import java.io.Serial;

/** An applet's file that can't be used. The message says what's wrong and where, for whoever wrote it. */
public final class AppletException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    public AppletException(String message) {
        super(message);
    }

    AppletException(String message, Throwable cause) {
        super(message, cause);
    }
}

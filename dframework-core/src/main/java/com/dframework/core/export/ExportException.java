package com.dframework.core.export;

import com.dframework.core.applet.AppletCheck;
import java.util.List;

/** An export that couldn't be made, and why, in words to show as they are. Nothing was left at the chosen place. */
public final class ExportException extends Exception {

    private static final long serialVersionUID = 1L;

    /** The App Deck's problems, when that's why: the screens show them on the Problems tab. */
    private final transient List<AppletCheck.Problem> problems;

    public ExportException(String message) {
        this(message, List.of(), null);
    }

    public ExportException(String message, Throwable cause) {
        this(message, List.of(), cause);
    }

    public ExportException(String message, List<AppletCheck.Problem> problems) {
        this(message, problems, null);
    }

    private ExportException(String message, List<AppletCheck.Problem> problems, Throwable cause) {
        super(message, cause);
        this.problems = List.copyOf(problems);
    }

    /** The App Deck's problems, if they stopped it; otherwise empty. */
    public List<AppletCheck.Problem> problems() {
        return problems;
    }
}

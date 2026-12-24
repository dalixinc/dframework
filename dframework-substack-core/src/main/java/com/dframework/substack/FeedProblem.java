package com.dframework.substack;

import java.io.Serial;

/** Why a feed couldn't be read or added, in a sentence the reader can act on. */
public final class FeedProblem extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    public FeedProblem(String message) {
        super(message);
    }

    public FeedProblem(String message, Throwable cause) {
        super(message, cause);
    }
}

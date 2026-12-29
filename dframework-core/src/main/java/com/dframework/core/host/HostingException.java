package com.dframework.core.host;

import java.io.IOException;

/** Why an App Deck can't start in hosted mode, in words for whoever set it up. */
public final class HostingException extends IOException {

    private static final long serialVersionUID = 1L;

    public HostingException(String why) {
        super(why);
    }

    public HostingException(String why, Throwable cause) {
        super(why, cause);
    }
}

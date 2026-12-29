package com.dframework.core.login;

/** Something about a login that can't be done, and why, in words for the person who asked. */
public class LoginException extends Exception {

    private static final long serialVersionUID = 1L;

    public LoginException(String why) {
        super(why);
    }

    public LoginException(String why, Throwable cause) {
        super(why, cause);
    }
}

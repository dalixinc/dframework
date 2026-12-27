package com.dframework.dvisualiser;

/** Why an equation can't be read, in words to show beside it. */
public final class EquationException extends Exception {

    private static final long serialVersionUID = 1L;

    EquationException(String message) {
        super(message);
    }
}

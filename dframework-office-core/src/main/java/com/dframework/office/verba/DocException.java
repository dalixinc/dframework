package com.dframework.office.verba;

import java.io.IOException;

/** A file or a picture that can't be used, with a message for the person who chose it. */
public class DocException extends IOException {

    private static final long serialVersionUID = 1L;

    public DocException(String message) {
        super(message);
    }

    public DocException(String message, Throwable cause) {
        super(message, cause);
    }
}

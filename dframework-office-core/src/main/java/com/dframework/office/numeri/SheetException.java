package com.dframework.office.numeri;

import java.io.IOException;

/** Something that can't be done, or a file that can't be used, with a message for the person who asked. */
public class SheetException extends IOException {

    private static final long serialVersionUID = 1L;

    public SheetException(String message) {
        super(message);
    }

    public SheetException(String message, Throwable cause) {
        super(message, cause);
    }
}

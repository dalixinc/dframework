package com.dframework.dpaint;

/** Something that can't be done to a picture. Its message says why, in words for the screen. */
public class PaintException extends Exception {

    private static final long serialVersionUID = 1L;

    public PaintException(String message) {
        super(message);
    }
}

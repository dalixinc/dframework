package com.dframework.serve;

import java.time.Instant;

/**
 * One request the D Server answered.
 *
 * @param time       when it arrived
 * @param client     the address it came from
 * @param method     such as GET or HEAD
 * @param path       the path asked for, as sent (it can be anything: it comes from the network)
 * @param status     the HTTP status sent back, such as 200 or 404
 * @param bytes      the size of the response body, or -1 if unknown
 * @param durationMs how long it took to answer
 */
public record ServeRequest(Instant time, String client, String method, String path, int status, long bytes,
        long durationMs) {

    /** "200 OK", "404 Not Found" and so on, for the statuses the file server sends. */
    public String statusText() {
        return status + switch (status) {
            case 200 -> " OK";
            case 301 -> " Moved";
            case 304 -> " Not Modified";
            case 400 -> " Bad Request";
            case 403 -> " Forbidden";
            case 404 -> " Not Found";
            case 405 -> " Method Not Allowed";
            case 500 -> " Server Error";
            case 501 -> " Not Implemented";
            default -> "";
        };
    }

    /** Whether the server answered with an error (4xx or 5xx). */
    public boolean failed() {
        return status >= 400;
    }
}

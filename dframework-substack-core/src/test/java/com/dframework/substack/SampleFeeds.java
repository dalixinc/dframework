package com.dframework.substack;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

/** Saved, made-up feeds in place of the web: two publications, and a web page that isn't a feed. */
final class SampleFeeds implements FeedSource {

    static final URI NOTES = URI.create("https://sample-notes.substack.com/feed");
    static final URI LETTERS = URI.create("https://www.sample-letters.example/feed");
    static final URI MISSING = URI.create("https://no-such-sample.substack.com/feed");
    static final URI PAGE = URI.create("https://a-web-page.example/feed");

    final Map<URI, byte[]> answers = new HashMap<>();
    int fetches;

    SampleFeeds() {
        answers.put(NOTES, bytes("sample-notes.xml"));
        answers.put(LETTERS, bytes("sample-letters.xml"));
        answers.put(PAGE, bytes("not-a-feed.html"));
    }

    static byte[] bytes(String name) {
        try (InputStream in = SampleFeeds.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("no sample " + name);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public byte[] fetch(URI feed) throws FeedProblem {
        fetches++;
        byte[] b = answers.get(feed);
        if (b == null) {
            throw new FeedProblem("Nothing is published at " + feed + " (404). Check the publication's address.");
        }
        return b;
    }
}

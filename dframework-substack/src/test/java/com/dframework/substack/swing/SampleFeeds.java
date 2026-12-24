package com.dframework.substack.swing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import com.dframework.substack.FeedProblem;
import com.dframework.substack.FeedSource;

/** The engine's saved, made-up feeds in place of the web (the build says where they are). */
final class SampleFeeds implements FeedSource {

    static final URI NOTES = URI.create("https://sample-notes.substack.com/feed");
    static final URI LETTERS = URI.create("https://www.sample-letters.example/feed");

    private final Map<URI, byte[]> answers = new HashMap<>();
    volatile int fetches;

    SampleFeeds() {
        answers.put(NOTES, bytes("sample-notes.xml"));
        answers.put(LETTERS, bytes("sample-letters.xml"));
        answers.put(URI.create("https://a-web-page.example/feed"), bytes("not-a-feed.html"));
    }

    private static byte[] bytes(String name) {
        try {
            return Files.readAllBytes(Path.of(System.getProperty("substack.samples"), name));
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

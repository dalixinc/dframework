package com.dframework.substack;

import java.net.URI;

/** Where feeds come from: the web, or, in tests, saved sample feeds. */
@FunctionalInterface
public interface FeedSource {

    /**
     * What {@code feed} answers.
     *
     * @throws FeedProblem with a plain message if nothing usable came back
     */
    byte[] fetch(URI feed) throws FeedProblem;

    /** The feed, read: fetched, then parsed. */
    default Feed read(URI feed) throws FeedProblem {
        return FeedParser.parse(fetch(feed), feed);
    }
}

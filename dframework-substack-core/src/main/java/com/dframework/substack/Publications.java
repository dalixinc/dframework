package com.dframework.substack;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

/**
 * The publications the reader has added, which of them are hidden, the posts last read from their feeds, and the
 * subject filter. Hiding a publication is a filter here only: nothing is changed on Substack. Not thread-safe: use
 * it from the screen's own thread, and fetch feeds elsewhere with {@link FeedSource}.
 *
 * <p>It's remembered in the plugin's own settings: {@value #PUBLICATIONS} holds one line a publication, its feed's
 * address and name with a tab between, and {@value #HIDDEN} one feed address a line.
 */
public final class Publications {

    /** Setting: the publications added, one "feed address, tab, name" a line. */
    public static final String PUBLICATIONS = "publications";

    /** Setting: the hidden publications' feed addresses, one a line. */
    public static final String HIDDEN = "hidden";

    /** A publication in the list. */
    public record Publication(URI feed, String name, boolean hidden) {
    }

    private final Map<URI, Publication> list = new LinkedHashMap<>();
    private final Map<URI, Feed> feeds = new HashMap<>();
    private final Map<URI, String> problems = new HashMap<>();
    private String subject = "";

    /** An empty list. */
    public Publications() {
    }

    /** The list as it was saved in {@code node}, without posts until the feeds are read. */
    public static Publications load(Preferences node) {
        Publications p = new Publications();
        List<String> hidden = node.get(HIDDEN, "").lines().map(String::strip).toList();
        for (String line : node.get(PUBLICATIONS, "").lines().toList()) {
            int tab = line.indexOf('\t');
            String address = (tab < 0 ? line : line.substring(0, tab)).strip();
            String name = tab < 0 ? "" : line.substring(tab + 1).strip();
            try {
                URI feed = FeedAddress.feedUri(address);
                p.list.putIfAbsent(feed, new Publication(feed, name.isEmpty() ? feed.getHost() : name,
                        hidden.contains(feed.toString())));
            } catch (FeedProblem unreadable) {
                // a line that isn't an address is dropped
            }
        }
        return p;
    }

    /** Remembers the list and which are hidden in {@code node}. */
    public void save(Preferences node) {
        StringBuilder added = new StringBuilder();
        StringBuilder hidden = new StringBuilder();
        for (Publication p : list.values()) {
            added.append(p.feed()).append('\t').append(p.name().replace('\t', ' ').replace('\n', ' ')).append('\n');
            if (p.hidden()) {
                hidden.append(p.feed()).append('\n');
            }
        }
        node.put(PUBLICATIONS, added.toString());
        node.put(HIDDEN, hidden.toString());
    }

    public List<Publication> list() {
        return List.copyOf(list.values());
    }

    public List<URI> feeds() {
        return List.copyOf(list.keySet());
    }

    public Optional<Publication> find(URI feed) {
        return Optional.ofNullable(list.get(feed));
    }

    /**
     * The feed address for {@code typed}, if it isn't in the list already.
     *
     * @throws FeedProblem if it isn't an address, or the publication is already there
     */
    public URI toAdd(String typed) throws FeedProblem {
        URI feed = FeedAddress.feedUri(typed);
        Publication there = list.get(feed);
        if (there != null) {
            throw new FeedProblem(there.name() + " is already in the list.");
        }
        return feed;
    }

    /** Adds a publication whose feed has been read, shown, with its posts. */
    public Publication add(Feed feed) {
        Publication p = new Publication(feed.uri(), feed.name(), false);
        list.put(feed.uri(), p);
        feeds.put(feed.uri(), feed);
        problems.remove(feed.uri());
        return p;
    }

    /** Takes a publication, and its posts, out of the list. */
    public boolean remove(URI feed) {
        feeds.remove(feed);
        problems.remove(feed);
        return list.remove(feed) != null;
    }

    /** Hides or shows a publication's posts. Here only: nothing changes on Substack. */
    public void setHidden(URI feed, boolean hidden) {
        Publication p = list.get(feed);
        if (p != null) {
            list.put(feed, new Publication(feed, p.name(), hidden));
        }
    }

    /** The posts just read from a feed in the list; its name follows the feed's. */
    public void update(Feed feed) {
        Publication p = list.get(feed.uri());
        if (p != null) {
            list.put(feed.uri(), new Publication(feed.uri(), feed.name(), p.hidden()));
            feeds.put(feed.uri(), feed);
            problems.remove(feed.uri());
        }
    }

    /** A feed in the list that couldn't be read this time; the posts read before are kept. */
    public void failed(URI feed, String problem) {
        if (list.containsKey(feed)) {
            problems.put(feed, problem);
        }
    }

    public Optional<String> problem(URI feed) {
        return Optional.ofNullable(problems.get(feed));
    }

    /** How many posts its feed gave, or empty if it hasn't been read yet. */
    public Optional<Integer> postCount(URI feed) {
        return Optional.ofNullable(feeds.get(feed)).map(f -> f.posts().size());
    }

    public String subject() {
        return subject;
    }

    /** Keeps only the posts with {@code s} in their title or text, capitals ignored; blank keeps every post. */
    public void setSubject(String s) {
        subject = s == null ? "" : s.strip();
    }

    public void clearSubject() {
        subject = "";
    }

    /** The posts of the publications that aren't hidden, matching the subject, newest first. */
    public List<Post> posts() {
        List<Post> out = new ArrayList<>();
        for (Publication p : list.values()) {
            Feed f = feeds.get(p.feed());
            if (!p.hidden() && f != null) {
                f.posts().stream().filter(post -> post.matches(subject)).forEach(out::add);
            }
        }
        out.sort(Comparator.comparing((Post post) -> post.published().orElse(Instant.MIN)).reversed());
        return out;
    }
}

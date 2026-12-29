package com.dframework.office.answers;

import com.dframework.office.verba.Desk;
import com.dframework.office.verba.DocFile.Kind;
import com.dframework.office.verba.PageSetup;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Answers in place of a person. */
public final class Answers implements Desk.Asks {
    public final Deque<Path> files = new ArrayDeque<>();
    public final Deque<Integer> choices = new ArrayDeque<>();
    public final Deque<Desk.Link> links = new ArrayDeque<>();
    public final Deque<PageSetup> pages = new ArrayDeque<>();
    public final List<String> said = new ArrayList<>();

    @Override
    public Path open() {
        return files.poll();
    }

    @Override
    public Path picture() {
        return files.poll();
    }

    @Override
    public Path saveAs(String name, Kind kind, Path in) {
        said.add("save as " + name);
        return files.poll();
    }

    @Override
    public Path saveAsPdf(String name, Path in) {
        said.add("save as " + name);
        return files.poll();
    }

    @Override
    public int choose(String title, String words, String... choices) {
        said.add(title);
        if (this.choices.isEmpty()) {
            throw new AssertionError("Nothing says how to answer: " + title + ": " + words);
        }
        return this.choices.poll();
    }

    @Override
    public Desk.Link link(Desk.Link now) {
        said.add("link " + now.words() + " to " + now.address());
        return links.poll();
    }

    @Override
    public PageSetup pageSetup(PageSetup now) {
        return pages.poll();
    }

    @Override
    public void problem(String title, String words) {
        said.add(title + ": " + words);
    }

    @Override
    public void note(String words) {
        if (!words.isEmpty()) {
            said.add(words);
        }
    }
}

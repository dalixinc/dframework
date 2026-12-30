package com.dframework.office.answers;

import com.dframework.office.numeri.Area;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookFile.Kind;
import com.dframework.office.numeri.BookPages;
import com.dframework.office.numeri.Csv;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.UnaryOperator;

/** Answers DNumeri in place of a person. */
public final class BookAnswers implements BookDesk.Asks {
    public final Deque<Path> files = new ArrayDeque<>();
    public final Deque<Integer> choices = new ArrayDeque<>();
    public final Deque<String> names = new ArrayDeque<>();
    public final Deque<BookPages.Setup> setups = new ArrayDeque<>();
    public final Deque<BookDesk.Sorting> sortings = new ArrayDeque<>();
    public final List<String> said = new ArrayList<>();
    /** What's changed in how a CSV file is read. Null doesn't open it. */
    public UnaryOperator<Csv.Form> csv = guess -> guess;

    @Override
    public Path open() {
        return files.poll();
    }

    @Override
    public Path saveAs(String name, Kind kind, Path folder) {
        said.add("save as " + name);
        return files.poll();
    }

    @Override
    public Path saveAsPdf(String name, Path folder) {
        said.add("save as " + name);
        return files.poll();
    }

    @Override
    public Csv.Form csv(String name, byte[] file, Csv.Form guess) {
        said.add("csv " + name);
        return csv.apply(guess);
    }

    @Override
    public int choose(String title, String words, String... these) {
        said.add(title + ": " + words);
        if (choices.isEmpty()) {
            throw new AssertionError("Nothing says how to answer: " + title + ": " + words);
        }
        return choices.poll();
    }

    @Override
    public String sheetName(String now) {
        return names.poll();
    }

    @Override
    public BookPages.Setup pageSetup(BookPages.Setup now) {
        return setups.poll();
    }

    @Override
    public BookDesk.Sorting sort(Area area, List<String> headings) {
        said.add("sort " + area.name() + " " + headings);
        return sortings.poll();
    }

    @Override
    public void problem(String title, String words) {
        said.add(title + ": " + words);
    }

    @Override
    public void note(String words) {
        said.add(words);
    }
}

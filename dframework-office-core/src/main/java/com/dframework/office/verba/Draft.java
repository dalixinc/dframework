package com.dframework.office.verba;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * A document that's being written: the document now, those before it for undo, and whether it's saved. A version's screen
 * shows it, and sends it each change. It isn't for more than one thread.
 */
public final class Draft {

    /** How far back undo goes, if there's the memory for it. */
    static final int MOST_STEPS = 1000;
    /** The most memory that undo uses, in bytes: less on a small computer. The oldest steps go first, and the newest never does. */
    private static final long MOST_MEMORY = Math.min(256L << 20, Runtime.getRuntime().maxMemory() / 8);

    /** The document, and what was selected in it. */
    public record Step(Doc doc, int from, int to) {
    }

    /** A step to go back to, and about how much memory it alone needs. */
    private record Held(Step step, long bytes) {
    }

    private final long most;
    private long held;
    private final Deque<Held> before = new ArrayDeque<>();
    private final Deque<Step> after = new ArrayDeque<>();
    private Step now;
    private Doc saved;
    /** Where the last typed character went, so that a word is undone at once; or -1. */
    private int typedTo = -1;

    public Draft(Doc doc) {
        this(doc, MOST_MEMORY);
    }

    Draft(Doc doc, long most) {
        this.most = most;
        this.now = new Step(doc, 0, 0);
        this.saved = doc;
    }

    public Doc doc() {
        return now.doc();
    }

    /** What's selected, or the same place twice. */
    public Step now() {
        return now;
    }

    public void select(int from, int to) {
        int most = doc().length();
        int a = Math.clamp(Math.min(from, to), 0, most);
        int b = Math.clamp(Math.max(from, to), 0, most);
        if (a != now.from() || b != now.to()) {
            typedTo = -1;
            now = new Step(doc(), a, b);
        }
    }

    /**
     * Makes a change that undo takes back.
     *
     * @param from what's selected after it
     */
    public void change(Doc next, int from, int to) {
        if (next.equals(doc())) {
            select(from, to);
            return;
        }
        remember(next);
        typedTo = -1;
        now = new Step(next, Math.clamp(from, 0, next.length()), Math.clamp(to, 0, next.length()));
    }

    private void remember(Doc next) {
        hold(now, next);
        after.clear();
        while (before.size() > MOST_STEPS || held > most && before.size() > 1) {
            held -= before.removeFirst().bytes();
        }
    }

    private void hold(Step step, Doc next) {
        long bytes = alone(step.doc(), next);
        before.addLast(new Held(step, bytes));
        held += bytes;
    }

    /** About how much memory a document needs that the one after it doesn't share: its list, and the paragraphs that changed. */
    private static long alone(Doc doc, Doc next) {
        List<Paragraph> old = doc.paragraphs();
        List<Paragraph> now = next.paragraphs();
        int same = 0;
        int least = Math.min(old.size(), now.size());
        while (same < least && old.get(same) == now.get(same)) {
            same++;
        }
        int end = 0;
        while (end < least - same && old.get(old.size() - 1 - end) == now.get(now.size() - 1 - end)) {
            end++;
        }
        Set<PictureData> still = Collections.newSetFromMap(new IdentityHashMap<>());
        now.subList(same, now.size() - end).forEach(each -> each.runs().forEach(run -> {
            if (run instanceof Run.Picture picture) {
                still.add(picture.data());
            }
        }));
        long bytes = 12L * old.size() + 200;
        for (Paragraph each : old.subList(same, old.size() - end)) {
            bytes += 100;
            for (Run run : each.runs()) {
                bytes += 100 + switch (run) {
                    case Run.Text text -> 2L * text.length();
                    case Run.Picture picture -> still.add(picture.data()) ? picture.data().shared().length : 0;
                };
            }
        }
        return bytes;
    }

    /** Types in place of what's selected. */
    public void type(String text) {
        type(text, doc().formatAt(now.from() == now.to() ? now.from() : now.from() + 1));
    }

    /** Types it formatted like this. A word that's typed a letter at a time is undone at once. */
    public void type(String text, CharFormat format) {
        int from = now.from();
        boolean goesOn = typedTo == from && now.to() == from && text.length() == 1 && !text.isBlank();
        Doc next = doc().replace(from, now.to(), text, format);
        if (!goesOn) {
            remember(next);
        }
        int end = from + text.length();
        now = new Step(next, end, end);
        typedTo = text.length() == 1 && !text.isBlank() ? end : -1;
    }

    /**
     * Ends the paragraph. After a heading comes normal text, and an item with nothing in it ends its list.
     */
    public void enter() {
        int from = now.from();
        int index = doc().paragraphAt(from);
        Paragraph paragraph = doc().paragraphs().get(index);
        if (from == now.to() && paragraph.runs().isEmpty() && paragraph.format().list() != null) {
            change(doc().listed(from, from, null), from, from);
            return;
        }
        boolean atEnd = now.to() == doc().start(doc().paragraphAt(now.to())) + doc().paragraphs().get(doc().paragraphAt(now.to())).length();
        CharFormat format = doc().formatAt(from);
        Doc next = doc().replace(from, now.to(), "\n", format);
        if (paragraph.style().heading() && atEnd) {
            next = next.styled(from + 1, from + 1, Style.NORMAL);
        }
        change(next, from + 1, from + 1);
    }

    /** Deletes what's selected, or the character before or after. */
    public void delete(boolean forward) {
        int from = now.from();
        int to = now.to();
        if (from == to) {
            String text = doc().text(Math.max(0, from - 2), Math.min(doc().length(), from + 2));
            int at = from - Math.max(0, from - 2);
            if (forward && at < text.length()) {
                to += Character.charCount(text.codePointAt(at));
            } else if (!forward && at > 0) {
                from -= Character.charCount(text.codePointBefore(at));
            }
        }
        if (from < to) {
            change(doc().replace(from, to, "", doc().formatAt(from)), from, from);
        }
    }

    /** Puts another document in place of what's selected, such as what's being pasted, or says why there isn't room for it. */
    public void put(Doc other) throws DocException {
        int end = now.from() + other.length();
        Doc next = doc().replace(now.from(), now.to(), other);
        DocFile.check(next);
        change(next, end, end);
    }

    public void format(UnaryOperator<CharFormat> change) {
        change(doc().format(now.from(), now.to(), change), now.from(), now.to());
    }

    public void setOut(UnaryOperator<ParaFormat> change) {
        change(doc().setOut(now.from(), now.to(), change), now.from(), now.to());
    }

    public boolean canUndo() {
        return !before.isEmpty();
    }

    public boolean canRedo() {
        return !after.isEmpty();
    }

    public void undo() {
        if (!before.isEmpty()) {
            after.addLast(now);
            Held last = before.removeLast();
            held -= last.bytes();
            now = last.step();
            typedTo = -1;
        }
    }

    public void redo() {
        if (!after.isEmpty()) {
            Step next = after.removeLast();
            hold(now, next.doc());
            now = next;
            typedTo = -1;
        }
    }

    /** Whether there's something that isn't saved. Undoing back to what was saved is saved. */
    public boolean changed() {
        return now.doc() != saved && !now.doc().equals(saved);
    }

    /** It isn't in a file, though nothing here has changed it: it came from a recovery copy. */
    void neverSaved() {
        saved = null;
    }

    /** What's there now is in a file. */
    public void saved() {
        saved = doc();
        typedTo = -1;
    }
}

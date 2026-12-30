package com.dframework.office.verba;

import com.dframework.office.verba.PageLayout.Place;
import com.dframework.office.verba.ParaFormat.ListItem;
import com.dframework.office.verba.ParaFormat.Mark;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Editing one document: the cursor, what's selected, and what each key and button does. A screen passes on keys and clicks,
 * and draws {@link #layout}. It isn't for more than one thread.
 */
public final class Editor {

    /** Where a key takes the cursor. */
    public enum Move { LEFT, RIGHT, WORD_LEFT, WORD_RIGHT, UP, DOWN, LINE_START, LINE_END, SCREEN_UP, SCREEN_DOWN, START, END }

    /** What's either on or off. */
    public enum Effect {
        BOLD, ITALIC, UNDERLINE, STRIKE;

        public boolean on(Look look) {
            return switch (this) {
                case BOLD -> look.bold();
                case ITALIC -> look.italic();
                case UNDERLINE -> look.underline();
                case STRIKE -> look.strike();
            };
        }

        Look with(Look look, boolean now) {
            return switch (this) {
                case BOLD -> look.withBold(now);
                case ITALIC -> look.withItalic(now);
                case UNDERLINE -> look.withUnderline(now);
                case STRIKE -> look.withStrike(now);
            };
        }
    }

    /** What the buttons show: how the text at the cursor is, or how the selected text starts. */
    public record Now(Style style, Look look, ParaFormat format, boolean selected, boolean canUndo, boolean canRedo) {
    }

    private final Draft draft;
    private final List<Runnable> watchers = new ArrayList<>();
    private Consumer<String> whenFull = why -> { };
    private PageLayout layout;
    private int anchor;
    private int caret;
    /** How far across the cursor wants to be, as it goes up and down past shorter lines. */
    private double goal = Double.NaN;
    /** How the next letter will be, if that was chosen with nothing selected. */
    private CharFormat typing;
    private Counts counts;
    private Doc counted;

    public Editor(Doc doc) {
        draft = new Draft(doc);
    }

    /** Runs this after every change, to the document or to what's selected. */
    public void onChange(Runnable watcher) {
        watchers.add(watcher);
    }

    private void changed() {
        watchers.forEach(Runnable::run);
    }

    public Doc doc() {
        return draft.doc();
    }

    /** The document on its pages, as it is now. */
    public PageLayout layout() {
        if (layout == null || layout.doc() != doc()) {
            layout = PageLayout.of(doc(), layout);
        }
        return layout;
    }

    public int caret() {
        return caret;
    }

    public int from() {
        return Math.min(anchor, caret);
    }

    public int to() {
        return Math.max(anchor, caret);
    }

    public boolean selected() {
        return anchor != caret;
    }

    public boolean unsaved() {
        return draft.changed();
    }

    void neverSaved() {
        draft.neverSaved();
        changed();
    }

    void saved() {
        draft.saved();
        changed();
    }

    public Now now() {
        int paragraph = doc().paragraphAt(from());
        Paragraph in = doc().paragraphs().get(paragraph);
        return new Now(in.style(), doc().styles().look(in.style(), format()), in.format(), selected(), draft.canUndo(), draft.canRedo());
    }

    /** How the text at the cursor is formatted, or how the selected text starts. */
    private CharFormat format() {
        if (typing != null) {
            return typing;
        }
        Run first = selected() ? doc().after(from()) : null;
        return first != null ? first.format() : doc().formatAt(from());
    }

    /** What's selected, or the whole document, counted. */
    public Counts counts() {
        if (selected()) {
            return Counts.of(doc().part(from(), to()));
        }
        if (counted != doc()) {
            counted = doc();
            counts = Counts.of(counted);
        }
        return counts;
    }

    // ---- moving -----------------------------------------------------------------------------

    /** Selects from one place to another, with the cursor at the second. */
    public void select(int from, int to) {
        put(from, to);
        goal = Double.NaN;
        changed();
    }

    private void put(int from, int to) {
        anchor = Math.clamp(from, 0, doc().length());
        caret = Math.clamp(to, 0, doc().length());
        typing = null;
        draft.select(anchor, caret);
    }

    public void selectAll() {
        select(0, doc().length());
    }

    /** @param height how high the screen is, in points, for going a screen at a time */
    public void move(Move move, boolean extend, double height) {
        if (!extend && selected() && (move == Move.LEFT || move == Move.RIGHT)) {
            int place = move == Move.LEFT ? from() : to();
            select(place, place);
            return;
        }
        PageLayout now = layout();
        boolean across = move == Move.UP || move == Move.DOWN || move == Move.SCREEN_UP || move == Move.SCREEN_DOWN;
        double x = !across ? Double.NaN : Double.isNaN(goal) ? now.caret(caret).x() : goal;
        int to = switch (move) {
            case LEFT -> now.beside(caret, false);
            case RIGHT -> now.beside(caret, true);
            case WORD_LEFT -> word(caret, false);
            case WORD_RIGHT -> word(caret, true);
            case UP -> now.vertical(caret, -1, x);
            case DOWN -> now.vertical(caret, 1, x);
            case LINE_START -> now.lineStart(caret);
            case LINE_END -> now.lineEnd(caret);
            case SCREEN_UP -> now.screen(caret, -height, x);
            case SCREEN_DOWN -> now.screen(caret, height, x);
            case START -> 0;
            case END -> doc().length();
        };
        put(extend ? anchor : to, to);
        goal = x;
        changed();
    }

    /** The start of the word before a place, or of the one after it. */
    private int word(int place, boolean forward) {
        int paragraph = doc().paragraphAt(place);
        int start = doc().start(paragraph);
        String text = doc().paragraphs().get(paragraph).text();
        int at = place - start;
        if (forward ? at == text.length() : at == 0) {
            return Math.clamp(place + (forward ? 1L : -1L), 0, doc().length());
        }
        BreakIterator words = BreakIterator.getWordInstance(Locale.ROOT);
        words.setText(text);
        do {
            at = forward ? words.following(at) : words.preceding(at);
        } while (at > 0 && at < text.length() && Character.isWhitespace(text.charAt(at)));
        return start + at;
    }

    /** Puts the cursor where a page was clicked. A picture that's clicked is selected. */
    public void click(int page, double x, double y, boolean extend) {
        int under = layout().under(page, x, y);
        if (!extend && under >= 0 && doc().after(under) instanceof Run.Picture) {
            select(under, under + 1);
            return;
        }
        int place = layout().at(page, x, y);
        select(extend ? anchor : place, place);
    }

    public void selectWord(int page, double x, double y) {
        int place = layout().at(page, x, y);
        int paragraph = doc().paragraphAt(place);
        int start = doc().start(paragraph);
        String text = doc().paragraphs().get(paragraph).text();
        BreakIterator words = BreakIterator.getWordInstance(Locale.ROOT);
        words.setText(text);
        int at = Math.min(place - start, Math.max(0, text.length() - 1));
        int end = text.isEmpty() ? 0 : words.following(at);
        select(start + (text.isEmpty() ? 0 : words.previous()), start + end);
    }

    public void selectParagraph(int page, double x, double y) {
        int paragraph = doc().paragraphAt(layout().at(page, x, y));
        select(doc().start(paragraph), doc().start(paragraph) + doc().paragraphs().get(paragraph).length());
    }

    public Place cursor() {
        return layout().caret(caret);
    }

    // ---- writing ----------------------------------------------------------------------------

    private void after() {
        anchor = draft.now().from();
        caret = draft.now().to();
        goal = Double.NaN;
        typing = null;
        changed();
    }

    /** Types some text, which can be more than a letter. */
    public void type(String text) {
        String clean = clean(text);
        if (clean.isEmpty() || full(clean)) {
            return;
        }
        draft.type(clean, format());
        after();
    }

    /** Text as a document can have it. Control characters mean things here, so they can't come from outside. */
    static String clean(String text) {
        StringBuilder clean = new StringBuilder(text.length());
        String lines = text.replace("\r\n", "\n").replace('\r', '\n').replace('\u2028', Run.LINE).replace('\u2029', '\n');
        for (int i = 0; i < lines.length(); i++) {
            char c = lines.charAt(i);
            if (c >= ' ' && c != Run.PICTURE && (c < 0x7F || c > 0x9F) || c == '\n' || c == '\t' || c == Run.LINE) {
                clean.append(c);
            }
        }
        return clean.toString();
    }

    /** Says so if there isn't room for this much more. */
    private boolean full(String more) {
        try {
            DocFile.fits(doc().length() + (long) more.length() - (to() - from()), doc().paragraphs().size() + more.chars().filter(c -> c == '\n').count());
            return false;
        } catch (DocException e) {
            whenFull.accept(e.getMessage());
            return true;
        }
    }

    /** Runs this with the reason when something can't be typed because the document is as long as it can be. */
    void whenFull(Consumer<String> say) {
        whenFull = say;
    }

    /** Ends the paragraph. */
    public void enter() {
        if (full("\n")) {
            return;
        }
        draft.enter();
        after();
    }

    /** Ends the line, but not the paragraph. */
    public void line() {
        type(String.valueOf(Run.LINE));
    }

    /** At the start of an item, one level further in or out. Anywhere else, a tab. */
    public void tab(boolean back) {
        int paragraph = doc().paragraphAt(from());
        boolean several = doc().paragraphAt(to()) > paragraph;
        if (several || back || doc().paragraphs().get(paragraph).format().list() != null && from() == doc().start(paragraph)) {
            indent(back ? -1 : 1);
        } else {
            type("\t");
        }
    }

    /** Deletes what's selected, or what's beside the cursor. At the start of an item, its mark goes first. */
    public void delete(boolean forward, boolean word) {
        if (!selected()) {
            int paragraph = doc().paragraphAt(caret);
            if (!forward && caret == doc().start(paragraph) && doc().paragraphs().get(paragraph).format().list() != null) {
                list(null);
                return;
            }
            int to = word ? word(caret, forward) : layout().beside(caret, forward);
            if (to == caret) {
                return;
            }
            draft.select(caret, to);
        }
        draft.delete(forward);
        after();
    }

    public void undo() {
        draft.undo();
        after();
    }

    public void redo() {
        draft.redo();
        after();
    }

    private void change(Doc next) {
        boolean forward = caret >= anchor;
        draft.change(next, from(), to());
        int from = draft.now().from();
        int to = draft.now().to();
        anchor = forward ? from : to;
        caret = forward ? to : from;
        goal = Double.NaN;
        changed();
    }

    // ---- copying and pasting ----------------------------------------------------------------

    /** What's selected, to copy. */
    public Doc copied() {
        return doc().part(from(), to());
    }

    /** Puts another document in place of what's selected. */
    public void put(Doc other) throws DocException {
        draft.put(other);
        after();
    }

    /** Pastes only the words, which look like those around them. */
    public void putPlain(String text) {
        String clean = clean(text);
        if (full(clean)) {
            return;
        }
        int end = from() + clean.length();
        draft.change(doc().replace(from(), to(), clean, format()), end, end);
        after();
    }

    // ---- how text looks ---------------------------------------------------------------------

    /** Changes how what's selected looks, or how what's typed next will. */
    public void look(UnaryOperator<Look> change) {
        if (selected()) {
            change(doc().relook(from(), to(), change));
            return;
        }
        Style style = now().style();
        CharFormat next = doc().styles().format(style, change.apply(doc().styles().look(style, format())));
        if (doc().paragraphs().get(doc().paragraphAt(caret)).runs().isEmpty()) {
            change(doc().relook(caret, caret, change));   // an empty paragraph remembers
        } else {
            typing = next;
            changed();
        }
    }

    /** Turns it off if all that's selected has it, and on otherwise. */
    public void toggle(Effect effect) {
        boolean on = selected() ? !all(effect::on) : !effect.on(now().look());
        look(each -> effect.with(each, on));
    }

    private boolean all(Predicate<Look> has) {
        for (Paragraph each : copied().paragraphs()) {
            for (Run run : each.runs()) {
                if (run instanceof Run.Text && !has.test(doc().styles().look(each.style(), run.format()))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** As the paragraph's style has it, with only the links kept. */
    public void plain() {
        if (selected()) {
            change(doc().format(from(), to(), format -> CharFormat.PLAIN.withLink(format.link())));
        } else {
            look(each -> doc().styles().look(now().style(), CharFormat.PLAIN));
        }
    }

    /** The link at the cursor, or that the selected text starts with. */
    public Optional<String> link() {
        Run after = doc().after(from());
        if (after != null && after.format().link() != null) {
            return Optional.of(after.format().link());
        }
        return Optional.ofNullable(selected() ? null : doc().formatAt(caret).link());
    }

    /** Selects all of the link that the cursor is in, if it's in one. */
    public void selectLink() {
        if (selected() || link().isEmpty()) {
            return;
        }
        String to = link().orElseThrow();
        int paragraph = doc().paragraphAt(caret);
        int at = doc().start(paragraph);
        int first = -1;
        for (Run run : doc().paragraphs().get(paragraph).runs()) {
            boolean in = to.equals(run.format().link());
            if (!in && first >= 0 && at > caret) {
                break;
            }
            first = in ? first < 0 ? at : first : -1;
            at += run.length();
            if (in && at > caret) {
                select(first, at);
            }
        }
    }

    /** Makes what's selected a link, or types these words as one, or takes the link off if there's nowhere to go. */
    public void link(String words, String to) throws DocException {
        if (to == null || to.isBlank()) {
            change(doc().format(from(), to(), format -> format.withLink(null)));
            return;
        }
        String whole = address(to);
        boolean same = selected() && words.equals(copied().text().replace(Run.LINE, ' '));
        if (same) {
            change(doc().format(from(), to(), format -> format.withLink(whole)));
            return;
        }
        String clean = clean(words.isBlank() ? to.strip() : words).replace('\n', ' ');
        if (full(clean)) {
            return;
        }
        int from = from();
        draft.change(doc().replace(from, to(), clean, format().withLink(whole)), from + clean.length(), from + clean.length());
        after();
    }

    /** What someone wrote as an address, as a link: example.com and me@example.com are what they look like. */
    static String address(String written) throws DocException {
        String tidy = written.strip();
        String whole = tidy.matches("(?i)[a-z][a-z0-9+.-]*:(?!\\d).*") ? tidy : tidy.matches("[^/\\s]+@[^/\\s]+") ? "mailto:" + tidy : "https://" + tidy;
        return CharFormat.allowed(whole).orElseThrow(() -> new DocException("A link can only go to a web page or an email address, such as "
                + "https://example.com or someone@example.com."));
    }

    // ---- how paragraphs are set out ---------------------------------------------------------

    /** The last place whose paragraph is part of what's selected: one that's only reached, at its very start, isn't. */
    private int last() {
        int to = to();
        return selected() && to == doc().start(doc().paragraphAt(to)) ? to - 1 : to;
    }

    public void style(Style style) {
        change(doc().styled(from(), last(), style));
    }

    public void setOut(UnaryOperator<ParaFormat> change) {
        change(doc().setOut(from(), last(), change));
    }

    /** Puts the paragraphs in a list with this mark, or takes them out of it if they're all in one, or if it's null. */
    public void list(Mark mark) {
        boolean already = mark != null && doc().paragraphs().subList(doc().paragraphAt(from()), doc().paragraphAt(last()) + 1).stream()
                .map(each -> each.format().list()).allMatch(item -> item != null && sameKind(item, mark));
        change(doc().listed(from(), last(), already ? null : mark));
    }

    private static boolean sameKind(ListItem item, Mark mark) {
        return (item.mark().count() == ParaFormat.Count.BULLET) == (mark.count() == ParaFormat.Count.BULLET);
    }

    public void indent(int levels) {
        change(doc().indented(from(), last(), levels));
    }

    public void page(PageSetup page) {
        change(doc().withPage(page));
    }

    // ---- pictures ---------------------------------------------------------------------------

    /** Puts a picture in place of what's selected, no wider than the page. */
    public void insert(PictureData data) throws DocException {
        Paragraph like = doc().paragraphs().get(doc().paragraphAt(from()));
        double room = Math.max(Run.Picture.LEAST, doc().page().textWidth() - like.format().left() - like.format().right());
        Run.Picture picture = Run.Picture.fitted(data, room);
        double high = Math.min(picture.height(), doc().page().textHeight() * 0.9);
        put(new Doc(doc().page(), doc().styles(), List.of(like.withRuns(List.of(picture.wide(picture.width() * high / picture.height()))))));
    }

    /** The picture that's selected, if that's all there is. */
    public Optional<Run.Picture> picture() {
        return to() - from() == 1 && doc().after(from()) instanceof Run.Picture picture ? Optional.of(picture) : Optional.empty();
    }

    /** Makes the selected picture this wide, in points, and keeps its shape. */
    public void resize(double width) {
        picture().ifPresent(picture -> change(doc().withPicture(from(), picture.wide(Math.clamp(width, 8, doc().page().textWidth())))));
    }

    // ---- finding ----------------------------------------------------------------------------

    /** Selects the next one, or the one before. Answers whether there is one. */
    public boolean find(Finder finder, boolean forward) {
        Optional<Finder.Found> found = forward ? finder.next(doc(), to()) : finder.previous(doc(), from());
        found.ifPresent(each -> select(each.from(), each.to()));
        return found.isPresent();
    }

    /** Replaces what's selected, if it's what's looked for, and finds the next. */
    public boolean replace(Finder finder, String with) {
        if (selected() && finder.all(copied()).equals(List.of(new Finder.Found(0, to() - from())))) {
            int from = from();
            int end = from + with.length();
            if (full(with)) {
                return true;
            }
            draft.change(doc().replace(from, to(), with, format()), end, end);
            after();
        }
        return find(finder, true);
    }

    /** Answers how many there were. */
    public int replaceAll(Finder finder, String with) {
        int count = finder.all(doc()).size();
        if (count > 0) {
            Doc next = finder.replaceAll(doc(), with);
            try {
                DocFile.check(next);
            } catch (DocException e) {
                whenFull.accept(e.getMessage());
                return 0;
            }
            int place = Math.min(from(), next.length());
            draft.change(next, place, place);
            after();
        }
        return count;
    }
}

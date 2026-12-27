package com.dframework.dscribbler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.prefs.Preferences;

/**
 * What's on the desk: the notebook, section and page chosen, and what's being typed on the page. The Swing and JavaFX
 * screens draw it, so both work the same way.
 *
 * <p>The page being typed is saved before anything else is shown. If it can't be saved, the {@link IOException} leaves
 * everything as it was, with the text still on the desk, so nothing typed is lost by moving on.
 */
public final class NotesDesk {

    /** How long after the last key the page is saved, in milliseconds. */
    public static final int SAVE_AFTER_MILLIS = 500;

    private static final String OPEN_KEY = "open.page";

    private final Notes notes;
    private final Preferences preferences;
    private Notebook notebook;
    private Section section;
    private Page page;
    private String title = "";
    private String body = "";

    /** @param preferences where the page last open is remembered */
    public NotesDesk(Notes notes, Preferences preferences) {
        this.notes = notes;
        this.preferences = preferences;
        String last = preferences.get(OPEN_KEY, "");
        for (Notebook n : notes.notebooks()) {
            for (Section s : n.sections()) {
                for (Page p : s.pages()) {
                    if (key(p).equals(last)) {
                        place(n, s, p);
                        return;
                    }
                }
            }
        }
        place(first(notes.notebooks()));
    }

    private String key(Page p) {
        return notes.folder().relativize(p.path()).toString().replace('\\', '/');
    }

    private static <T> T first(List<T> list) {
        return list.isEmpty() ? null : list.getFirst();
    }

    private void place(Notebook n) {
        place(n, n == null ? null : first(n.sections()));
    }

    private void place(Notebook n, Section s) {
        place(n, s, s == null ? null : first(s.pages()));
    }

    private void place(Notebook n, Section s, Page p) {
        notebook = n;
        section = s;
        page = p;
        title = p == null ? "" : p.name();
        body = p == null ? "" : p.body();
        if (p != null) {
            preferences.put(OPEN_KEY, key(p));
        }
    }

    public synchronized List<Notebook> notebooks() {
        return notes.notebooks();
    }

    public synchronized List<Section> sections() {
        return notebook == null ? List.of() : List.copyOf(notebook.sections());
    }

    public synchronized List<Page> pages() {
        return section == null ? List.of() : List.copyOf(section.pages());
    }

    /** The notebook chosen, or {@code null} when there are none. */
    public synchronized Notebook notebook() {
        return notebook;
    }

    /** The section chosen, or {@code null} when the notebook has none. */
    public synchronized Section section() {
        return section;
    }

    /** The page chosen, or {@code null} when the section has none. */
    public synchronized Page page() {
        return page;
    }

    /** The title as typed. */
    public synchronized String title() {
        return title;
    }

    /** The text as typed. */
    public synchronized String body() {
        return body;
    }

    /** Shows a notebook, a section or a page. */
    public synchronized void choose(Entry entry) throws IOException {
        if (entry == null || entry == notebook || entry == section || entry == page) {
            return;
        }
        save();
        show(entry);
    }

    private void show(Entry entry) {
        switch (entry) {
            case Notebook n -> place(n);
            case Section s -> place(s.notebook(), s);
            case Page p -> place(p.section().notebook(), p.section(), p);
        }
    }

    /** Takes what's typed so far; {@link #save} writes it. */
    public synchronized void type(String newTitle, String newBody) {
        if (page != null) {
            title = newTitle;
            body = newBody;
        }
    }

    /** Whether something typed isn't saved yet. */
    public synchronized boolean unsaved() {
        return page != null && !(Notes.cleanTitle(title).equals(page.name()) && body.equals(page.body()));
    }

    /** Saves the page, if it has changed. */
    public synchronized void save() throws IOException {
        if (unsaved()) {
            notes.save(page, title, body);
        }
    }

    /** The text cut at the pictures of the page chosen, for a screen to draw. */
    public synchronized List<Pictures.Piece> pieces(String text) {
        return page == null ? List.of(new Pictures.Piece(text, null)) : Pictures.pieces(Pictures.stem(page), text);
    }

    /** The file of a picture on the page chosen. It may have gone. */
    public synchronized Path picture(String name) {
        return notes.picture(page, name);
    }

    /**
     * Keeps a picture with the page chosen.
     *
     * @return what to put in the page's text for it
     */
    public synchronized String addPicture(byte[] data) throws IOException {
        if (page == null) {
            throw new IOException("There's no page to put it on.");
        }
        return Pictures.marker(notes.addPicture(page, data));
    }

    /**
     * Keeps the PNG, GIF and JPEG files among these with the page chosen, and leaves out any others.
     *
     * @return what to put in the page's text for them, a line each
     * @throws IOException if none of them is a PNG, GIF or JPEG, or one can't be read or kept
     */
    public synchronized String addPictures(List<Path> files) throws IOException {
        List<String> made = new ArrayList<>();
        for (Path file : files) {
            if (Files.isRegularFile(file) && file.getFileName().toString().matches("(?i).*\\.(png|gif|jpe?g|jfif)")) {
                made.add(addPicture(Files.readAllBytes(file)));
            }
        }
        if (made.isEmpty()) {
            throw new IOException("Only PNG, GIF and JPEG files can be pasted.");
        }
        return String.join("\n", made);
    }

    /** Text with pictures copied from any page, made ready to paste on the page chosen. */
    public synchronized String adopt(String text) throws IOException {
        return page == null ? "" : notes.adopt(page, text);
    }

    /** Saves the page as DScribbler closes, and deletes the files of pictures that were taken off their pages. */
    public synchronized void close() throws IOException {
        save();
        notes.tidy();
    }

    public synchronized void addNotebook(String name) throws IOException {
        save();
        Notebook made = notes.addNotebook(name);
        notes.addPage(notes.addSection(made, "Notes"));
        place(made);
    }

    /** Adds a section to the notebook chosen, with a blank page. */
    public synchronized void addSection(String name) throws IOException {
        if (notebook != null) {
            save();
            Section made = notes.addSection(notebook, name);
            notes.addPage(made);
            place(notebook, made);
        }
    }

    /** Adds a blank page to the section chosen. */
    public synchronized void addPage() throws IOException {
        if (section != null) {
            save();
            place(notebook, section, notes.addPage(section));
        }
    }

    public synchronized void rename(Entry entry, String name) throws IOException {
        save();
        notes.rename(entry, name);
        if (entry == page) {
            title = page.name();
        }
    }

    /** Deletes it, and shows its neighbour. Ask first, with {@link #deleteQuestion}. */
    public synchronized void delete(Entry entry) throws IOException {
        if (entry != page) {
            save();
        }
        try {
            notes.delete(entry);
        } finally {
            settle();
        }
    }

    /** After a delete: keeps what's still there, and shows the first of what isn't. */
    private void settle() {
        if (!notes.notebooks().contains(notebook)) {
            place(first(notes.notebooks()));
        } else if (!notebook.sections().contains(section)) {
            place(notebook);
        } else if (!section.pages().contains(page)) {
            place(notebook, section);
        }
    }

    /** What to ask before deleting it, such as "Delete the section “Ideas” and its 3 pages? This can't be undone." */
    public static String deleteQuestion(Entry entry) {
        String inside = switch (entry) {
            case Page p when p.pictures().isEmpty() -> "";
            case Page p -> " and its " + count(p.pictures().size(), "picture");
            case Section s -> " and its " + count(s.pages().size(), "page");
            case Notebook n -> " and its " + count(n.sections().size(), "section") + ", with "
                    + count(n.sections().stream().mapToInt(s -> s.pages().size()).sum(), "page");
        };
        return "Delete the " + entry.kind() + " \u201c" + entry.label() + "\u201d" + inside
                + "? This can't be undone.";
    }

    private static String count(int n, String what) {
        return n + " " + what + (n == 1 ? "" : "s");
    }

    /** Searches every page, including what's just been typed. */
    public synchronized List<Hit> search(String query) throws IOException {
        save();
        return notes.search(query);
    }

    /** Such as "3 pages found". */
    public static String found(List<Hit> hits) {
        return hits.isEmpty() ? "No pages found" : count(hits.size(), "page") + " found";
    }

    /** Whether this is the page, section or notebook chosen. */
    public synchronized boolean isChosen(Entry entry) {
        return Objects.equals(entry, page) || Objects.equals(entry, section) || Objects.equals(entry, notebook);
    }
}

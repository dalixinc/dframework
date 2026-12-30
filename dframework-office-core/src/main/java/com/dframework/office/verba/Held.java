package com.dframework.office.verba;

import com.dframework.office.verba.DocFile.Kind;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * An open document whose file is somewhere this program can't reach, as a browser's is: the page reads the file, and saves
 * what it's given. {@link Desk} is for a program that has the files itself. The words are the same in both.
 */
public final class Held {

    /**
     * Something to ask before it's saved.
     *
     * @param id   {@code lost}, {@code words} or {@code unicode}
     * @param yes  what the button that goes on says
     * @param other what the button for another way says, or empty if there's none: another name for {@code lost}, and rich text for {@code words}
     */
    public record Question(String id, String title, String words, String yes, String other) {
    }

    private final Editor editor;
    private String name;
    private boolean named;
    private Kind kind;
    private TextForm form;
    private List<Lost> lost;
    private boolean onlyWords;
    private String full = "";

    private Held(Opened opened, String name, boolean named) {
        this.editor = new Editor(opened.doc());
        this.name = name;
        this.named = named;
        this.kind = opened.kind();
        this.form = opened.text();
        this.lost = opened.lost();
        editor.whenFull(why -> full = why);
    }

    public static Held blank(String name) {
        return new Held(new Opened(Doc.empty(), Kind.RICH, TextForm.USUAL, List.of()), name, false);
    }

    public static Held open(byte[] file, String name) throws DocException {
        return new Held(DocFile.read(file, name), name, true);
    }

    public Editor editor() {
        return editor;
    }

    public String name() {
        return name;
    }

    /** Whether it has a file of its own yet. */
    public boolean named() {
        return named;
    }

    public Kind kind() {
        return kind;
    }

    /** Such as Plain Text, UTF-8. */
    public String kindInWords() {
        return kind == Kind.RICH ? kind.label() : kind.label() + ", " + form.charset().displayName();
    }

    /** What to say about what its file had that it can't keep, or nothing. */
    public String cantKeep() {
        return Lost.message(lost);
    }

    /** Why something couldn't be typed, once, or nothing. */
    public String full() {
        String why = full;
        full = "";
        return why;
    }

    /** Pastes the best form there is. Answers what to say about it, which can be nothing. */
    public String paste(Clipped clipped) throws DocException {
        Clipped.Pasted best = clipped.best();
        if (best != null) {
            editor.put(best.doc());
            return best.note();
        }
        if (clipped.picture() != null) {
            editor.insert(clipped.picture());
            return "";
        }
        if (clipped.text() == null || clipped.text().isEmpty()) {
            return "There's nothing on the clipboard that can be pasted here.";
        }
        editor.putPlain(clipped.text());
        return "";
    }

    /** What has to be asked before it's saved as this kind, in order. {@code over} is whether its own file is what's saved over. */
    public List<Question> questions(Kind as, boolean over) {
        List<Question> all = new ArrayList<>();
        if (over && !lost.isEmpty()) {
            all.add(new Question("lost", "Save Over " + name + "?", Lost.message(lost), "Save Anyway", "Save As\u2026"));
        }
        if (!(onlyWords && over)) {
            DocFile.loses(editor.doc(), as).ifPresent(loses -> all.add(new Question("words", "Save as Plain Text?", loses, "Save as Plain Text", "Save as Rich Text\u2026")));
        }
        String cannot = as == Kind.TEXT ? cannotWrite() : "";
        if (!cannot.isEmpty()) {
            all.add(new Question("unicode", "Save in UTF-8?", "This file is written in " + form.charset().displayName() + ", which has no " + cannot
                    + ". UTF-8 has every character, and nearly every program reads it.", "Save in UTF-8", ""));
        }
        return all;
    }

    private String cannotWrite() {
        return form.cannotKeep(Clipped.text(editor.doc()) + String.join("", editor.doc().marks()));
    }

    private TextForm formFor(Kind as) {
        return as == Kind.TEXT && !cannotWrite().isEmpty() ? form.unicode() : form;
    }

    /** Its file's contents. Whoever asks has asked the {@link #questions} already. */
    public byte[] file(Kind as) throws DocException {
        return DocFile.write(editor.doc(), as, formFor(as));
    }

    /** As a PDF, and what to say about it goes in {@code notes}. */
    public byte[] pdf(List<String> notes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfFile.Printed printed = PdfFile.write(editor.doc(), name, out);
        printed.replaced().entrySet().stream().limit(3).forEach(each -> notes.add(each.getValue() + " stands in for " + each.getKey() + "."));
        if (!printed.missing().isEmpty()) {
            notes.add("No font here has these, so there's a question mark for each: " + String.join(" ", printed.missing().stream().limit(20).toList()));
        }
        return out.toByteArray();
    }

    /** Says that this document, as it was when it was written out, is now in a file with this name. */
    public void saved(String as, Doc written) {
        Kind now = Kind.of(as);
        form = formFor(now);
        onlyWords = now == Kind.TEXT;
        kind = now;
        name = as;
        named = true;
        lost = List.of();
        if (editor.doc().equals(written)) {
            editor.saved();
        }
    }
}

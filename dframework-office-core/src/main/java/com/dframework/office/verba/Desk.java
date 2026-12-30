package com.dframework.office.verba;

import com.dframework.core.applet.Recent;
import com.dframework.office.recovery.Found;
import com.dframework.office.recovery.Recovery;
import com.dframework.office.recovery.Recovery.Kept;
import com.dframework.office.verba.DocFile.Kind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The documents that are open, each in a tab, and what the File menu does with them. It asks before anything would be lost.
 * A screen shows it, and answers as {@link Asks}.
 */
public final class Desk {

    /** What has to be asked or said. Tests answer in place of a person. */
    public interface Asks {

        /** The document to open, or null. */
        Path open();

        /** The picture to insert, or null. */
        Path picture();

        /** Where to save it, having asked about any file that's there already, or null. A name with no ending gets its kind's. */
        Path saveAs(String name, Kind kind, Path folder);

        /** Where to save a PDF, in the same way. */
        Path saveAsPdf(String name, Path folder);

        /** Which of these it's to be, counting from 0, or -1 for none of them. */
        int choose(String title, String words, String... choices);

        /** What a link says and where it goes, given what it is now, or null. An empty address takes the link off. */
        Link link(Link now);

        /** The paper and the margins, given what they are now, or null. */
        PageSetup pageSetup(PageSetup now);

        void problem(String title, String words);

        /** Something that needs no answer, for the bottom of the screen. */
        void note(String words);
    }

    /** A link's words, and its address. */
    public record Link(String words, String address) {
    }

    /** One open document. */
    public static final class Sheet {
        private final Editor editor;
        private final String untitled;
        private Path file;
        private Kind kind;
        private TextForm form;
        private List<Lost> lost;
        private FileTime when;
        /** Whether it's been agreed that this file is only words. */
        private boolean onlyWords;
        /** From a recovery copy, and not saved since. */
        private boolean recovered;
        private Kept kept;

        private Sheet(Opened opened, Path file, String untitled) {
            this.editor = new Editor(opened.doc());
            this.kind = opened.kind();
            this.form = opened.text();
            this.lost = opened.lost();
            this.file = file;
            this.untitled = untitled;
            this.when = when(file);
        }

        public Editor editor() {
            return editor;
        }

        /** The file's name, or what it's called until it has one. */
        public String name() {
            return file == null ? untitled : file.getFileName().toString();
        }

        /** Its name for a tab, with a dot if it isn't saved. */
        public String title() {
            return (editor.unsaved() ? "\u2022 " : "") + name() + (recovered ? " (recovered)" : "");
        }

        /** Whether it's from a recovery copy, and hasn't been saved since. */
        public boolean recovered() {
            return recovered;
        }

        /** Where it is, or null. */
        public Path file() {
            return file;
        }

        /** Such as Plain Text, UTF-8. */
        public String kind() {
            return kind == Kind.RICH ? kind.label() : kind.label() + ", " + form.charset().displayName();
        }

        private String plainName() {
            String name = name();
            int dot = name.lastIndexOf('.');
            return file != null && dot > 0 ? name.substring(0, dot) : name;
        }

        private static FileTime when(Path file) {
            try {
                return file == null ? null : Files.getLastModifiedTime(file);
            } catch (IOException e) {
                return null;
            }
        }
    }

    /** What a recovery copy says can open it. */
    public static final String PROGRAM = "verba";
    private static final String CANCEL = "Cancel";

    private final Asks asks;
    private final Recent recent;
    private final Recovery recovery;
    private final List<Sheet> sheets = new ArrayList<>();
    private final List<Runnable> watchers = new ArrayList<>();
    private Sheet shown;
    private int made;

    public Desk(Asks asks, Recent recent) {
        this(asks, recent, null);
    }

    /** @param recovery keeps copies of what isn't saved, or null if nothing does */
    public Desk(Asks asks, Recent recent, Recovery recovery) {
        this.asks = asks;
        this.recent = recent;
        this.recovery = recovery;
        startNew();
    }

    /** Runs this when a document is opened, closed, saved or shown. What changes inside one is its {@link Editor}'s to say. */
    public void onChange(Runnable watcher) {
        watchers.add(watcher);
    }

    private void changed() {
        watchers.forEach(Runnable::run);
    }

    public List<Sheet> sheets() {
        return List.copyOf(sheets);
    }

    public Sheet shown() {
        return shown;
    }

    /** What keeps copies of what isn't saved, or null if nothing does. */
    public Recovery recovery() {
        return recovery;
    }

    public Recent recent() {
        return recent;
    }

    public void show(Sheet sheet) {
        if (sheets.contains(sheet) && sheet != shown) {
            shown = sheet;
            changed();
        }
    }

    /** The next tab, or the one before. */
    public void showBeside(int step) {
        show(sheets.get(Math.floorMod(sheets.indexOf(shown) + step, sheets.size())));
    }

    public void startNew() {
        made++;
        add(new Sheet(new Opened(Doc.empty(), Kind.RICH, TextForm.USUAL, List.of()), null, made == 1 ? "Untitled" : "Untitled " + made));
    }

    private void add(Sheet sheet) {
        sheet.editor.whenFull(why -> asks.problem("There Isn't Room", why));
        if (recovery != null) {
            if (sheet.kept == null) {
                sheet.kept = recovery.keep();
            }
            sheet.editor.onChange(() -> keep(sheet));
            keep(sheet);
        }
        sheets.add(sheet);
        shown = sheet;
        changed();
    }

    // ---- opening ----------------------------------------------------------------------------

    public void open() {
        Path file = asks.open();
        if (file != null) {
            open(file);
        }
    }

    /** Opens a file in a tab of its own, or shows the one it's in already. */
    public void open(Path file) {
        Path whole = file.toAbsolutePath().normalize();
        for (Sheet each : sheets) {
            if (whole.equals(each.file) && !each.recovered) {   // the original can be looked at beside one that's recovered
                show(each);
                return;
            }
        }
        Opened opened;
        try {
            opened = DocFile.open(whole);
        } catch (IOException e) {
            if (e instanceof NoSuchFileException) {
                recent.remove(whole);
            }
            asks.problem("Can't Open " + whole.getFileName(), why(e));
            return;
        }
        recent.add(whole);
        Sheet sheet = new Sheet(opened, whole, null);
        inPlaceOfBlank(sheet);
        if (!opened.lost().isEmpty()) {
            asks.problem("Some of " + sheet.name() + " Can't Be Kept", Lost.message(opened.lost()));
        }
    }

    /** Adds it. A blank one that was never touched makes way. */
    private void inPlaceOfBlank(Sheet sheet) {
        if (shown.file == null && !shown.editor.unsaved() && shown.editor.doc().length() == 0) {
            sheets.remove(shown);
            discard(shown);
        }
        add(sheet);
    }

    // ---- recovery copies --------------------------------------------------------------------

    /** Says how a document is now, for its recovery copy. */
    private void keep(Sheet sheet) {
        if (sheet.kept != null) {
            sheet.kept.changed(!sheet.editor.unsaved() ? null
                    : VerbaCopy.of(sheet.editor.doc(), sheet.name(), sheet.file, sheet.when, sheet.kind, sheet.form, sheet.lost, sheet.onlyWords));
        }
    }

    private static void discard(Sheet sheet) {
        if (sheet.kept != null) {
            sheet.kept.discard();
        }
    }

    /** Opens a recovery copy in a tab, not saved. Its own file isn't touched. Answers whether it's open. */
    public boolean recover(Found found) {
        VerbaCopy.Back back;
        Kept kept;
        try {
            back = VerbaCopy.read(recovery.read(found), found);
            kept = recovery.take(found);
        } catch (IOException e) {
            asks.problem("Can't Recover " + found.name(), why(e));
            return false;
        }
        Sheet sheet = new Sheet(back.opened(), found.original(), found.name());
        sheet.when = found.when();
        sheet.onlyWords = back.onlyWords();
        sheet.recovered = true;
        sheet.kept = kept;
        sheet.editor.neverSaved();
        inPlaceOfBlank(sheet);
        asks.note("Recovered " + sheet.name() + ". It isn't saved yet.");
        String differs = found.differs();
        if (!differs.isEmpty()) {
            asks.problem("About the Original of " + sheet.name(), differs);
        }
        return true;
    }

    /** What to tell someone about it. Java's own messages often say only the file's name. */
    private static String why(IOException e) {
        return switch (e) {
            case NoSuchFileException gone -> "It isn't there any more.";
            case java.nio.file.AccessDeniedException denied -> "You don't have permission.";
            case java.nio.file.FileSystemException system when system.getReason() != null -> system.getReason() + ".";
            default -> e.getMessage() == null ? "It can't be read or written." : e.getMessage();
        };
    }

    /** Files from a file manager: documents are opened, and pictures go into this one. */
    public void dropped(List<Path> files) {
        for (Path file : files) {
            if (picture(file)) {
                insert(file);
            } else {
                open(file);
            }
        }
    }

    private static boolean picture(Path file) {
        return file.getFileName().toString().toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g|jfif|gif|bmp)");
    }

    // ---- pictures and pasting ---------------------------------------------------------------

    public void insertPicture() {
        Path file = asks.picture();
        if (file != null) {
            insert(file);
        }
    }

    private void insert(Path file) {
        try {
            if (Files.size(file) > PictureData.MOST_BYTES) {
                throw new DocException("That picture is too large. The most is " + (PictureData.MOST_BYTES >> 20) + " MB.");
            }
            shown.editor.insert(PictureData.of(Files.readAllBytes(file)));
        } catch (IOException e) {
            asks.problem("Can't Insert " + file.getFileName(), why(e));
        }
    }

    /** Pastes the best form there is of what's on the clipboard. */
    public void paste(Clipped clipped) {
        try {
            Clipped.Pasted best = clipped.best();
            if (best != null) {
                shown.editor.put(best.doc());
                asks.note(best.note());
            } else if (clipped.files() != null && !clipped.files().isEmpty()) {
                dropped(clipped.files());
            } else if (clipped.picture() != null) {
                shown.editor.insert(clipped.picture());
            } else {
                pastePlain(clipped);
            }
        } catch (DocException e) {
            asks.problem("Can't Paste That", e.getMessage());
        }
    }

    /** Pastes only the words. */
    public void pastePlain(Clipped clipped) {
        if (clipped.text() != null && !clipped.text().isEmpty()) {
            shown.editor.putPlain(clipped.text());
        } else {
            asks.note("There's nothing on the clipboard that can be pasted here.");
        }
    }

    public void link() {
        Editor editor = shown.editor;
        editor.selectLink();
        Link link = asks.link(new Link(editor.copied().text().replace(Run.LINE, ' '), editor.link().orElse("")));
        if (link == null) {
            return;
        }
        try {
            editor.link(link.words(), link.address());
        } catch (DocException e) {
            asks.problem("Can't Make That Link", e.getMessage());
        }
    }

    public void pageSetup() {
        PageSetup page = asks.pageSetup(shown.editor.doc().page());
        if (page != null && !page.equals(shown.editor.doc().page())) {
            shown.editor.page(page);
        }
    }

    // ---- saving -----------------------------------------------------------------------------

    /** Answers whether it's saved. */
    public boolean save() {
        Sheet sheet = shown;
        if (sheet.file == null) {
            return saveAs();
        }
        if (!sheet.lost.isEmpty()) {
            int chosen = asks.choose("Save Over " + sheet.name() + "?", Lost.message(sheet.lost), "Save As\u2026", "Save Anyway", CANCEL);
            if (chosen != 1) {
                return chosen == 0 && saveAs();
            }
        }
        if (sheet.recovered && sheets.stream().anyMatch(each -> each != sheet && sheet.file.equals(each.file))) {
            return asks.choose("Save " + sheet.name() + "?", Found.OPEN_TOO, "Save As\u2026", CANCEL) == 0 && saveAs();
        }
        FileTime now = Sheet.when(sheet.file);
        if (sheet.recovered && now != null && !now.equals(sheet.when)) {
            int chosen = asks.choose("Replace " + sheet.name() + "?", Found.CHANGED, "Save As\u2026", "Replace It", CANCEL);
            if (chosen != 1) {
                return chosen == 0 && saveAs();
            }
        } else if (now != null && sheet.when != null && !now.equals(sheet.when)
                && asks.choose("Replace " + sheet.name() + "?", "Another program has changed this file since it was opened here. Saving would lose those changes.",
                        "Replace It", CANCEL) != 0) {
            return false;
        }
        return save(sheet, sheet.file, sheet.kind, sheet.onlyWords);
    }

    public boolean saveAs() {
        return saveAs(shown.kind);
    }

    /** @param suggested the kind to suggest, which the name that's chosen can change */
    private boolean saveAs(Kind suggested) {
        Sheet sheet = shown;
        Path folder = sheet.file == null ? null : sheet.file.getParent();
        String name = sheet.lost.isEmpty() ? sheet.plainName() : sheet.plainName() + " copy";
        Path file = asks.saveAs(name + suggested.ending(), suggested, folder);
        if (file == null) {
            return false;
        }
        Path whole = file.toAbsolutePath().normalize();
        if (sheets.stream().anyMatch(each -> each != sheet && whole.equals(each.file))) {
            asks.problem("Can't Save It There", whole.getFileName() + " is open in another tab. Close that first, or choose another name.");
            return false;
        }
        return save(sheet, whole, Kind.of(whole.getFileName().toString()), sheet.onlyWords && whole.equals(sheet.file));
    }

    /**
     * If this is cancelled or fails, the file that was there and all that's known about it stay as they were.
     *
     * @param agreed whether it's been agreed that this file keeps only the words
     */
    private boolean save(Sheet sheet, Path file, Kind kind, boolean agreed) {
        boolean onlyWords = agreed;
        Doc doc = sheet.editor.doc();
        if (!onlyWords) {
            String loses = DocFile.loses(doc, kind).orElse(null);
            if (loses != null) {
                int chosen = asks.choose("Save as Plain Text?", loses, "Save as Rich Text\u2026", "Save as Plain Text", CANCEL);
                if (chosen == 0) {
                    return saveAs(Kind.RICH);
                }
                if (chosen != 1) {
                    return false;
                }
                onlyWords = true;
            }
        }
        TextForm form = sheet.form;
        String cannot = kind == Kind.TEXT ? form.cannotKeep(Clipped.text(doc) + String.join("", doc.marks())) : "";
        if (!cannot.isEmpty()) {
            if (asks.choose("Save in UTF-8?", "This file is written in " + form.charset().displayName() + ", which has no " + cannot
                    + ". UTF-8 has every character, and nearly every program reads it.", "Save in UTF-8", CANCEL) != 0) {
                return false;
            }
            form = form.unicode();
        }
        try {
            DocFile.save(doc, file, form);
        } catch (IOException e) {
            asks.problem("Can't Save " + file.getFileName(), why(e));
            return false;
        }
        sheet.file = file;
        sheet.kind = kind;
        sheet.onlyWords = onlyWords;
        sheet.form = form;
        sheet.lost = List.of();
        sheet.when = Sheet.when(file);
        sheet.recovered = false;
        recent.add(file);
        sheet.editor.saved();
        keep(sheet);
        asks.note("Saved " + file.getFileName() + ".");
        changed();
        return true;
    }

    public void savePdf() {
        Sheet sheet = shown;
        Path file = asks.saveAsPdf(sheet.plainName() + ".pdf", sheet.file == null ? null : sheet.file.getParent());
        if (file == null) {
            return;
        }
        try {
            PdfFile.Printed printed = PdfFile.save(sheet.editor.doc(), sheet.plainName(), file);
            asks.note("Saved " + file.getFileName() + ", " + printed.pages() + (printed.pages() == 1 ? " page." : " pages.") + replaced(printed.replaced()));
            if (!printed.missing().isEmpty()) {
                asks.problem("Some Characters Are Missing", "No font on this computer has these, so there's a question mark for each:\n"
                        + printed.missing().stream().limit(20).collect(Collectors.joining(" ")));
            }
        } catch (IOException | RuntimeException e) {   // a damaged font or picture can do anything
            asks.problem("Can't Save " + file.getFileName(), e instanceof IOException io ? why(io) : "Something in it can't be put in a PDF.");
        }
    }

    private static String replaced(Map<String, String> fonts) {
        return fonts.isEmpty() ? "" : " " + fonts.entrySet().stream().limit(3).map(each -> each.getValue() + " stands in for " + each.getKey())
                .collect(Collectors.joining(", ")) + ".";
    }

    // ---- closing ----------------------------------------------------------------------------

    /** Closes a tab, having asked about what isn't saved. There's always one left, if only a blank one. */
    public boolean close(Sheet sheet) {
        if (!mayClose(sheet)) {
            return false;
        }
        int at = sheets.indexOf(sheet);
        sheets.remove(sheet);
        discard(sheet);
        if (sheets.isEmpty()) {
            shown = sheet;
            startNew();
            return true;
        }
        if (shown == sheet) {
            shown = sheets.get(Math.min(at, sheets.size() - 1));
        }
        changed();
        return true;
    }

    private boolean mayClose(Sheet sheet) {
        if (!sheet.editor.unsaved()) {
            return true;
        }
        show(sheet);
        return switch (asks.choose("Not Saved", "Save the changes to " + sheet.name() + "?", "Save", "Don\u2019t Save", CANCEL)) {
            case 0 -> save();
            case 1 -> true;
            default -> false;
        };
    }

    /** Whether the program can close: it asks about each document that isn't saved. */
    public boolean mayLeave() {
        return sheets().stream().allMatch(this::mayClose);
    }
}

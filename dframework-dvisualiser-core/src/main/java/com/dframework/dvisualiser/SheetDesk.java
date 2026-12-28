package com.dframework.dvisualiser;

import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * The equations that are open and the file they're from: New, Open, Save and Save As. It asks before anything unsaved
 * is lost. Each version of DVisualiser gives it the {@link Asks} for its own windows.
 */
public final class SheetDesk {

    /** What the files' names end with. */
    public static final String ENDING = ".dvis";

    private static final String UNTITLED = "Untitled";
    /** Far more than anyone would type, and small enough to read in one go. */
    private static final long LARGEST = 1_000_000;

    /** What to do with changes that aren't saved. */
    public enum Unsaved { SAVE, DISCARD, CANCEL }

    /** Asks a person, in a window of the version they're using. */
    public interface Asks {

        /** The file to open, or {@code null}. */
        Path open();

        /**
         * Where to save it, or {@code null}. It asks before replacing another file.
         *
         * @param name what to call it, to begin with
         * @param folder where to start, or {@code null}
         */
        Path saveAs(String name, Path folder);

        /** What to do with the changes to this. */
        Unsaved unsaved(String name);

        /** Says what went wrong. */
        void problem(String title, String why);
    }

    private final Sheet sheet;
    private final Asks asks;
    private Path file;
    private String saved;

    /** @param sheet what's open to begin with, which doesn't need saving until it's changed */
    public SheetDesk(Sheet sheet, Asks asks) {
        this.sheet = sheet;
        this.asks = asks;
        this.saved = Json.write(sheet.written());
    }

    /** What's open. It stays the same one, and its contents change. */
    public Sheet sheet() {
        return sheet;
    }

    /** Whether there's anything to save. An equation with nothing typed doesn't count. */
    public boolean isChanged() {
        return !Json.write(sheet.written()).equals(saved);
    }

    /** The file's name, or "Untitled". */
    public String name() {
        return file == null ? UNTITLED : file.getFileName().toString();
    }

    /** For the window: such as "waves.dvis, not saved - DVisualiser", or "DVisualiser" with nothing to say. */
    public String title() {
        boolean changed = isChanged();
        return file == null && !changed ? DVisualiserInfo.NAME
                : name() + (changed ? ", not saved" : "") + " - " + DVisualiserInfo.NAME;
    }

    /** Starts again with one empty equation, and says whether it did. */
    public boolean startNew() {
        if (!mayLeave()) {
            return false;
        }
        Sheet empty = new Sheet();
        empty.add("");
        become(empty, null);
        return true;
    }

    /** Asks for a file and opens it, and says whether it did. If it can't be read, what's open stays. */
    public boolean open() {
        if (!mayLeave()) {
            return false;
        }
        Path from = asks.open();
        if (from == null) {
            return false;
        }
        try {
            become(read(from), from);
            return true;
        } catch (IOException e) {
            asks.problem("Can't Open " + from.getFileName(), why(e));
            return false;
        }
    }

    /** Saves it, asking where the first time, and says whether it's saved now. */
    public boolean save() {
        return file == null ? saveAs() : write(file);
    }

    /** Asks where to save it, and says whether it's saved now. */
    public boolean saveAs() {
        Path to = asks.saveAs(file == null ? UNTITLED + ENDING : name(), file == null ? null : file.toAbsolutePath().getParent());
        return to != null && write(to);
    }

    /** Whether what's open can go: it's saved, or it doesn't need to be. */
    public boolean mayLeave() {
        if (!isChanged()) {
            return true;
        }
        return switch (asks.unsaved(name())) {
            case SAVE -> save();
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    /** This name, with the ending if it hasn't one. */
    public static String named(String typed) {
        return typed.toLowerCase(Locale.ROOT).endsWith(ENDING) ? typed : typed + ENDING;
    }

    private void become(Sheet other, Path from) {
        sheet.become(other);
        file = from;
        saved = Json.write(sheet.written());
    }

    private static Sheet read(Path from) throws IOException {
        if (Files.size(from) > LARGEST) {
            throw new IOException("It's too big to be a DVisualiser file.");
        }
        try {
            return Sheet.read(Json.parse(Files.readString(from)));
        } catch (JsonException | CharacterCodingException e) {
            throw new IOException("It isn't a DVisualiser file.", e);
        }
    }

    /** Into a file beside it first, so that a full disk can't spoil the one that's there. */
    private boolean write(Path to) {
        String now = Json.write(sheet.written());
        try {
            Path folder = to.toAbsolutePath().getParent();
            Path beside = Files.createTempFile(folder, "dvisualiser", ".tmp");
            try {
                Files.writeString(beside, now + "\n");
                Files.move(beside, to, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(beside);
            }
        } catch (IOException e) {
            asks.problem("Can't Save " + to.getFileName(), why(e));
            return false;
        }
        file = to;
        saved = now;
        return true;
    }

    private static String why(IOException e) {
        if (e instanceof NoSuchFileException) {
            return "The file or its folder isn't there.";
        }
        return e instanceof AccessDeniedException ? "This account isn't allowed to." : e.getMessage();
    }
}

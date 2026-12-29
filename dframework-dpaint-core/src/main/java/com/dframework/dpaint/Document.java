package com.dframework.dpaint;

import com.dframework.core.applet.Recent;
import com.dframework.core.login.LoginNow;
import com.dframework.core.login.Who;
import com.dframework.dpaint.PictureFile.Kind;
import com.dframework.dpaint.PictureFile.Opened;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** The picture that's open on the desktop, and the file it's from or saved in. */
public final class Document {

    private static final String UNTITLED = "Untitled";

    private final Studio studio = new Studio();
    /** Where Save puts it, or null if that has to be asked. */
    private Path file;
    private String name = UNTITLED;
    /** What has been said about what a file loses, so that it isn't said each time it's saved. */
    private String told = "";

    private final Recent recent;

    /** A new picture. The latest files are listed only while it's open. */
    public Document() {
        this(new Recent(null));
    }

    /** A new picture, with the latest files in this list. */
    public Document(Recent recent) {
        this.recent = recent;
    }

    /** The latest files that were opened or saved. */
    public Recent recent() {
        return recent;
    }

    public Studio studio() {
        return studio;
    }

    static Path deckFolder() {
        return Path.of(System.getProperty("user.home"), ".dframework", "dpaint");
    }

    /** The latest files of whoever is using DPaint. */
    public static Recent recentFiles() {
        return Recent.in(deckFolder());
    }

    /**
     * Where to offer to open and save pictures at first, or null for wherever the computer does. Someone who logs in, other
     * than the owner, has a folder of their own.
     */
    public static Path picturesFolder() {
        if (LoginNow.who().map(Who::place).orElse("").isEmpty()) {
            return null;
        }
        try {
            return Files.createDirectories(LoginNow.folder(deckFolder()).resolve("pictures"));
        } catch (IOException e) {
            return null;
        }
    }

    private static void refuseSomeoneElses(Path file) throws PaintException {
        if (LoginNow.someoneElses(deckFolder(), file)) {
            throw new PaintException("That folder is someone else's.");
        }
    }

    /** Starts a blank picture. If it can't, the one that's open stays. */
    public void start(int width, int height) throws PaintException {
        start(width, height, false);
    }

    /** Starts a blank picture, or an animation with one blank frame. If it can't, the one that's open stays. */
    public void start(int width, int height, boolean animation) throws PaintException {
        studio.start(width, height, animation);
        file = null;
        name = UNTITLED;
        told = "";
    }

    /** Opens a file, and says anything there is to say about it. If it can't be opened, the picture that's open stays. */
    public String open(Path from) throws PaintException {
        refuseSomeoneElses(from);
        if (Files.notExists(from)) {
            recent.remove(from);
        }
        Opened opened = PictureFile.open(from);
        studio.open(opened);
        name = from.getFileName().toString();
        file = Kind.of(name) == null ? null : from;   // its name can say it's something else
        told = "";
        recent.add(from);
        return opened.notice();
    }

    /** What to say when several files are dropped at once, or empty: only the first is opened. */
    public static String onlyFirst(List<Path> files) {
        return files.size() < 2 ? "" : "DPaint has one picture open at a time, so only " + files.getFirst().getFileName() + " was opened.";
    }

    /** Whether Save knows where to put it. Otherwise it has to be Save as. */
    public boolean hasFile() {
        return file != null;
    }

    /** Saves it, and says what the file doesn't keep, unless that's been said. Otherwise it's empty. */
    public String save() throws PaintException {
        return saveAs(file);
    }

    /** Saves it there from now on, and says what {@link #save} does. */
    public String saveAs(Path to) throws PaintException {
        refuseSomeoneElses(to);
        PictureFile.save(studio.picture(), studio.frame(), to);
        file = to;
        name = to.getFileName().toString();
        studio.saved();
        recent.add(to);
        String lost = PictureFile.lost(studio.picture(), studio.frame(), Kind.of(name));
        boolean again = lost.equals(told);
        told = lost;
        return again ? "" : lost;
    }

    /** What to call it in Save as, to begin with. */
    public String suggestedName() {
        return PictureFile.named(name, Kind.best(studio.picture(), Kind.of(name)));
    }

    /** Its folder, or {@code null}. */
    public Path folder() {
        return file == null ? null : file.toAbsolutePath().getParent();
    }

    /** Its name. */
    public String name() {
        return name;
    }

    /** Such as "cat.png, not saved: 800 × 600 pixels". */
    public String describe() {
        return name + (studio.isChanged() ? ", not saved" : "") + ": " + size(studio.width(), studio.height());
    }

    /** Such as "800 × 600 pixels". */
    public static String size(int width, int height) {
        return width + " \u00d7 " + height + " pixels";
    }
}

package com.dframework.dpaint;

import com.dframework.dpaint.PictureFile.Kind;
import com.dframework.dpaint.PictureFile.Opened;
import java.nio.file.Path;

/** The picture that's open on the desktop, and the file it's from or saved in. */
public final class Document {

    private static final String UNTITLED = "Untitled";

    private final Studio studio = new Studio();
    /** Where Save puts it, or null if that has to be asked. */
    private Path file;
    private String name = UNTITLED;

    /** A new picture. */
    public Document() {
        // The fields say the rest.
    }

    public Studio studio() {
        return studio;
    }

    /** Starts a blank picture. If it can't, the one that's open stays. */
    public void start(int width, int height) throws PaintException {
        studio.start(width, height);
        file = null;
        name = UNTITLED;
    }

    /** Opens a file, and says anything there is to say about it. If it can't be opened, the picture that's open stays. */
    public String open(Path from) throws PaintException {
        Opened opened = PictureFile.open(from);
        studio.open(opened);
        name = from.getFileName().toString();
        file = Kind.of(name) == null ? null : from;   // a GIF is opened but not saved
        return opened.notice();
    }

    /** Whether Save knows where to put it. Otherwise it has to be Save as. */
    public boolean hasFile() {
        return file != null;
    }

    public void save() throws PaintException {
        PictureFile.save(studio.image(), file);
        studio.saved();
    }

    public void saveAs(Path to) throws PaintException {
        PictureFile.save(studio.image(), to);
        file = to;
        name = to.getFileName().toString();
        studio.saved();
    }

    /** What to call it in Save as, to begin with. */
    public String suggestedName() {
        return Kind.of(name) == null ? PictureFile.named(name, Kind.PNG) : name;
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

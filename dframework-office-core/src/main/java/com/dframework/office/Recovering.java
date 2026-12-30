package com.dframework.office;

import com.dframework.office.numeri.BookDesk;
import com.dframework.office.recovery.Found;
import com.dframework.office.recovery.Recovery;
import com.dframework.office.recovery.Recovery.Unprotected;
import com.dframework.office.verba.Desk;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.stream.Collectors;

/** The Recover Documents window, without its buttons and boxes: what it lists, says and asks. Swing and JavaFX show it. */
public final class Recovering {

    public static final String TITLE = "Recover Documents";
    public static final String FOUND = "Office found work that wasn't saved. Open it to see it. Nothing happens to the original until you save.";
    public static final String NONE = "There's nothing to recover.";
    public static final String LATER = "Decide Later";
    public static final String KEEP = "Keep recovery copies of work that isn't saved";
    /** Where to read more, and what these are. */
    public static final String ABOUT = "Copies stay on this computer, and aren't encrypted.";

    private static final String CANCEL = "Cancel";

    /** What the window needs from the rest of the program. */
    public interface Screen {

        /** Opens one in DVerba, and answers whether it's open. */
        boolean verba(Found found);

        /** Opens one in DNumeri, and answers whether it's open. */
        boolean numeri(Found found);

        /** Which of these it's to be, counting from 0, or -1 for none of them. */
        int choose(String title, String words, String... choices);

        void problem(String title, String words);
    }

    private final Recovery recovery;
    private final Screen screen;
    private List<Found> found;

    public Recovering(Recovery recovery, Screen screen) {
        this.recovery = recovery;
        this.screen = screen;
        look();
    }

    /** Looks again for what no Office has open. */
    public void look() {
        found = recovery.found();
    }

    public List<Found> found() {
        return found;
    }

    public String intro() {
        return found.isEmpty() ? NONE : FOUND;
    }

    /** Its name, or what's wrong with it. */
    public static String name(Found found) {
        return switch (found.state()) {
            case GOOD -> found.name();
            case OTHER_VERSION -> "A copy from another version of Office";
            case DAMAGED -> "A damaged copy";
        };
    }

    /** What it is and when it was made. */
    public static String when(Found found) {
        String made = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT).format(found.made().atZone(ZoneId.systemDefault()));
        String in = found.program().equals(Desk.PROGRAM) ? OfficeInfo.VERBA_NAME + ", " : found.program().equals(BookDesk.PROGRAM) ? OfficeInfo.NUMERI_NAME + ", " : "";
        return in + (in.isEmpty() ? "Copied " : "copied ") + made;
    }

    /** Where the original is, or what to do about one that can't be opened. */
    public static String where(Found found) {
        return switch (found.state()) {
            case GOOD -> found.original() == null ? "Never saved" : found.original().toString();
            case OTHER_VERSION -> "Open it with that version. This one leaves it as it is.";
            case DAMAGED -> "It can't be opened.";
        };
    }

    public static boolean opens(Found found) {
        return found.state() == Found.State.GOOD;
    }

    /** Opens it, and answers whether it's open. */
    public boolean open(Found which) {
        boolean open = switch (which.program()) {
            case Desk.PROGRAM -> screen.verba(which);
            case BookDesk.PROGRAM -> screen.numeri(which);
            default -> {
                screen.problem("Can't Recover " + which.name(), "This version of Office has nothing that opens it.");
                yield false;
            }
        };
        look();
        return open;
    }

    public void delete(Found which) {
        String name = which.state() == Found.State.GOOD ? which.name() : "This Copy";
        if (screen.choose("Delete " + name + "?", "This deletes the recovery copy, which can't be brought back. The original stays as it is.", "Delete", CANCEL) == 0) {
            delete(List.of(which));
        }
        look();
    }

    /** Deletes the ones that no Office has open, once it's been asked. */
    public void deleteAll() {
        look();   // another Office can have opened one, or left one, since
        if (found.isEmpty()) {
            return;
        }
        long others = found.stream().filter(each -> each.state() == Found.State.OTHER_VERSION).count();
        String words = "This deletes " + many(found.size()) + ", which can't be brought back."
                + (others == 0 ? "" : others == 1 ? " One is from another version of Office, which might open it." : " " + others + " are from another version of Office, which might open them.")
                + " Originals stay as they are, and so do the copies of anything that's open now.";
        List<Found> these = found;
        if (screen.choose("Delete All?", words, "Delete " + (these.size() == 1 ? "It" : "All " + these.size()), CANCEL) == 0) {
            delete(these);
        }
        look();
    }

    private static String many(int copies) {
        return copies == 1 ? "1 recovery copy" : copies + " recovery copies";
    }

    private void delete(List<Found> these) {
        String why = null;
        for (Found each : these) {
            try {
                recovery.delete(each);
            } catch (IOException e) {
                why = e.getMessage();
            }
        }
        if (why != null) {
            screen.problem("Not Everything Was Deleted", why);
        }
    }

    public boolean on() {
        return recovery.on();
    }

    /** Turns it on or off. Turning it off asks about the copies there are. */
    public void on(boolean now) {
        try {
            recovery.on(now);
        } catch (IOException e) {
            screen.problem("Can't Change That", e.getMessage());
            return;
        }
        look();
        int open = recovery.openCopies();
        if (now || found.isEmpty() && open == 0) {
            return;
        }
        String words = "Office makes no more recovery copies now. There " + (found.size() + open == 1 ? "is " : "are ") + many(found.size() + open) + " already"
                + (open == 0 ? "" : open == found.size() + open ? ", of work that's open here and isn't saved" : ", " + open + " of them of work that's open here and isn't saved") + ".";
        List<Found> these = found;
        if (screen.choose("Delete the Copies There Are?", words, "Keep Them", "Delete Them") == 1) {
            recovery.forgetOpen();
            delete(these);
        }
        look();
    }

    // ---- the status line --------------------------------------------------------------------

    /** What to show for as long as something open has no up-to-date copy, or nothing. */
    public static String sign(Recovery recovery) {
        List<Unprotected> open = recovery.unprotected();
        return open.isEmpty() ? "" : "Not protected: " + open.getFirst().name() + (open.size() == 1 ? "" : " and " + (open.size() - 1) + " more");
    }

    /** What to say once there's no sign any more. */
    public static final String AGAIN = "Recovery copies are up to date again.";

    /** Which they all are, and why, for when the pointer is on it, and to say once. */
    public static String why(Recovery recovery) {
        return recovery.unprotected().stream().map(each -> "\u201c" + each.name() + "\u201d: " + each.why())   // the mark also stops Swing reading a name as HTML
                .distinct().collect(Collectors.joining(" "));
    }
}

package com.dframework.dpaint;

import com.dframework.kb.Article;
import com.dframework.kb.MarkdownReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * DPaint's online help, the same in every version, and the User Guide's chapter on DPaint for those who want more. Both
 * come with DPaint, so they open with no internet. The chapter is cut from {@code docs/USER_GUIDE.md} by the build, so
 * there's only one to write.
 */
public final class Help {

    /** The help's name, on the Help menu and its window. */
    public static final String TITLE = DPaintInfo.NAME + " Help";
    /** The name of the page with the User Guide's chapter. */
    public static final String GUIDE_TITLE = "User Guide";
    /** What the help's button says it does. */
    public static final String HINT = "What each tool does, and how to use it (F1)";
    /** How the help's links to the chapter start. What follows is the heading's anchor. */
    public static final String GUIDE_LINK = "guide#";

    private Help() {
    }

    /** What each tool does, and the rest of DPaint, in a few lines each. */
    public static Article topics() {
        return read("help.md", TITLE);
    }

    /** The User Guide's chapter on DPaint. */
    public static Article guide() {
        return read("guide.md", GUIDE_TITLE);
    }

    private static Article read(String file, String title) {
        try (InputStream in = Help.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IllegalStateException(file + " is missing");
            }
            String words = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            // The reader shows HTML as it's written, and the guide has keys in <kbd> and an address in < >.
            return MarkdownReader.read(words.replaceAll("</?kbd>", "").replaceAll("<(https?://[^>\\s]+)>", "$1"), title);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

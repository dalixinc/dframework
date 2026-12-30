package com.dframework.office.verba;

import com.dframework.office.recovery.Copy;
import com.dframework.office.recovery.Found;
import com.dframework.office.verba.DocFile.Kind;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A document's recovery copy. It's rich text whatever its own file is, as that keeps everything, and what kind of file that is
 * goes beside it.
 */
final class VerbaCopy {

    /** What's in one. */
    record Back(Opened opened, boolean onlyWords) {
    }

    private VerbaCopy() {
    }

    static Copy of(Doc doc, String name, Path file, FileTime when, Kind kind, TextForm form, List<Lost> lost, boolean onlyWords) {
        return new Copy(Desk.PROGRAM, name, file, when, doc, () -> details(kind, form, lost, onlyWords), out -> DocFile.rich(doc, out));
    }

    private static Map<String, Object> details(Kind kind, TextForm form, List<Lost> lost, boolean onlyWords) {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("kind", kind.name());
        all.put("charset", form.charset().name());
        all.put("mark", form.mark());
        all.put("ends", form.ends());
        // There can be as many as there are lines, so each is one letter.
        StringBuilder mixed = new StringBuilder();
        form.mixed().forEach(each -> mixed.append(each.length() == 2 ? 'b' : each.equals("\r") ? 'r' : 'n'));
        all.put("mixed", mixed.toString());
        all.put("lost", lost.stream().map(Lost::name).toList());
        all.put("onlyWords", onlyWords);
        return all;
    }

    /** Reads one, which anyone can have written, so it has the same limits as any other file. */
    static Back read(byte[] work, Found found) throws IOException {
        Map<?, ?> all = found.details();
        try {
            Doc doc = RtfReader.read(work).doc();
            List<String> mixed = new ArrayList<>();
            for (char each : ((String) all.get("mixed")).toCharArray()) {
                mixed.add(each == 'b' ? "\r\n" : each == 'r' ? "\r" : "\n");
            }
            String ends = (String) all.get("ends");
            if (!List.of("\n", "\r\n", "\r").contains(ends)) {
                throw new IllegalArgumentException(ends);
            }
            TextForm form = new TextForm(Charset.forName((String) all.get("charset")), (Boolean) all.get("mark"), ends, mixed);
            List<Lost> lost = ((List<?>) all.get("lost")).stream().map(each -> Lost.valueOf((String) each)).toList();
            return new Back(new Opened(doc, Kind.valueOf((String) all.get("kind")), form, lost), (Boolean) all.get("onlyWords"));
        } catch (ClassCastException | NullPointerException | IllegalArgumentException e) {
            throw new DocException("This recovery copy is damaged, so it can't be opened.", e);
        }
    }
}

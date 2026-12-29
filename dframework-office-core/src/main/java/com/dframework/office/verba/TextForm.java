package com.dframework.office.verba;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * How a plain text file is written.
 *
 * @param mark  whether it starts with a byte order mark
 * @param ends  how a line ends: \n, \r\n or \r
 * @param mixed how each line ends, one after another, if they aren't all the same; otherwise empty
 */
public record TextForm(Charset charset, boolean mark, String ends, List<String> mixed) {

    /** A new file's. */
    public static final TextForm USUAL = new TextForm(StandardCharsets.UTF_8, false, "\n", List.of());

    private static final Charset WINDOWS = Charset.forName("windows-1252");

    public TextForm {
        mixed = List.copyOf(mixed);
    }

    /** Its text, with a new line between lines, and how it was written. */
    record Read(String text, TextForm form) {
    }

    /** Works out how it's written. A file that isn't Unicode doesn't say, so it's taken to be Western European. */
    static Read read(byte[] file) throws DocException {
        if (starts(file, 0xEF, 0xBB, 0xBF)) {
            return read(file, 3, StandardCharsets.UTF_8);
        }
        if (starts(file, 0xFF, 0xFE)) {
            return read(file, 2, StandardCharsets.UTF_16LE);
        }
        if (starts(file, 0xFE, 0xFF)) {
            return read(file, 2, StandardCharsets.UTF_16BE);
        }
        int[] zeros = new int[2];
        for (int i = 0; i < Math.min(file.length, 4000); i++) {
            zeros[i % 2] += file[i] == 0 ? 1 : 0;
        }
        if (zeros[0] + zeros[1] > 0) {
            boolean wide = file.length % 2 == 0 && Math.max(zeros[0], zeros[1]) > 10 * Math.min(zeros[0], zeros[1]);
            if (!wide) {
                throw new DocException("That isn't a text file. It has things in it that aren't text.");
            }
            return read(file, 0, zeros[0] > zeros[1] ? StandardCharsets.UTF_16BE : StandardCharsets.UTF_16LE);
        }
        try {
            return read(file, 0, StandardCharsets.UTF_8);
        } catch (DocException notUtf8) {
            try {
                return read(file, 0, WINDOWS);
            } catch (DocException notWindows) {
                return read(file, 0, StandardCharsets.ISO_8859_1);   // which has something for every byte
            }
        }
    }

    /** Reads it as this, whatever it looks like: for someone who knows better. */
    static Read read(byte[] file, int from, Charset charset) throws DocException {
        String text;
        try {
            text = charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(file, from, file.length - from)).toString();
        } catch (CharacterCodingException e) {
            throw new DocException("That file isn't written in " + charset.displayName() + ".", e);
        }
        if (text.indexOf('\0') >= 0) {
            throw new DocException("That isn't a text file. It has things in it that aren't text.");
        }
        List<String> ends = new ArrayList<>();
        StringBuilder plain = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\r' && c != '\n') {
                plain.append(c);
                continue;
            }
            boolean both = c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n';
            ends.add(both ? "\r\n" : c == '\r' ? "\r" : "\n");
            plain.append('\n');
            i += both ? 1 : 0;
        }
        String usual = ends.stream().collect(Collectors.groupingBy(each -> each, Collectors.counting())).entrySet().stream()
                .max(java.util.Map.Entry.comparingByValue()).map(java.util.Map.Entry::getKey).orElse("\n");
        boolean same = ends.stream().allMatch(usual::equals);
        return new Read(plain.toString(), new TextForm(charset, from > 0, usual, same ? List.of() : ends));
    }

    private static boolean starts(byte[] file, int... with) {
        for (int i = 0; i < with.length; i++) {
            if (i >= file.length || (file[i] & 0xFF) != with[i]) {
                return false;
            }
        }
        return true;
    }

    /** The first character in this text that a file like this can't have, or nothing. */
    public String cannotKeep(String text) {
        if (charset.newEncoder().canEncode(text)) {
            return "";
        }
        var encoder = charset.newEncoder();
        return text.codePoints().mapToObj(Character::toString).filter(each -> !encoder.canEncode(each)).findFirst().orElse("");
    }

    /** The same, but in UTF-8, which can have everything. */
    public TextForm unicode() {
        return new TextForm(StandardCharsets.UTF_8, false, ends, mixed);
    }

    byte[] write(String text) throws DocException {
        StringBuilder all = new StringBuilder(text.length() + 16);
        // A file whose lines ended differently keeps each line's end, for as long as it has as many lines.
        boolean each = !mixed.isEmpty() && text.chars().filter(c -> c == '\n').count() == mixed.size();
        int line = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                all.append(each ? mixed.get(line++) : ends);
            } else {
                all.append(c);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (mark) {
            out.writeBytes("\uFEFF".getBytes(charset));
        }
        try {
            ByteBuffer bytes = charset.newEncoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .encode(CharBuffer.wrap(all));
            out.write(bytes.array(), bytes.arrayOffset(), bytes.remaining());
        } catch (CharacterCodingException e) {
            throw new DocException("This file is written in " + charset.displayName() + ", which has no " + cannotKeep(text)
                    + ". Save it in UTF-8 instead.", e);
        }
        return out.toByteArray();
    }
}

package com.dframework.core.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.dframework.core.icon.DIcons;

/**
 * Makes the icon file jpackage wants for this system from one of Erin's flat icons: .png on Linux, .ico on Windows and
 * .icns on macOS. Both of those can hold PNG pictures as they are.
 */
final class AppIcon {

    /** What macOS calls a picture of this many pixels: 32 is 16 points on a sharp screen, and 64 is 32. */
    private static final Map<Integer, String> MAC = Map.of(32, "ic11", 64, "ic12");

    private AppIcon() {
    }

    /** @param system windows, macos or linux */
    static Path write(String iconId, String system, Path folder) throws IOException {
        Map<Integer, byte[]> pictures = new TreeMap<>();
        for (int size : DIcons.SPECTRUM_SIZES) {
            try (InputStream in = DIcons.spectrum(iconId, size, false)
                    .orElseThrow(() -> new IOException("There's no icon called " + iconId)).openStream()) {
                pictures.put(size, in.readAllBytes());
            }
        }
        return switch (system) {
            case "windows" -> Files.write(folder.resolve(iconId + ".ico"), ico(pictures));
            case "macos" -> Files.write(folder.resolve(iconId + ".icns"), icns(pictures));
            default -> Files.write(folder.resolve(iconId + ".png"), pictures.get(64));
        };
    }

    static byte[] ico(Map<Integer, byte[]> pictures) {
        int headers = 6 + 16 * pictures.size();
        int all = headers + pictures.values().stream().mapToInt(each -> each.length).sum();
        ByteBuffer file = ByteBuffer.allocate(all).order(ByteOrder.LITTLE_ENDIAN);
        file.putShort((short) 0).putShort((short) 1).putShort((short) pictures.size());   // 1 is for an icon
        int at = headers;
        for (Map.Entry<Integer, byte[]> picture : pictures.entrySet()) {
            byte side = picture.getKey().byteValue();
            file.put(side).put(side).put((byte) 0).put((byte) 0).putShort((short) 1).putShort((short) 32)
                    .putInt(picture.getValue().length).putInt(at);
            at += picture.getValue().length;
        }
        pictures.values().forEach(file::put);
        return file.array();
    }

    static byte[] icns(Map<Integer, byte[]> pictures) throws IOException {
        ByteArrayOutputStream blocks = new ByteArrayOutputStream();
        for (int size : List.of(32, 64)) {
            blocks.write(block(MAC.get(size), pictures.get(size)));
        }
        return block("icns", blocks.toByteArray());
    }

    /** A name, the length of it all, and what's in it. */
    private static byte[] block(String name, byte[] inside) {
        return ByteBuffer.allocate(8 + inside.length).put(name.getBytes(StandardCharsets.US_ASCII)).putInt(8 + inside.length)
                .put(inside).array();
    }
}

package com.dframework.builder;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The folder built Cartridges are saved in, {@code ~/.dframework/cartridges} unless told otherwise: one file each,
 * named by the Cartridge's id, such as {@code book-finder.json}.
 */
public final class DesignStore {

    /** A design found in the folder, or a file there that couldn't be read and why. */
    public record Entry(Path file, CartridgeDesign design, String problem) {
        public boolean readable() {
            return design != null;
        }
    }

    private final Path folder;

    public DesignStore(Path folder) {
        this.folder = Objects.requireNonNull(folder, "folder");
    }

    /** The store in {@link BuilderInfo#defaultFolder()}. */
    public static DesignStore standard() {
        return new DesignStore(BuilderInfo.defaultFolder());
    }

    public Path folder() {
        return folder;
    }

    /** Where {@code design} is saved: its id with {@code .json}. */
    public Path fileFor(CartridgeDesign design) {
        return folder.resolve(design.id() + ".json");
    }

    /**
     * Saves {@code design} as {@link #fileFor} names it.
     *
     * @throws DesignException if its id can't name a file, or the file can't be written
     */
    public Path save(CartridgeDesign design) throws DesignException {
        if (!design.id().matches(DesignCheck.ID_PATTERN)) {
            throw new DesignException("The Cartridge's id names its file, so it should be small letters, digits and "
                    + "hyphens, such as book-finder. Set it under Cartridge, then save.");
        }
        Path file = fileFor(design);
        DesignFile.save(design, file);
        return file;
    }

    /** Every {@code .json} file in the folder, by name; none if the folder isn't there yet. */
    public List<Entry> list() {
        List<Entry> out = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return out;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.json")) {
            for (Path f : files) {
                if (f.getFileName().toString().startsWith(".")) {
                    continue;
                }
                try {
                    out.add(new Entry(f, DesignFile.read(f), null));
                } catch (DesignException e) {
                    out.add(new Entry(f, null, e.getMessage()));
                }
            }
        } catch (IOException e) {
            return out;
        }
        out.sort(Comparator.comparing(e -> e.file().getFileName().toString()));
        return out;
    }
}

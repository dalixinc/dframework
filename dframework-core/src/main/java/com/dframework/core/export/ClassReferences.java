package com.dframework.core.export;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The packages a class file uses, read from its constant pool, as jdeps does, without starting anything.
 *
 * <p>It takes every class the file names, and every type in its descriptors and generic signatures ({@code
 * Ljava/util/List;}). Text the code only prints (its string constants) is left out. It can find a little more than
 * the class really needs, which only costs a jar; it can't see a class loaded by its name as text, which is why
 * Cartridges and the assistant are found from their service files instead.
 */
final class ClassReferences {

    /** A type inside a descriptor or signature: L, then its name with slashes, then ; or the start of its type arguments. */
    private static final Pattern TYPE = Pattern.compile("L([A-Za-z0-9_$/]+)[;<]");

    private ClassReferences() {
    }

    /**
     * The packages {@code classFile} uses, with dots, such as {@code java.util}. Its own package is among them.
     *
     * @throws IOException if it isn't a class file
     */
    static Set<String> packagesUsed(byte[] classFile) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(classFile));
        if (in.readInt() != 0xCAFEBABE) {
            throw new IOException("not a class file");
        }
        in.readUnsignedShort();   // minor version
        in.readUnsignedShort();   // major version
        int count = in.readUnsignedShort();
        String[] texts = new String[count];
        Set<Integer> classNames = new HashSet<>();
        Set<Integer> stringConstants = new HashSet<>();
        for (int i = 1; i < count; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1 -> texts[i] = in.readUTF();                    // Utf8
                case 7 -> classNames.add(in.readUnsignedShort());     // Class
                case 8 -> stringConstants.add(in.readUnsignedShort()); // String: text, not a type
                case 16, 19, 20 -> in.readUnsignedShort();            // MethodType, Module, Package
                case 15 -> in.skipNBytes(3);                          // MethodHandle
                case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipNBytes(4); // Integer, Float, refs, NameAndType, Dynamic
                case 5, 6 -> {                                        // Long and Double take two places
                    in.skipNBytes(8);
                    i++;
                }
                default -> throw new IOException("unknown constant " + tag);
            }
        }
        Set<String> packages = new HashSet<>();
        for (int i = 1; i < count; i++) {
            String text = texts[i];
            if (text == null || stringConstants.contains(i)) {
                continue;
            }
            if (classNames.contains(i) && !text.startsWith("[")) {
                addPackage(packages, text);
            }
            Matcher type = TYPE.matcher(text);
            while (type.find()) {
                addPackage(packages, type.group(1));
            }
        }
        return packages;
    }

    /** The package of {@code internalName}, such as java/util/Map$Entry; nothing for a class in no package. */
    private static void addPackage(Set<String> packages, String internalName) {
        int slash = internalName.lastIndexOf('/');
        if (slash > 0) {
            packages.add(internalName.substring(0, slash).replace('/', '.'));
        }
    }
}

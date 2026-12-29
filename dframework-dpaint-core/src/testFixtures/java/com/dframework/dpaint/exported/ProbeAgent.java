package com.dframework.dpaint.exported;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/**
 * Java runs it before a program it's named to with {@code -javaagent}, and it calls a probe's {@code prepare()}. run.sh and
 * run.bat first run Java to ask its version, without the program's jars, so this loads nothing of its until there is one.
 */
public final class ProbeAgent {

    private ProbeAgent() {
    }

    /** Prints in UTF-8, which the test reads. Windows would use an encoding of its own. */
    public static void printUtf8() {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
    }

    /** @param arguments the probe's class, a comma, and what it needs to know, for {@code probe.with}: a picture, or a program's id */
    public static void premain(String arguments) throws ReflectiveOperationException {
        if (System.getProperty("sun.java.command", "").isEmpty()) {
            return;
        }
        int comma = arguments.indexOf(',');
        System.setProperty("probe.with", arguments.substring(comma + 1));
        Method prepare = Class.forName(arguments.substring(0, comma)).getDeclaredMethod("prepare");
        prepare.setAccessible(true);
        prepare.invoke(null);
    }
}

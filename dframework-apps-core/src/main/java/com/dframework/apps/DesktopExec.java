package com.dframework.apps;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a desktop file's {@code Exec} line into arguments, as the
 * freedesktop Desktop Entry spec says: arguments are separated by spaces,
 * double quotes group them, and inside quotes a backslash escapes
 * {@code "}, {@code `}, {@code $} and {@code \}. Field codes ({@code %f},
 * {@code %U} and the rest) are removed, since App Manager never passes
 * files; {@code %%} is a literal {@code %}.
 */
public final class DesktopExec {

    private DesktopExec() {
    }

    public static List<String> arguments(String exec) {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean started = false;
        for (int i = 0; i < exec.length(); i++) {
            char c = exec.charAt(i);
            if (inQuotes) {
                if (c == '\\' && i + 1 < exec.length() && "\"`$\\".indexOf(exec.charAt(i + 1)) >= 0) {
                    current.append(exec.charAt(++i));
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
                started = true;
            } else if (c == ' ' || c == '\t') {
                if (started) {
                    add(args, current.toString());
                    current.setLength(0);
                    started = false;
                }
            } else {
                current.append(c);
                started = true;
            }
        }
        if (started) {
            add(args, current.toString());
        }
        return List.copyOf(args);
    }

    private static void add(List<String> args, String arg) {
        if (arg.length() == 2 && arg.charAt(0) == '%' && "fFuUdDnNickvm".indexOf(arg.charAt(1)) >= 0) {
            return;   // a field code on its own: nothing to pass
        }
        args.add(arg.replace("%%", "%"));
    }

    /**
     * The program an Exec line really runs, skipping the wrappers desktop
     * files use: {@code env VAR=value prog}, and Flatpak's and Snap's
     * launchers are kept as they are, since those are matched another way.
     */
    public static String program(List<String> args) {
        int i = 0;
        if (!args.isEmpty() && (args.get(0).equals("env") || args.get(0).endsWith("/env"))) {
            i = 1;
            while (i < args.size() && (args.get(i).contains("=") || args.get(i).startsWith("-"))) {
                String arg = args.get(i++);
                if (arg.equals("-u") || arg.equals("--unset") || arg.equals("-C") || arg.equals("--chdir")) {
                    i++;   // these take the next argument
                }
            }
        }
        return i < args.size() ? args.get(i) : "";
    }
}

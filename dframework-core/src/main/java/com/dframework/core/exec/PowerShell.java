package com.dframework.core.exec;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds commands that run a Windows PowerShell script, for
 * {@link CommandRunner}. {@code powershell.exe} (version 5.1) is used because
 * every Windows 10 and 11 has it; PowerShell 7 is an extra.
 *
 * <p><b>Scripts must not contain double quotes.</b> Java's Windows launcher
 * doesn't escape them inside an argument reliably. Use single quotes, and
 * {@code [char]9} for a tab.
 */
public final class PowerShell {

    /** The program every Windows has. */
    public static final String PROGRAM = "powershell.exe";

    private static final String UTF8 = "[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false";

    private PowerShell() {
    }

    /**
     * The command that runs {@code script} as it stands, without the user's
     * profile and without ever waiting for someone to type.
     *
     * @throws IllegalArgumentException if the script contains a double quote
     */
    public static List<String> command(String script) {
        if (script.indexOf('"') >= 0) {
            throw new IllegalArgumentException("A PowerShell script can't contain double quotes here: " + script);
        }
        return List.of(PROGRAM, "-NoProfile", "-NonInteractive", "-Command", script);
    }

    /** The command that runs {@code statements} in turn, printing UTF-8, which is what {@link CommandRunner} reads. */
    public static List<String> script(List<String> statements) {
        List<String> all = new ArrayList<>(List.of(UTF8));
        all.addAll(statements);
        return command(String.join("; ", all));
    }

    /** {@code text} as a PowerShell string that nothing inside can break out of. */
    public static String quote(String text) {
        // PowerShell also treats curly single quotes as quotes, so double those too.
        StringBuilder out = new StringBuilder("'");
        text.codePoints().forEach(c -> {
            out.appendCodePoint(c);
            if (c == '\'' || c >= 0x2018 && c <= 0x201B) {
                out.appendCodePoint(c);
            }
        });
        return out.append('\'').toString();
    }
}

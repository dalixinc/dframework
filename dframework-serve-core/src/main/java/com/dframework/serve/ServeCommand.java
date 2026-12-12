package com.dframework.serve;

import java.nio.file.Path;
import java.util.List;

import com.dframework.core.exec.CommandLines;

/**
 * The command that serves a folder the same way the D Server does. The D
 * Server uses the very file server behind the JDK's {@code jwebserver}
 * (JDK 18 and later), so this is exactly equivalent, not an approximation.
 */
public final class ServeCommand {

    /** The JDK's simple web server. */
    public static final String EXECUTABLE = "jwebserver";

    private ServeCommand() {
    }

    /** {@code jwebserver -b 127.0.0.1 -p 8000 -d /home/dale/site} */
    public static List<String> arguments(ServeOptions options) {
        Path folder = ServeInput.resolve(options.folder());
        return List.of(EXECUTABLE, "-b", options.bindAddress(), "-p", String.valueOf(options.port()),
                "-d", folder.toString());
    }

    /** The arguments as one line to copy into a terminal, quoted where needed. */
    public static String display(List<String> arguments) {
        return CommandLines.display(arguments);
    }
}

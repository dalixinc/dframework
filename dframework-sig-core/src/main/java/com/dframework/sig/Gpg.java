package com.dframework.sig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.dframework.core.exec.CommandRunner;

/**
 * The gpg program on this computer, and the keyring it uses.
 *
 * @param program the gpg found
 * @param version its first {@code --version} line, such as "gpg (GnuPG) 2.4.4", or "" before it's asked
 */
public record Gpg(Path program, String version) {

    private Gpg withVersion(String v) {
        return new Gpg(program, v);
    }

    /**
     * Finds gpg: on the PATH, then where installers put it when they don't
     * add it to the PATH: Gpg4win's folders on Windows; Homebrew's and
     * MacGPG's on macOS, whose apps started from the Finder get a short PATH.
     * On Windows, the gpg that comes with Git for Windows (or MSYS2) is passed
     * over: it reads {@code C:\...} paths as relative ones, so it can't check
     * a file.
     */
    public static Optional<Gpg> find(Map<String, String> environment, HostSystem system) {
        Optional<Path> onPath = CommandRunner.locate("gpg");
        if (onPath.isPresent() && !isMsys(onPath.get(), system)) {
            return Optional.of(new Gpg(onPath.get(), ""));
        }
        return usualPlaces(environment, system).stream().filter(p -> Files.isRegularFile(p) && Files.isExecutable(p))
                .findFirst().map(p -> new Gpg(p, ""));
    }

    /**
     * Whether this is a Windows gpg built for MSYS, such as the one in Git for
     * Windows' {@code Git/usr/bin} folder: one in a {@code usr/bin} folder.
     */
    static boolean isMsys(Path program, HostSystem system) {
        if (system != HostSystem.WINDOWS) {
            return false;
        }
        String p = program.toString().replace('/', '\\').toLowerCase(java.util.Locale.ROOT);
        return p.contains("\\usr\\bin\\");
    }

    /** Where gpg is often installed off the PATH. */
    static List<Path> usualPlaces(Map<String, String> environment, HostSystem system) {
        List<Path> places = new ArrayList<>();
        switch (system) {
            case WINDOWS -> {
                for (String var : List.of("ProgramFiles", "ProgramFiles(x86)", "ProgramW6432")) {
                    String dir = environment.get(var);
                    if (dir != null && !dir.isBlank()) {
                        places.add(Path.of(dir, "GnuPG", "bin", "gpg.exe"));
                        places.add(Path.of(dir, "Gpg4win", "bin", "gpg.exe"));   // older Gpg4win
                        places.add(Path.of(dir, "GNU", "GnuPG", "gpg.exe"));      // Gpg4win 2
                    }
                }
                places.add(Path.of("C:\\Program Files\\GnuPG\\bin\\gpg.exe"));
                places.add(Path.of("C:\\Program Files (x86)\\GnuPG\\bin\\gpg.exe"));
            }
            case MACOS -> {
                places.add(Path.of("/opt/homebrew/bin/gpg"));
                places.add(Path.of("/usr/local/bin/gpg"));
                places.add(Path.of("/usr/local/MacGPG2/bin/gpg"));
            }
            case LINUX -> {
                places.add(Path.of("/usr/bin/gpg"));
                places.add(Path.of("/usr/local/bin/gpg"));
            }
        }
        return places.stream().distinct().toList();
    }

    /** This gpg, knowing its version: the first line of {@code --version}'s output. */
    public Gpg withVersionFrom(List<String> versionOutput) {
        return withVersion(versionOutput.isEmpty() ? "" : versionOutput.get(0).strip());
    }

    /**
     * The folder of the keyring gpg uses here: {@code GNUPGHOME}, or
     * {@code %APPDATA%\gnupg} on Windows, or {@code ~/.gnupg}.
     */
    public static Path keyringHome(Map<String, String> environment, HostSystem system) {
        String home = environment.get("GNUPGHOME");
        if (home != null && !home.isBlank()) {
            return Path.of(home);
        }
        if (system == HostSystem.WINDOWS && environment.get("APPDATA") != null) {
            return Path.of(environment.get("APPDATA"), "gnupg");
        }
        return Path.of(System.getProperty("user.home"), ".gnupg");
    }

    /**
     * Whether there's a keyring in {@code home} yet. gpg makes an empty one the
     * first time it's asked anything, so Signature Manager doesn't ask when
     * there's none: that would change this computer's GPG setup.
     */
    public static boolean hasKeyring(Path home) {
        return Files.isRegularFile(home.resolve("pubring.kbx")) || Files.isRegularFile(home.resolve("pubring.gpg"))
                || Files.isDirectory(home.resolve("public-keys.d"));
    }
}

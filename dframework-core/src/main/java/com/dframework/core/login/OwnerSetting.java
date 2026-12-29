package com.dframework.core.login;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

/**
 * The owner's name and first password, from the settings (environment variables) of a server that other computers can reach.
 * Nobody chooses them in a browser there, as whoever got there first could. They're used only while there's no owner.
 */
public record OwnerSetting(Optional<String> name, Optional<char[]> password) {

    public static final String NAME = "DFRAMEWORK_OWNER_NAME";
    public static final String PASSWORD = "DFRAMEWORK_OWNER_PASSWORD";
    /** A file with the password in it, for hosts that hand secrets over as files. */
    public static final String PASSWORD_FILE = "DFRAMEWORK_OWNER_PASSWORD_FILE";

    /** What's in these settings, such as {@code System.getenv()}. */
    public static OwnerSetting read(Map<String, String> settings) throws LoginException {
        String password = settings.get(PASSWORD);
        String file = settings.get(PASSWORD_FILE);
        if ((password == null || password.isEmpty()) && file != null && !file.isBlank()) {
            try {
                password = Files.readString(Path.of(file), StandardCharsets.UTF_8).replaceAll("\\R+$", "");
            } catch (IOException | InvalidPathException e) {
                throw new LoginException("The file that " + PASSWORD_FILE + " names can't be read.", e);
            }
        }
        return new OwnerSetting(Optional.ofNullable(settings.get(NAME)).map(String::strip).filter(name -> !name.isEmpty()),
                Optional.ofNullable(password).filter(typed -> !typed.isEmpty()).map(String::toCharArray));
    }

    /** The password, or why the server can't start. */
    public char[] passwordOrRefuse(String program) throws LoginException {
        char[] first = password.orElseThrow(() -> new LoginException(program + " has no owner with a password yet, and other computers "
                + "could reach it. Set " + PASSWORD + " to the owner's first password, then start it again."));
        String problem = Passwords.problem(first, first);
        if (!problem.isEmpty()) {
            throw new LoginException(PASSWORD + " can't be used. " + problem);
        }
        return first;
    }

    /** Never says the password. */
    @Override
    public String toString() {
        return "OwnerSetting[name=" + name.orElse("") + ", password " + (password.isPresent() ? "set" : "not set") + "]";
    }
}

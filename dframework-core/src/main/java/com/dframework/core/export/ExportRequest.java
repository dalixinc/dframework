package com.dframework.core.export;

import com.dframework.core.applet.AppletDraft;
import com.dframework.core.plugin.Plugin;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What to export, and where to.
 *
 * @param draft     the App Deck as it is on screen, saved or not
 * @param installed the plugins this program has, for checking the App Deck as Save does
 * @param kind      which of the three kinds of export
 * @param toolkit   for the desktop kinds, Swing or JavaFX; the web kind ignores it
 * @param assistant whether to include the assistant behind Explain (dframework-ai and the Anthropic SDK)
 * @param admin     for the web kind, which Admin screens its Outlook bar has; {@link AdminItem#minimum()} are always there
 * @param web       for the web kind, the DFramework Web folder (with its dist folder built)
 * @param zip       where to put the zip
 * @param replace   whether a file already at {@code zip} may be replaced: the screens ask first
 * @param program   for an App Deck that's a program of its own, what to start, in place of the runner. Then {@code web} is
 *                  the site with its page ({@link OwnSite}), and {@code admin} is ignored
 * @param classPath for a program of its own that isn't this one, its class path. Every jar on it goes in, and the App Deck
 *                  is the one in those jars, so {@code draft} and {@code installed} are ignored
 */
public record ExportRequest(AppletDraft draft, List<? extends Plugin> installed, ExportKind kind, Toolkit toolkit,
        boolean assistant, Set<AdminItem> admin, Optional<Path> web, Path zip, boolean replace,
        Optional<OwnProgram> program, Optional<String> classPath) {

    public ExportRequest {
        installed = List.copyOf(installed);
        admin = Set.copyOf(admin);
    }

    /** For an App Deck that the runner opens. */
    public ExportRequest(AppletDraft draft, List<? extends Plugin> installed, ExportKind kind, Toolkit toolkit,
            boolean assistant, Set<AdminItem> admin, Optional<Path> web, Path zip, boolean replace) {
        this(draft, installed, kind, toolkit, assistant, admin, web, zip, replace, Optional.empty(), Optional.empty());
    }

    /** The name its files have: the program's, or else the App Deck's. */
    String id(AppDeckExporter.Checked deck) {
        return program.map(OwnProgram::id).orElse(deck.config().id());
    }

    /** What it's called. */
    String name(AppDeckExporter.Checked deck) {
        return program.map(OwnProgram::name).orElse(deck.config().name());
    }

    /** The class that starts it on the desktop. */
    String main() throws ExportException {
        if (program.isEmpty()) {
            return toolkit.runner();
        }
        String main = program.get().mains().get(toolkit);
        if (main == null) {
            throw new ExportException(program.get().name() + " hasn't got a " + toolkit.label() + " version.");
        }
        return main;
    }

    /** Whether it runs on the module path, as JavaFX's runner does. A program of its own runs on the class path. */
    boolean onModulePath() {
        return program.isEmpty() && toolkit == Toolkit.JAVAFX;
    }
}

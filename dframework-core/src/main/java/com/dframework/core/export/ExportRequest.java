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
 */
public record ExportRequest(AppletDraft draft, List<? extends Plugin> installed, ExportKind kind, Toolkit toolkit,
        boolean assistant, Set<AdminItem> admin, Optional<Path> web, Path zip, boolean replace) {

    public ExportRequest {
        installed = List.copyOf(installed);
        admin = Set.copyOf(admin);
    }
}

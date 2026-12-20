package com.dframework.core.export;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Where DFramework Web's build is, for the Condensed Web Zip, as the demos' WebLauncher finds it. The demos pass it
 * in, so the Meta Creator needs nothing of the D Server.
 *
 * @param web       the web folder, whose dist folder is built; empty if it isn't found or isn't built
 * @param problem   if it's empty, why, with what to do, as the Web screen says it
 * @param outOfDate if the build is older than what it's made from, the Web screen's words for that
 */
public record WebBuild(Optional<Path> web, String problem, Optional<String> outOfDate) {

    public static WebBuild built(Path web, Optional<String> outOfDate) {
        return new WebBuild(Optional.of(web), "", outOfDate);
    }

    public static WebBuild notThere(String problem) {
        return new WebBuild(Optional.empty(), problem, Optional.empty());
    }
}

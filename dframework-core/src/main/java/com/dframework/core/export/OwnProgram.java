package com.dframework.core.export;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * An App Deck that's a program of its own, such as DPaint, rather than one a runner opens. Its export starts its own main
 * class, so it has its own menus, About, icon and questions. An App Deck describes itself with one of these, and gives it
 * to {@link OwnExport}.
 *
 * <p>Its main classes run on the class path. The desktop ones are told where the export's App Deck file is by the system
 * property {@value AppDeckFile#PROPERTY}, which {@link AppDeckFile#given} reads.
 *
 * @param id     for the names of files, such as dpaint
 * @param name   what it's called
 * @param iconId its icon, one of {@link com.dframework.core.icon.DIcons}' flat ones
 * @param mains  its main class for each toolkit it has
 * @param opens  what someone sees when the desktop one starts, as a sentence for README.txt
 * @param web    its web version, if it has one
 */
public record OwnProgram(String id, String name, String iconId, Map<Toolkit, String> mains, String opens, Optional<Server> web) {

    public OwnProgram {
        if (!id.matches("[a-z0-9][a-z0-9-]*")) {
            throw new IllegalArgumentException("Not an id for files: " + id);
        }
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(iconId, "iconId");
        mains = Map.copyOf(mains);
        Objects.requireNonNull(opens, "opens");
        Objects.requireNonNull(web, "web");
    }

    /**
     * A web version with a server of its own, for the computer it runs on. The server finds its page in the {@code site}
     * folder beside its jars, opens the browser when it's given {@code --open}, and takes another port after
     * {@code --port}.
     *
     * @param main the server's main class
     * @param page the page's folder in the site, such as dpaint, which has an index.html
     * @param port the port it uses at first
     * @param work what the server does, to follow "a small Java program", such as "does the painting"
     */
    public record Server(String main, String page, int port, String work) {

        public Server {
            Objects.requireNonNull(main, "main");
            Objects.requireNonNull(page, "page");
            Objects.requireNonNull(work, "work");
        }
    }

    /** The name of the folder and zip of a web export, and of the folder Master Studio has its server in. */
    String webName() {
        return id + "-web";
    }
}

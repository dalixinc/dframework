package com.dframework.core.export;

import com.dframework.core.applet.StandaloneDeck;
import java.util.List;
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
 * @param topics what else README.txt should tell someone, such as how to log in
 */
public record OwnProgram(String id, String name, String iconId, Map<Toolkit, String> mains, String opens, Optional<Server> web,
        List<Topic> topics) {

    public OwnProgram {
        if (!id.matches("[a-z0-9][a-z0-9-]*")) {
            throw new IllegalArgumentException("Not an id for files: " + id);
        }
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(iconId, "iconId");
        mains = Map.copyOf(mains);
        Objects.requireNonNull(opens, "opens");
        Objects.requireNonNull(web, "web");
        topics = List.copyOf(topics);
    }

    /** One with nothing else to tell. */
    public OwnProgram(String id, String name, String iconId, Map<Toolkit, String> mains, String opens, Optional<Server> web) {
        this(id, name, iconId, mains, opens, web, List.of());
    }

    /**
     * A part of README.txt under its own heading.
     *
     * @param heading such as "Logging in the first time"
     * @param text    its lines, short enough to read in a plain window
     * @param webOnly whether it's only for the web version
     */
    public record Topic(String heading, String text, boolean webOnly) {

        public Topic {
            Objects.requireNonNull(heading, "heading");
            Objects.requireNonNull(text, "text");
        }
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

    /** Its version for a toolkit, as Master Studio starts it from the jars it has beside its own. */
    public StandaloneDeck deck(Toolkit toolkit) {
        return new StandaloneDeck(id, name, Objects.requireNonNull(mains.get(toolkit), toolkit.label()));
    }

    /** Its web version's server, in the same way. */
    public StandaloneDeck webDeck() {
        return new StandaloneDeck(webName(), name + " for the web", web.orElseThrow().main());
    }

    /** The name of the folder and zip of a web export, and of the folder Master Studio has its server in. */
    String webName() {
        return id + "-web";
    }
}

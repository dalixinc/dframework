package com.dframework.core.export;

import java.util.ArrayList;
import java.util.List;

import com.dframework.core.DFramework;

/**
 * README.txt for the export of an App Deck that's a program of its own ({@link OwnProgram}): numbered steps, for someone
 * who has never seen it or used Java.
 */
final class OwnReadme {

    private static final String DATA = "Where your data is kept";

    /** Where to get Java, free. */
    private static final String JAVA = "https://adoptium.net/temurin/releases/";

    /** The systems an export can run on. */
    private enum On { WINDOWS, MACOS, LINUX }

    private OwnReadme() {
    }

    /** For the web version. */
    static String web(OwnProgram program, OwnProgram.Server server) {
        String name = program.name();
        List<String> steps = new ArrayList<>(javaSteps());
        steps.add(unzip());
        steps.add(run(List.of(On.values())));
        steps.add("A window with a few lines of text says \"Open http://localhost:" + server.port() + "/\", and " + name
                + " opens in\nyour browser. If the browser doesn't open, type that address into it yourself.");
        steps.add("To stop it, close the page. Then go to the window with the text and press Ctrl+C, or close\nthat window.");
        return page(program, true, name + " in your browser",
                name + " opens in your browser, but a small Java program on this same computer " + server.work() + ".\n"
                        + "So keep that program's window open while you use " + name + ". Nothing you do in it leaves this\ncomputer.",
                steps, List.of(noJava(),
                        "Port " + server.port() + " is already in use. If another copy of " + name + " is using it, that copy opens instead:\n"
                                + "stop it first if you want this one. If another program is using it, " + name + " chooses a free\n"
                                + "port by itself, and the window says which address to open. To choose one yourself:\n"
                                + "  Windows:          run.bat --port 8700\n"
                                + "  Linux and macOS:  sh run.sh --port 8700"));
    }

    /** For the desktop version that uses the computer's own Java. */
    static String desktop(OwnProgram program, Toolkit toolkit, String madeFor) {
        String name = program.name();
        List<On> systems = toolkit == Toolkit.SWING ? List.of(On.values()) : List.of(here());
        List<String> steps = new ArrayList<>(javaSteps());
        steps.add(unzip());
        steps.add(run(systems));
        steps.add(program.opens());
        steps.add("To stop it, close its window.");
        List<String> problems = new ArrayList<>(List.of(noJava()));
        if (toolkit == Toolkit.JAVAFX) {
            problems.add("It was made for " + madeFor + ". It won't start on another kind of\ncomputer: ask for a zip made on one.");
        }
        return page(program, false, name, "It runs on " + madeFor + ".", steps, problems);
    }

    /** For the one with its own Java. */
    static String included(OwnProgram program, String appName, String madeFor) {
        List<String> steps = List.of(unzip(), "Start it.\n" + switch (here()) {
            case WINDOWS -> "Open the \"" + appName + "\" folder and double-click " + appName + ".exe.";
            case MACOS -> "Double-click " + appName + ".app.";
            case LINUX -> "Open a terminal in this folder and type:\n  \"" + appName + "/bin/" + appName + "\"";
        }, program.opens(), "To stop it, close its window.");
        return page(program, false, program.name(), "It has its own Java inside, so you don't need to install Java or anything else.\nIt runs on "
                + madeFor + " only.", steps, List.of(switch (here()) {
                    case WINDOWS -> "Windows says it doesn't know the program, because it isn't signed. If you trust whoever gave\n"
                            + "you this, choose \"More info\", then \"Run anyway\".";
                    case MACOS -> "macOS says it can't check the program, because it isn't signed. If you trust whoever gave you\n"
                            + "this, hold Control, click the program, then choose Open.";
                    case LINUX -> "The terminal says \"Permission denied\". Whatever unzipped it lost the mark that says it's a\n"
                            + "program. Type: chmod +x \"" + appName + "/bin/" + appName + "\"";
                }, "It was made for " + madeFor + ". It won't start on another kind of computer: ask for a zip\nmade on one."));
    }

    private static On here() {
        String system = NativeTools.systemName();
        return system.startsWith("windows") ? On.WINDOWS : system.startsWith("macos") ? On.MACOS : On.LINUX;
    }

    private static List<String> javaSteps() {
        return List.of("Install Java 21 or newer, unless you have it. It's free, such as Eclipse Temurin from\n" + JAVA
                        + "\nChoose your system, download the installer, and run it.",
                "Check that Java is installed. Open a terminal (on Windows, Command Prompt) and type:\n"
                        + "  java -version\nThe number it shows should be 21 or higher.");
    }

    private static String unzip() {
        return "Unzip the whole zip file into a folder. On Windows, right-click it and choose Extract All.\n"
                + "It won't work from inside the zip.";
    }

    private static String run(List<On> systems) {
        StringBuilder text = new StringBuilder("Start it, from the folder this file is in.");
        for (On system : systems) {
            text.append('\n').append(switch (system) {
                case WINDOWS -> "  Windows:  double-click run.bat";
                case MACOS -> "  macOS:    open Terminal in this folder and type: sh run.sh";
                case LINUX -> "  Linux:    open a terminal in this folder and type: sh run.sh";
            });
        }
        return text.toString();
    }

    private static String noJava() {
        return "It says it needs Java 21 or newer. Java is missing or too old: do steps 1 and 2 again. If you\n"
                + "have just installed Java, close the terminal, open a new one, and try again.";
    }

    private static String section(String heading, String text) {
        return "\n" + heading + "\n" + "-".repeat(heading.length()) + "\n\n" + text + "\n";
    }

    private static String page(OwnProgram program, boolean web, String title, String about, List<String> steps,
            List<String> problems) {
        StringBuilder text = new StringBuilder(title).append('\n').append("=".repeat(title.length())).append("\n\n")
                .append(about).append("\n\nHow to use it\n-------------\n");
        for (int i = 0; i < steps.size(); i++) {
            text.append('\n').append(i + 1).append(". ").append(steps.get(i).replace("\n", "\n   ")).append('\n');
        }
        for (OwnProgram.Topic topic : program.topics()) {
            if (web || !topic.webOnly()) {
                text.append(section(topic.heading(), topic.text()));
            }
        }
        if (!program.data().isEmpty()) {
            text.append(section(DATA, program.data()));
        }
        text.append("\nIf it doesn't start\n-------------------\n");
        for (String problem : problems) {
            text.append("\n- ").append(problem.replace("\n", "\n  ")).append('\n');
        }
        return text.append("\nOnce it's installed, it needs no internet. CONTENTS.txt lists what's in this folder.\n\nMade with DFramework ")
                .append(DFramework.version()).append(". Icons by Erin.\n").toString();
    }
}

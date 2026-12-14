import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Counts the tests Gradle ran, and lists those that failed or were skipped,
 * and how each of OS Commander's operations got on when run for real.
 * On GitHub it goes on the run's summary page; run it from the repository's
 * folder after a build to see the same at home:
 *
 * <pre>java .github/scripts/TestSummary.java</pre>
 *
 * It only reports. Gradle decides whether the build passed.
 */
class TestSummary {

    public static void main(String[] args) throws Exception {
        int tests = 0;
        List<String> failed = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        String operations = "";
        for (Path file : resultFiles()) {
            Element suite = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.toFile()).getDocumentElement();
            NodeList cases = suite.getElementsByTagName("testcase");
            tests += cases.getLength();
            for (int i = 0; i < cases.getLength(); i++) {
                Element test = (Element) cases.item(i);
                String name = file.getName(0) + ": " + test.getAttribute("classname").replaceFirst(".*\\.", "") + "."
                        + test.getAttribute("name");
                note(test, "failure", name, failed);
                note(test, "error", name, failed);
                note(test, "skipped", name, skipped);
            }
            if (suite.getAttribute("name").endsWith(".RealOperationsTest")) {
                operations = suite.getElementsByTagName("system-out").item(0).getTextContent().strip();
            }
        }

        StringBuilder text = new StringBuilder("### Tests" + (args.length == 0 ? "" : " on " + args[0]) + "\n\n");
        text.append("**").append(tests).append(" tests: ").append(tests - failed.size() - skipped.size()).append(" passed, ")
                .append(failed.size()).append(" failed, ").append(skipped.size()).append(" skipped**\n");
        list("Failed", failed, text);
        list("Skipped", skipped, text);
        if (!operations.isEmpty()) {
            text.append("\n<details><summary>OS Commander's operations, run for real</summary>\n\n```\n")
                    .append(operations).append("\n```\n\n</details>\n");
        }

        System.out.println(text);
        String summaryPage = System.getenv("GITHUB_STEP_SUMMARY");
        if (summaryPage != null) {
            Files.writeString(Path.of(summaryPage), text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
    }

    /** Each module's results: dframework-core/build/test-results/test/TEST-….xml. */
    private static List<Path> resultFiles() throws IOException {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> modules = Files.list(Path.of(""))) {
            for (Path module : modules.sorted().toList()) {
                Path results = module.resolve("build/test-results/test");
                if (Files.isDirectory(results)) {
                    try (Stream<Path> found = Files.list(results)) {
                        files.addAll(found.filter(file -> file.toString().endsWith(".xml")).sorted().toList());
                    }
                }
            }
        }
        return files;
    }

    /** Adds the test to {@code names}, with the start of the reason, if it has a {@code tag} inside. */
    private static void note(Element test, String tag, String name, List<String> names) {
        NodeList found = test.getElementsByTagName(tag);
        if (found.getLength() > 0) {
            String reason = ((Element) found.item(0)).getAttribute("message").replaceAll("\\s+", " ").strip();
            reason = reason.length() > 250 ? reason.substring(0, 250) + "…" : reason;
            names.add(name + (reason.isEmpty() ? "" : " - " + reason));
        }
    }

    private static void list(String heading, List<String> names, StringBuilder text) {
        if (!names.isEmpty()) {
            text.append("\n").append(heading).append(":\n\n");
            names.forEach(name -> text.append("- `").append(name.replace('`', '\'')).append("`\n"));
        }
    }
}

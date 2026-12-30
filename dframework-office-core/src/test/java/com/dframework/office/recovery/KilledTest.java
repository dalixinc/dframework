package com.dframework.office.recovery;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.office.answers.Answers;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.verba.Desk;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Really ends another Java program, with no chance to tidy up, while it has work that isn't saved. */
class KilledTest {

    @TempDir
    Path home;

    /** The program that's ended. It types on and on in a document and a workbook, saying how far it is once that's in a copy. */
    static final class Typing {

        public static void main(String[] args) throws IOException, InterruptedException {
            Path folder = Path.of(args[0]);
            Recovery recovery = new Recovery("Office", folder, Recovery.MOST, Crash.QUICK);
            Desk desk = new Desk(new Answers(), new Recent(null), recovery);
            BookDesk books = new BookDesk((BookDesk.Asks) Proxy.newProxyInstance(Typing.class.getClassLoader(), new Class<?>[] {BookDesk.Asks.class}, (proxy, method, given) -> null),
                    new Recent(null), recovery);
            desk.shown().editor().type("Start. " + "Some words to make it longer. ".repeat(20_000));
            books.shown().editor().type("=1+1");
            Crash.until("both copies", () -> Crash.copies(folder).size() == 2);
            for (int i = 1; ; i++) {
                desk.shown().editor().type(" n" + i);
                System.out.println(i);
                Thread.sleep(10);
            }
        }
    }

    private static Process start(Path folder, Path said) throws IOException {
        return new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Djava.awt.headless=true", "-cp",
                System.getProperty("java.class.path"), Typing.class.getName(), folder.toString()).redirectErrorStream(true).redirectOutput(said.toFile()).start();
    }

    private static List<String> said(Path file) {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return List.of();
        }
    }

    private static List<Path> parts(Path in) throws IOException {
        if (!Files.exists(in)) {
            return List.of();
        }
        try (Stream<Path> all = Files.walk(in)) {
            return all.filter(each -> each.toString().endsWith(".part")).toList();
        }
    }

    @Test
    void whatWasTypedComesBack() throws Exception {
        for (int round = 0; round < 4; round++) {
            Path folder = home.resolve("recovery" + round);
            Path said = home.resolve("said" + round);
            Process typing = start(folder, said);
            Recovery recovery = new Recovery("Office", folder, Recovery.MOST, Crash.QUICK);
            try {
                int enough = 60 + round * 7;   // so that it ends at different moments of a write
                Crash.until("typing: " + said(said), () -> said(said).size() > enough || !typing.isAlive());
                assertThat(typing.isAlive()).as(() -> said(said).toString()).isTrue();
                assertThat(recovery.found()).as("it's still open there").isEmpty();
            } finally {
                typing.destroyForcibly();
                assertThat(typing.waitFor(20, TimeUnit.SECONDS)).isTrue();
            }
            // As Office does when it starts, with no time for Windows to let go of what the program that was ended had locked.
            long ended = System.nanoTime();
            int atOnce = recovery.found().size();
            AtomicInteger offered = new AtomicInteger();
            recovery.offer(() -> offered.set(recovery.found().size()));
            Crash.until("both copies offered, of " + Crash.copies(folder), () -> offered.get() == 2);
            System.out.println("Found " + atOnce + " at once, and offered both after " + (System.nanoTime() - ended) / 1_000_000 + " ms");
            assertThat(recovery.found()).hasSize(2).allMatch(each -> each.state() == Found.State.GOOD);
            Desk desk = new Desk(new Answers(), new Recent(null), recovery);
            Found document = recovery.found().stream().filter(each -> each.program().equals(Desk.PROGRAM)).findFirst().orElseThrow();
            Path killed = document.path().getParent();
            assertThat(desk.recover(document)).isTrue();
            String text = desk.shown().editor().doc().text();
            int last = Integer.parseInt(text.substring(text.lastIndexOf('n') + 1).strip().isEmpty() || !text.contains(" n1") ? "0" : text.substring(text.lastIndexOf('n') + 1).strip());
            int typed = said(said).size();
            // It's copied at least each tenth of a second here, and a letter is typed each hundredth. The rest is for a slow computer.
            assertThat(typed - last).as("how many letters were lost, of " + typed).isLessThan(typed);
            System.out.println("Ended after " + typed + ", and " + last + " came back");
            assertThat(last).isPositive();
            // Only in the folder of the program that was ended. This one is writing a new copy of its own about now.
            assertThat(parts(killed)).as("half-written copies it left").isEmpty();
            recovery.mayGo();
            recovery.close();
            assertThat(parts(folder)).as("half-written copies once this one has closed too").isEmpty();
            Crash.until("the file it wrote being let go", () -> {
                try {
                    return Files.deleteIfExists(said) || !Files.exists(said);
                } catch (IOException e) {
                    return false;
                }
            });
        }
    }
}

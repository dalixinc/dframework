package com.dframework.office.recovery;

import static com.dframework.office.recovery.Crash.QUICK;
import static com.dframework.office.recovery.Crash.copies;
import static com.dframework.office.recovery.Crash.leave;
import static com.dframework.office.recovery.Crash.until;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.office.recovery.Found.State;
import com.dframework.office.recovery.Recovery.Kept;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Making, finding, guarding and deleting recovery copies, whatever work is in them. */
class RecoveryTest {

    @TempDir
    Path home;
    private final List<Recovery> open = new ArrayList<>();

    private Path folder() {
        return home.resolve("recovery");
    }

    private Recovery start() {
        return start(Recovery.MOST);
    }

    private Recovery start(long most) {
        Recovery recovery = new Recovery("Office", folder(), most, QUICK);
        open.add(recovery);
        return recovery;
    }

    @AfterEach
    void close() {
        open.forEach(Recovery::close);
    }

    private static Copy copy(String name, String words) {
        byte[] work = words.getBytes(StandardCharsets.UTF_8);
        return new Copy("verba", name, null, null, work, () -> Map.of("a", "b"), out -> out.write(work));
    }

    private static String words(Recovery recovery, Found found) throws IOException {
        return new String(recovery.read(found), StandardCharsets.UTF_8);
    }

    private static long s(double seconds) {
        return (long) (seconds * TimeUnit.SECONDS.toNanos(1));
    }

    @Test
    void copiesAfterAPauseAndSometimesWhileTypingGoesOn() {
        Timing usual = Timing.USUAL;
        assertThat(usual.next(s(100), s(100), 0, -1)).isEqualTo(s(102));
        assertThat(usual.next(s(100), s(109.5), 0, -1)).isEqualTo(s(110));
        // A copy that takes 2 seconds is made every 22, and one that takes 9 every 60.
        assertThat(usual.next(s(100), s(130), s(100), s(2))).isEqualTo(s(120));
        assertThat(usual.next(s(100), s(130), s(100), s(9))).isEqualTo(s(151));
        // One that takes longer than that is made as often as it can be.
        assertThat(usual.next(s(100), s(130), s(100), s(90))).isEqualTo(s(110));
    }

    @Test
    void theLatestWorkIsKeptUntilItIsSaved() throws IOException {
        Recovery recovery = start();
        Kept kept = recovery.keep();
        kept.changed(null);
        assertThat(folder()).doesNotExist();
        for (int i = 0; i <= 200; i++) {
            kept.changed(copy("a", "word " + i));
        }
        until("a copy", () -> copies(folder()).size() == 1);
        until("the last word", () -> {
            try {
                return new String(RecoveryFile.work(copies(folder()).getFirst()), StandardCharsets.UTF_8).equals("word 200");
            } catch (IOException e) {
                return false;
            }
        });
        assertThat(copies(folder())).hasSize(1);
        kept.changed(null);
        until("no copy", () -> copies(folder()).isEmpty());
    }

    @Test
    void onlyThisUserCanReadThem() throws IOException {
        FileStore store = Files.getFileStore(home);
        org.junit.jupiter.api.Assumptions.assumeTrue(store.supportsFileAttributeView("posix"));
        start().keep().changed(copy("a", "secret"));
        until("a copy", () -> copies(folder()).size() == 1);
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(folder()))).isEqualTo("rwx------");
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(copies(folder()).getFirst().getParent()))).isEqualTo("rwx------");
    }

    @Test
    void whatAnotherHasOpenIsLeftAlone() throws IOException {
        Recovery one = start();
        one.keep().changed(copy("a", "mine"));
        until("a copy", () -> copies(folder()).size() == 1);
        Recovery two = start();
        assertThat(two.found()).isEmpty();
        assertThat(one.found()).isEmpty();
        leave(folder());
        Found left = one.found().getFirst();
        Found same = two.found().getFirst();
        assertThat(words(two, same)).isEqualTo("mine");
        Kept kept = two.take(same);
        assertThat(one.found()).isEmpty();
        assertThatThrownBy(() -> one.take(left)).hasMessageContaining("Another copy of Office");
        assertThatThrownBy(() -> one.delete(left)).hasMessageContaining("Another copy of Office");
        kept.changed(copy("a", "mine again"));
        until("two copies", () -> copies(folder()).size() == 2);
        kept.discard();
        until("the other's", () -> copies(folder()).size() == 1);
    }

    @Test
    void openingOneDoesNotUseItUp() throws IOException {
        Recovery first = start();
        first.keep().changed(copy("a", "kept"));
        until("a copy", () -> copies(folder()).size() == 1);
        leave(folder());
        first.mayGo();
        first.close();
        Recovery second = start();
        second.take(second.found().getFirst());
        // It stops again before anything is changed.
        leave(folder());
        assertThat(start().found()).hasSize(1);
    }

    @Test
    void aDamagedOneOrOneFromAnotherVersionHidesNothing() throws IOException {
        Recovery recovery = start();
        recovery.keep().changed(copy("good", "fine"));
        until("a copy", () -> copies(folder()).size() == 1);
        for (int i = 0; i < 4; i++) {
            leave(folder());
        }
        // Each folder here has a copy of each before it, so only the newest one is wanted.
        List<Path> dead = new ArrayList<>(copies(folder()));
        byte[] good = Files.readAllBytes(dead.getFirst());
        for (Path each : dead) {
            if (!each.equals(dead.getFirst()) && recovery.found().stream().anyMatch(found -> found.path().equals(each))) {
                Files.delete(each);
            }
        }
        Path in = Files.createDirectory(folder().resolve("dead"));
        byte[] details = good.clone();
        details[RecoveryFile.MAGIC.length() + 60] ^= 1;
        byte[] work = good.clone();
        work[work.length - 40] ^= 1;
        byte[] later = good.clone();
        later[RecoveryFile.MAGIC.length() + 3] = 9;
        Files.write(in.resolve("good.recovery"), good);
        Files.write(in.resolve("details.recovery"), details);
        Files.write(in.resolve("work.recovery"), work);
        Files.write(in.resolve("later.recovery"), later);
        Files.write(in.resolve("short.recovery"), java.util.Arrays.copyOf(good, 50));
        Files.write(in.resolve("nothing.recovery"), new byte[0]);
        Files.write(in.resolve("half.part"), new byte[9]);
        Map<String, Found> found = new java.util.TreeMap<>();
        recovery.found().forEach(each -> found.put(each.path().getFileName().toString().replace(".recovery", ""), each));
        assertThat(found.get("good").state()).isEqualTo(State.GOOD);
        assertThat(words(recovery, found.get("good"))).isEqualTo("fine");
        assertThat(found.get("later").state()).isEqualTo(State.OTHER_VERSION);
        assertThat(List.of("details", "short", "nothing")).allMatch(each -> found.get(each).state() == State.DAMAGED);
        assertThatThrownBy(() -> recovery.read(found.get("work"))).hasMessageContaining("damaged");
        assertThat(in.resolve("work.recovery")).exists();
        assertThat(in.resolve("later.recovery")).hasBinaryContent(later);
        assertThat(in.resolve("half.part")).doesNotExist();
    }

    @Test
    void aHalfWrittenOneThatCannotBeDeletedHidesNothing() throws IOException {
        Recovery recovery = start();
        recovery.keep().changed(copy("a", "fine"));
        until("a copy", () -> copies(folder()).size() == 1);
        leave(folder());
        Path dead = recovery.found().getFirst().path().getParent();
        Files.createDirectories(dead.resolve("half.part").resolve("in the way"));   // can't be deleted on any system
        assertThat(words(recovery, recovery.found().getFirst())).isEqualTo("fine");
        recovery.take(recovery.found().getFirst());
        assertThat(recovery.found()).isEmpty();
    }

    @Test
    void whatIsLetGoSoonAfterItStartsIsOfferedToo() throws Exception {
        Recovery one = start();
        one.keep().changed(copy("a", "mine"));
        until("a copy", () -> copies(folder()).size() == 1);
        leave(folder());
        leave(folder());
        List<Path> dead = one.found().stream().map(each -> each.path().getParent()).distinct().toList();
        Recovery two = start();
        List<Integer> offered = java.util.Collections.synchronizedList(new ArrayList<>());
        FileChannel first = FileChannel.open(dead.getFirst().resolve("in-use.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileChannel second = FileChannel.open(dead.getLast().resolve("in-use.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try (first; second) {
            first.lock();
            second.lock();
            two.offer(Duration.ofMillis(20), 500, () -> offered.add(two.found().size()));
            Thread.sleep(200);
            assertThat(offered).as("both are held still, and so is what's open").isEmpty();
            first.close();
            until("one is offered", () -> offered.size() == 1);
            second.close();
            until("the other is too", () -> offered.size() == 2);
            Thread.sleep(200);
            assertThat(offered).as("each is offered once").hasSize(2);
        }
    }

    /** Otherwise it could still put a lock in a folder that's being deleted. */
    @Test
    void nothingIsLookedForOnceItIsClosed() throws Exception {
        start().keep().changed(copy("a", "mine"));
        until("a copy", () -> copies(folder()).size() == 1);
        leave(folder());
        for (int i = 0; i < 300; i++) {
            AtomicInteger begun = new AtomicInteger();
            Recovery recovery = new Recovery("Office", folder(), Recovery.MOST, QUICK);
            recovery.offer(Duration.ofNanos(1), Integer.MAX_VALUE, begun::incrementAndGet);
            until("it's looking", () -> begun.get() == 1);
            recovery.close();
            assertThat(recovery.isLooking()).as("close " + i).isFalse();
        }
    }

    @Test
    void oneThatIsHeldForAMomentCanBeOpened() throws Exception {
        Recovery recovery = start();
        recovery.keep().changed(copy("a", "mine"));
        until("a copy", () -> copies(folder()).size() == 1);
        leave(folder());
        Found found = recovery.found().getFirst();
        FileChannel looking = FileChannel.open(found.path().resolveSibling("in-use.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        looking.lock();
        Thread other = Thread.ofVirtual().start(() -> {
            try {
                Thread.sleep(60);
                looking.close();
            } catch (IOException | InterruptedException e) {
                throw new AssertionError(e);
            }
        });
        assertThat(words(recovery, found)).isEqualTo("mine");
        other.join();
    }

    @Test
    void atTheLimitWorkThatHasACopyIsStillKept() throws IOException {
        Recovery recovery = start(2000);
        Kept one = recovery.keep();
        one.changed(copy("one", "1".repeat(1200)));
        until("a copy", () -> copies(folder()).size() == 1);
        Kept two = recovery.keep();
        two.changed(copy("two", "2".repeat(1200)));
        until("it's said", () -> !recovery.unprotected().isEmpty());
        assertThat(recovery.unprotected()).singleElement().satisfies(each -> {
            assertThat(each.name()).isEqualTo("two");
            assertThat(each.why()).contains("limit of 2000 bytes");
        });
        one.changed(copy("one", "1".repeat(5000)));
        until("one is up to date", () -> copies(folder()).stream().anyMatch(each -> each.toFile().length() > 5000));
        assertThat(copies(folder())).hasSize(1);
        assertThat(recovery.unprotected()).hasSize(1);
        one.discard();   // which makes room, and it's tried again though nothing more is typed
        until("two has one", () -> recovery.unprotected().isEmpty() && copies(folder()).size() == 1);
    }

    @Test
    void whatCannotBeWrittenIsSaidAndTriedAgain() throws IOException {
        Files.writeString(folder(), "in the way");
        Recovery recovery = start();
        List<String> told = java.util.Collections.synchronizedList(new ArrayList<>());
        recovery.onChange(() -> told.add(recovery.unprotected().toString()));
        Kept kept = recovery.keep();
        kept.changed(copy("a", "one"));
        until("it's said", () -> recovery.unprotected().size() == 1);
        for (int i = 0; i < 5; i++) {
            kept.changed(copy("a", "more " + i));
        }
        assertThat(told).hasSize(1);
        Files.delete(folder());
        until("it's written", () -> recovery.unprotected().isEmpty() && copies(folder()).size() == 1);
        assertThat(told).last().isEqualTo("[]");
    }

    @Test
    void afterAFailureTypingTriesAgainSoon() throws IOException {
        Files.writeString(folder(), "in the way");
        Recovery recovery = new Recovery("Office", folder(), Recovery.MOST, new Timing(Duration.ofMillis(20), Duration.ofMillis(100), Duration.ofHours(1), 1));
        open.add(recovery);
        Kept kept = recovery.keep();
        kept.changed(copy("a", "one"));
        until("it's said", () -> recovery.unprotected().size() == 1);
        Files.delete(folder());
        kept.changed(copy("a", "two"));
        until("it's written", () -> recovery.unprotected().isEmpty() && copies(folder()).size() == 1);
    }

    @Test
    void aWriteThatFailsHalfWayLeavesTheLastGoodCopy() throws IOException {
        Recovery recovery = start();
        Kept kept = recovery.keep();
        kept.changed(copy("a", "good"));
        until("a copy", () -> copies(folder()).size() == 1);
        kept.changed(new Copy("verba", "a", null, null, new Object(), Map::of, out -> {
            out.write(new byte[200_000]);
            throw new java.nio.file.FileSystemException("a", null, "No space left on device");
        }));
        until("it's said", () -> !recovery.unprotected().isEmpty());
        assertThat(recovery.unprotected().getFirst().why()).contains("No space left on device.");
        assertThat(new String(RecoveryFile.work(copies(folder()).getFirst()), StandardCharsets.UTF_8)).isEqualTo("good");
        try (Stream<Path> all = Files.walk(folder())) {
            assertThat(all.filter(each -> each.toString().endsWith(".part"))).isEmpty();
        }
    }

    @Test
    void turnedOffItMakesNoMoreButKeepsWhatThereIs() throws Exception {
        Recovery recovery = start();
        Kept kept = recovery.keep();
        kept.changed(copy("a", "one"));
        until("a copy", () -> copies(folder()).size() == 1);
        recovery.on(false);
        assertThat(start().on()).isFalse();
        byte[] before = Files.readAllBytes(copies(folder()).getFirst());
        kept.changed(copy("a", "two"));
        Thread.sleep(QUICK.steady().toMillis() * 3);
        assertThat(copies(folder()).getFirst()).hasBinaryContent(before);
        assertThat(recovery.unprotected()).isEmpty();
        assertThat(recovery.openCopies()).isEqualTo(1);
        recovery.forgetOpen();
        until("none", () -> copies(folder()).isEmpty());
        recovery.on(true);
        until("one again", () -> copies(folder()).size() == 1);
    }

    @Test
    void whatIsLeftWhenItCloses() throws IOException {
        Recovery slow = new Recovery("Office", folder(), Recovery.MOST, new Timing(Duration.ofHours(1), Duration.ofHours(1), Duration.ofHours(1), 1));
        slow.keep().changed(copy("a", "typed just before the computer was shut down"));
        slow.close();
        Recovery next = start();
        assertThat(next.found()).hasSize(1);
        Kept kept = next.take(next.found().getFirst());
        next.mayGo();
        kept.changed(copy("a", "but then it was changed, not closed"));
        next.close();
        Recovery last = start();
        assertThat(words(last, last.found().getFirst())).startsWith("but then");
        last.take(last.found().getFirst());
        last.mayGo();
        last.close();
        assertThat(copies(folder())).isEmpty();
        try (Stream<Path> all = Files.list(folder())) {
            assertThat(all).isEmpty();
        }
    }
}

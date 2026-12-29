package com.dframework.core.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.login.LoginDesk.Option;
import com.dframework.core.login.LoginDesk.Said;
import com.dframework.core.login.LoginDesk.Section;
import com.dframework.core.login.LoginDesk.What;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The optional login that every App Deck can use: its rules, and what its screens offer. */
class LoginTest {

    private static final String GOOD = "correct horse";
    private static final String OTHER = "battery staple";

    @TempDir
    Path folder;

    private final Ticking clock = new Ticking();

    private static final class Ticking extends Clock {

        private Instant now = Instant.parse("2026-12-29T09:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @AfterEach
    void nobody() {
        LoginNow.set(null);
    }

    private Logins logins(DeckLogin rules) {
        return new Logins("Sketch", rules, folder, clock);
    }

    private LoginDesk desk() {
        return desk(DeckLogin.OFFERED);
    }

    private LoginDesk desk(DeckLogin rules) {
        return new LoginDesk(logins(rules), true, "here", Optional.empty());
    }

    private static Said press(LoginDesk desk, String button, String... typed) {
        Map<String, char[]> fields = new HashMap<>();
        for (int i = 0; i < typed.length; i += 2) {
            fields.put(typed[i], typed[i + 1].toCharArray());
        }
        return desk.press(button, fields);
    }

    private static Said turnOn(LoginDesk desk) {
        return press(desk, "on", "name", "Dana", "new", GOOD, "again", GOOD);
    }

    private static List<String> buttons(LoginDesk desk) throws LoginException {
        return desk.screen().sections().stream().map(Section::buttons).flatMap(List::stream).map(Option::id).toList();
    }

    /** The id of someone the owner can see. */
    private static String person(LoginDesk owner, String name) throws LoginException {
        return owner.screen().sections().stream().flatMap(section -> section.fields().stream()).filter(field -> field.key().equals("person"))
                .flatMap(field -> field.options().stream()).filter(each -> each.label().startsWith(name + " ")).findFirst().orElseThrow().id();
    }

    private LoginDesk ownerWithSam() {
        LoginDesk owner = desk();
        turnOn(owner);
        assertThat(press(owner, "add", "added", "Sam", "level", "User", "first", GOOD, "firstAgain", GOOD).bad()).isFalse();
        return owner;
    }

    @Test
    void isOffAtFirstAndLeavesNothingBehind() throws Exception {
        LoginDesk desk = desk();
        assertThat(desk.needed()).isFalse();
        assertThat(desk.in()).isTrue();
        assertThat(desk.who()).isEmpty();
        assertThat(buttons(desk)).containsExactly("on");
        assertThat(folder).isEmptyDirectory();
    }

    @Test
    void theOwnerTurnsItOnAndOffAndTheOtherVersionsFollow() throws Exception {
        LoginDesk swing = desk();
        LoginDesk browser = desk();
        assertThat(press(swing, "on", "name", "Dana", "new", "short", "again", "short").bad()).isTrue();
        assertThat(press(swing, "on", "name", " ", "new", GOOD, "again", GOOD).bad()).isTrue();
        assertThat(press(swing, "on", "name", "Dana", "new", GOOD, "again", OTHER).bad()).isTrue();
        assertThat(browser.needed()).isFalse();

        assertThat(turnOn(swing).what()).isEqualTo(What.IN);
        assertThat(swing.who().orElseThrow().owner()).isTrue();
        assertThat(swing.who().orElseThrow().place()).as("what they did before is still theirs").isEmpty();
        assertThat(browser.in()).isFalse();
        assertThat(buttons(browser)).containsExactly("in");
        assertThat(turnOn(browser).message()).as("someone who gets there second").isNotEmpty();

        assertThat(press(swing, "off").bad()).isFalse();
        assertThat(browser.in()).isTrue();
        // Once there's an owner, only they can turn it on again.
        assertThat(press(browser, "on", "name", "Mallory", "new", GOOD, "again", GOOD).bad()).isTrue();
        assertThat(browser.needed()).isFalse();
        assertThat(press(browser, "on", "name", "dana", "new", GOOD).what()).isEqualTo(What.IN);
    }

    @Test
    void aWrongPasswordIsRefusedAndTheWaitsGrow() {
        LoginDesk owner = ownerWithSam();
        press(owner, "out");
        String wrong = press(owner, "in", "name", "Dana", "password", OTHER).message();
        assertThat(press(owner, "in", "name", "Nobody", "password", OTHER).message()).as("doesn't say who there is").isEqualTo(wrong);
        for (int i = 2; i < Waits.TRIES; i++) {
            press(owner, "in", "name", "Dana", "password", OTHER);
        }
        assertThat(press(owner, "in", "name", "Dana", "password", GOOD).message()).contains("Try again in 30 seconds");
        clock.now = clock.now.plusSeconds(31);
        assertThat(press(owner, "in", "name", "Dana", "password", OTHER).message()).isEqualTo(wrong);
        assertThat(press(owner, "in", "name", "Dana", "password", GOOD).message()).contains("Try again in 60 seconds");
        clock.now = clock.now.plusSeconds(61);
        assertThat(press(owner, "in", "name", "Dana", "password", GOOD).what()).isEqualTo(What.IN);
    }

    @Test
    void aNewPasswordEndsTheirOtherLogins() throws Exception {
        LoginDesk one = desk();
        turnOn(one);
        LoginDesk two = desk();
        press(two, "in", "name", "Dana", "password", GOOD);
        assertThat(press(one, "change", "password", OTHER, "new", OTHER, "again", OTHER).bad()).isTrue();
        assertThat(press(one, "change", "password", GOOD, "new", OTHER, "again", OTHER).bad()).isFalse();
        assertThat(one.in()).isTrue();
        assertThat(two.in()).isFalse();
        assertThat(press(two, "in", "name", "Dana", "password", GOOD).bad()).isTrue();
        assertThat(press(two, "in", "name", "Dana", "password", OTHER).bad()).isFalse();
    }

    @Test
    void someoneTurnedOffIsOutAtOnceAndOnlyTheOwnerRunsIt() throws Exception {
        LoginDesk owner = ownerWithSam();
        LoginDesk sam = desk();
        assertThat(press(sam, "in", "name", "sam", "password", GOOD).what()).isEqualTo(What.IN);
        assertThat(buttons(sam)).containsExactly("out", "change");
        String id = person(owner, "Sam");
        for (String button : List.of("off", "add", "reset", "let", "stop")) {
            assertThat(press(sam, button, "person", id, "added", "Eve", "level", "User", "first", GOOD, "firstAgain", GOOD, "fresh", GOOD,
                    "freshAgain", GOOD).message()).as(button).isEqualTo("Only the owner can do that.");
        }
        assertThat(press(owner, "stop", "person", id).bad()).isFalse();
        assertThat(sam.in()).isFalse();
        assertThat(press(sam, "in", "name", "Sam", "password", GOOD).message()).contains("Ask the owner");
        press(owner, "let", "person", id);
        press(owner, "reset", "person", id, "fresh", OTHER, "freshAgain", OTHER);
        assertThat(press(sam, "in", "name", "Sam", "password", GOOD).bad()).isTrue();
        assertThat(press(sam, "in", "name", "Sam", "password", OTHER).bad()).isFalse();
        assertThat(press(owner, "stop", "person", owner.who().orElseThrow().id()).message()).contains("the owner");
        assertThat(press(owner, "add", "added", "SAM", "level", "User", "first", GOOD, "firstAgain", GOOD).bad()).isTrue();
        assertThat(press(owner, "add", "added", "Eve", "level", "Owner", "first", GOOD, "firstAgain", GOOD).bad()).isTrue();
    }

    @Test
    void anAppDeckCanAddLevelsOrLetOnlyTheOwnerIn() throws Exception {
        LoginDesk owner = desk(DeckLogin.OFFERED.withLevels("Reviewer"));
        turnOn(owner);
        assertThat(press(owner, "add", "added", "Sam", "level", "Reviewer", "first", GOOD, "firstAgain", GOOD).bad()).isFalse();
        // The same people, in an App Deck that's only for its owner.
        LoginDesk sam = desk(DeckLogin.OFFERED_TO_OWNER);
        assertThat(press(sam, "in", "name", "Sam", "password", GOOD).message()).contains("Ask the owner");
        assertThat(press(sam, "in", "name", "Dana", "password", GOOD).bad()).isFalse();
        assertThat(buttons(sam)).containsExactly("out", "change", "off");
        assertThat(press(sam, "add", "added", "Eve", "level", "User", "first", GOOD, "firstAgain", GOOD).message()).contains("Only the owner can log in");
    }

    @Test
    void whenOthersCanConnectItsOnAndTheSettingsGiveTheFirstPassword() throws Exception {
        Logins logins = logins(DeckLogin.OFFERED);
        assertThatThrownBy(() -> logins.readyForOthers(OwnerSetting.read(Map.of()))).isInstanceOf(LoginException.class)
                .hasMessageContaining(OwnerSetting.PASSWORD);
        assertThatThrownBy(() -> logins.readyForOthers(OwnerSetting.read(Map.of(OwnerSetting.PASSWORD, "short"))))
                .isInstanceOf(LoginException.class);
        assertThat(logins.hasOwner()).isFalse();

        LoginDesk others = new LoginDesk(logins, false, "10.0.0.9", Optional.empty());
        assertThat(others.in()).isFalse();
        assertThat(turnOn(others).bad()).as("claiming it by getting there first").isTrue();
        assertThat(logins.hasOwner()).isFalse();

        Path secret = Files.writeString(folder.resolve("secret"), GOOD + "\n");
        logins.readyForOthers(OwnerSetting.read(Map.of(OwnerSetting.PASSWORD_FILE, secret.toString(), OwnerSetting.NAME, "Dana")));
        assertThat(logins.asks()).as("locally").isFalse();
        assertThat(others.in()).isFalse();
        assertThat(press(others, "in", "name", "Dana", "password", GOOD).bad()).isFalse();
        assertThat(buttons(others)).doesNotContain("off");
        assertThat(press(others, "off").bad()).isTrue();
        // Once there's an owner, the settings don't change their password.
        logins.readyForOthers(OwnerSetting.read(Map.of(OwnerSetting.PASSWORD, OTHER)));
        assertThat(press(new LoginDesk(logins, false, "x", Optional.empty()), "in", "name", "Dana", "password", OTHER).bad()).isTrue();
    }

    @Test
    void passwordsAreKeptOnlyAsHashesInAFileForTheirOwner() throws Exception {
        ownerWithSam();
        Path file = folder.resolve(Logins.FILE);
        assertThat(Files.readString(file)).contains("Dana", "Sam").doesNotContain(GOOD);
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(file))).isEqualTo("rw-------");
        }
        assertThat(OwnerSetting.read(Map.of(OwnerSetting.PASSWORD, GOOD)).toString()).doesNotContain(GOOD);
        char[] typed = GOOD.toCharArray();
        desk().press("in", new HashMap<>(Map.of("name", "Dana".toCharArray(), "password", typed)));
        assertThat(typed).containsOnly('\0');
    }

    @Test
    void aFileThatCantBeReadLetsNobodyIn() throws Exception {
        for (String broken : List.of("", "{", "{}", "{\"asks\": false}", "{\"asks\": false, \"people\": [{\"name\": \"Dana\"}]}")) {
            Files.writeString(folder.resolve(Logins.FILE), broken);
            LoginDesk desk = desk();
            assertThatThrownBy(desk::in).as(broken).isInstanceOf(LoginException.class).hasMessageContaining(Logins.FILE);
            assertThat(turnOn(desk).bad()).as(broken).isTrue();
            assertThat(Files.readString(folder.resolve(Logins.FILE))).isEqualTo(broken);
        }
    }

    @Test
    void eachPersonHasTheirOwnFolder() {
        LoginDesk owner = ownerWithSam();
        LoginDesk sam = desk();
        press(sam, "in", "name", "Sam", "password", GOOD);
        assertThat(LoginNow.folder(folder)).isEqualTo(folder);
        LoginNow.set(owner.who().orElseThrow());
        assertThat(LoginNow.folder(folder)).isEqualTo(folder);
        LoginNow.set(sam.who().orElseThrow());
        Path sams = LoginNow.folder(folder);
        assertThat(sams).startsWithRaw(folder.resolve("people")).isNotEqualTo(folder.resolve("people"));
        assertThat(LoginNow.someoneElses(folder, sams.resolve("a.png"))).isFalse();
        assertThat(LoginNow.someoneElses(folder, sams.resolve("../eve/a.png"))).isTrue();
        LoginNow.set(owner.who().orElseThrow());
        assertThat(LoginNow.someoneElses(folder, sams.resolve("a.png"))).isTrue();
    }

    @Test
    void aBrowsersTokenChangesWithEachLoginAndIsForgotten() {
        WebSessions<String> sessions = new WebSessions<>("sketch", clock);
        String first = sessions.keep(List.of(), "Dana", false);
        assertThat(first).contains("HttpOnly", "SameSite=Strict").doesNotContain("Secure");
        List<String> had = List.of("other=1; " + first.substring(0, first.indexOf(';')));
        assertThat(sessions.find(had)).contains("Dana");
        String second = sessions.keep(had, "Dana again", true);
        assertThat(second).contains("Secure");
        assertThat(sessions.find(had)).isEmpty();
        List<String> has = List.of(second.substring(0, second.indexOf(';')));
        clock.now = clock.now.plus(WebSessions.IDLE).minusSeconds(1);
        assertThat(sessions.find(has)).contains("Dana again");
        clock.now = clock.now.plus(WebSessions.IDLE).plus(Duration.ofSeconds(1));
        assertThat(sessions.find(has)).isEmpty();
    }
}

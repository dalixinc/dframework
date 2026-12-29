package com.dframework.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.login.OwnerSetting;
import com.dframework.tracker.data.LoginResult;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A database that 4.4.51 made, before the login's shared parts moved to dframework-core, with passwords for alex and tom. */
class ExistingDatabaseTest {

    @TempDir
    Path folder;

    private static LoginResult login(Tracker tracker, String name, String password) throws Exception {
        return tracker.store().login(name, password.toCharArray());
    }

    @Test
    void opensWithTheSamePasswordsAndAccess() throws Exception {
        try (InputStream in = new GZIPInputStream(ExistingDatabaseTest.class.getResourceAsStream("tracker-4.4.51.db.gz"))) {
            Files.copy(in, folder.resolve("tracker.db"));
        }
        Tracker tracker = TestTracker.open(folder);
        assertThat(login(tracker, "alex", "the old password of alex")).isInstanceOfSatisfying(LoginResult.In.class,
                in -> assertThat(in.session().template()).isEqualTo("Super User"));
        assertThat(login(tracker, "tom", "the old password of tom")).isInstanceOfSatisfying(LoginResult.In.class,
                in -> assertThat(in.session().template()).isEqualTo("Worker"));
        assertThat(login(tracker, "tom", "the old password of alex")).isInstanceOf(LoginResult.Refused.class);
        assertThat(login(tracker, "priya", "")).isInstanceOf(LoginResult.NeedsPassword.class);
        // Alex can give the others theirs, so a server for other computers needs nothing more, and changes nothing.
        tracker.store().readyForOthers(OwnerSetting.read(Map.of(OwnerSetting.PASSWORD, "another password")));
        assertThat(login(tracker, "alex", "the old password of alex")).isInstanceOf(LoginResult.In.class);
    }
}

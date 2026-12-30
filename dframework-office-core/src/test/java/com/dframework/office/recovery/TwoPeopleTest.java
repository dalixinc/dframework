package com.dframework.office.recovery;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.core.login.DeckLogin;
import com.dframework.core.login.LoginNow;
import com.dframework.core.login.Who;
import com.dframework.office.OfficeInfo;
import com.dframework.office.answers.Answers;
import com.dframework.office.verba.Desk;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Two people who log in to the same Office, one after the other. */
class TwoPeopleTest {

    @TempDir
    Path home;
    private String was;

    @BeforeEach
    void moveIn() {
        OfficeInfo.closeRecovery();
        was = System.setProperty("user.home", home.toString());
    }

    @AfterEach
    void moveOut() {
        OfficeInfo.closeRecovery();
        LoginNow.set(null);
        System.setProperty("user.home", was);
    }

    private static Recovery as(Who who) {
        LoginNow.set(who);
        return OfficeInfo.recovery();
    }

    @Test
    void eachSeesOnlyTheirOwn() {
        Who sam = new Who("sam-1", "Sam", DeckLogin.USER, "1");
        Who kim = new Who("kim-1", "Kim", DeckLogin.USER, "1");
        Recovery sams = as(sam);
        new Desk(new Answers(), new Recent(null), sams).shown().editor().type("Sam's");
        // Sam logs out with that not saved, and Kim logs in.
        assertThat(as(kim).found()).isEmpty();
        assertThat(OfficeInfo.recovery().folder()).isNotEqualTo(sams.folder());
        assertThat(as(null).found()).as("the owner").isEmpty();
        assertThat(as(sam).found()).hasSize(1);
        assertThat(OfficeInfo.recovery().on()).isTrue();
    }
}

package com.dframework.fx.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.login.DeckLogin;
import com.dframework.core.login.LoginNow;
import com.dframework.core.login.Logins;
import com.dframework.fx.FxToolkit;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The login's window before an App Deck opens. The App Decks' own tests use the one inside. */
class FxLoginTest {

    private static final String PASSWORD = "correct horse";

    @TempDir
    Path folder;

    private Logins logins;

    @BeforeAll
    static void start() {
        FxToolkit.start();
        Platform.setImplicitExit(false);
    }

    @BeforeEach
    void make() {
        logins = new Logins("Sketch", DeckLogin.OFFERED, folder, Clock.systemUTC());
    }

    @AfterEach
    void nobody() {
        LoginNow.set(null);
    }

    private static Stream<Node> all(Parent parent) {
        return parent.getChildrenUnmodifiable().stream()
                .flatMap(each -> each instanceof Parent inside ? Stream.concat(Stream.of(each), all(inside)) : Stream.of(each));
    }

    private static <T extends Node> T named(Stage in, Class<T> type, String id) {
        return all(in.getScene().getRoot()).filter(each -> id.equals(each.getId())).map(type::cast).findFirst().orElseThrow();
    }

    private static Stage showing() throws Exception {
        for (int i = 0; i < 200; i++) {
            Stage found = FxToolkit.onFx(() -> Window.getWindows().stream().filter(Window::isShowing).filter(Stage.class::isInstance)
                    .map(Stage.class::cast).filter(stage -> "Log in to Sketch".equals(stage.getTitle())).findFirst().orElse(null));
            if (found != null) {
                return found;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no login");
    }

    private CompletableFuture<Boolean> enter() {
        CompletableFuture<Boolean> in = new CompletableFuture<>();
        Platform.runLater(() -> in.complete(new FxLogin(logins, List.of(), scene -> new Button("Help")).enter()));
        return in;
    }

    private static void logIn(Stage stage, String name, String password) throws Exception {
        FxToolkit.onFx(() -> {
            named(stage, TextField.class, "name").setText(name);
            named(stage, TextField.class, "password").setText(password);
            named(stage, Button.class, "in").fire();
            return null;
        });
    }

    @Test
    void opensStraightAwayWithTheLoginOff() throws Exception {
        assertThat(enter().get(5, TimeUnit.SECONDS)).isTrue();
        assertThat(LoginNow.who()).isEmpty();
    }

    @Test
    void asksUntilThePasswordIsRight() throws Exception {
        logins.turnOn("test", "Dana", PASSWORD.toCharArray(), PASSWORD.toCharArray());
        CompletableFuture<Boolean> in = enter();
        Stage stage = showing();
        logIn(stage, "Dana", "wrong password");
        assertThat(FxToolkit.onFx(() -> named(stage, Label.class, "message").getText())).contains("don't match");
        assertThat(FxToolkit.onFx(() -> named(stage, TextField.class, "password").getText())).isEmpty();
        assertThat(in).isNotDone();
        logIn(stage, "Dana", PASSWORD);
        assertThat(in.get(5, TimeUnit.SECONDS)).isTrue();
        assertThat(LoginNow.who().orElseThrow().label()).isEqualTo("Dana (Owner)");
    }

    @Test
    void closingItIsNotGettingIn() throws Exception {
        logins.turnOn("test", "Dana", PASSWORD.toCharArray(), PASSWORD.toCharArray());
        CompletableFuture<Boolean> in = enter();
        Stage stage = showing();
        FxToolkit.onFx(() -> {
            stage.close();
            return null;
        });
        assertThat(in.get(5, TimeUnit.SECONDS)).isFalse();
        assertThat(LoginNow.who()).isEmpty();
    }
}

package com.dframework.swing.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import com.dframework.core.login.DeckLogin;
import com.dframework.core.login.LoginNow;
import com.dframework.core.login.Logins;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The login's window before an App Deck opens. The App Decks' own tests use the one inside. */
class DLoginTest {

    private static final String PASSWORD = "correct horse";

    @TempDir
    Path folder;

    private Logins logins;

    @BeforeEach
    void start() {
        assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        logins = new Logins("Sketch", DeckLogin.OFFERED, folder, Clock.systemUTC());
    }

    @AfterEach
    void close() throws Exception {
        LoginNow.set(null);
        SwingUtilities.invokeAndWait(() -> Arrays.stream(Window.getWindows()).forEach(Window::dispose));
    }

    private static <T> T onSwing(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static Stream<Component> all(Container container) {
        return Arrays.stream(container.getComponents())
                .flatMap(each -> each instanceof Container inside ? Stream.concat(Stream.of(each), all(inside)) : Stream.of(each));
    }

    private static <T extends Component> T named(Container in, Class<T> type, String name) {
        return all(in).filter(each -> name.equals(each.getName())).map(type::cast).findFirst().orElseThrow();
    }

    private static JDialog showing() throws Exception {
        for (int i = 0; i < 200; i++) {
            JDialog found = onSwing(() -> Arrays.stream(Window.getWindows()).filter(Window::isShowing).filter(JDialog.class::isInstance)
                    .map(JDialog.class::cast).findFirst().orElse(null));
            if (found != null) {
                return found;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no login");
    }

    private static CompletableFuture<Boolean> enter(DLogin login) {
        CompletableFuture<Boolean> in = new CompletableFuture<>();
        SwingUtilities.invokeLater(() -> in.complete(login.enter()));
        return in;
    }

    private static void logIn(JDialog dialog, String name, String password) throws Exception {
        onSwing(() -> {
            named(dialog, JTextComponent.class, "name").setText(name);
            named(dialog, JTextComponent.class, "password").setText(password);
            named(dialog, JButton.class, "in").doClick(0);
            return null;
        });
    }

    @Test
    void opensStraightAwayWithTheLoginOff() throws Exception {
        assertThat(enter(new DLogin(logins, List.of(), dialog -> new JButton("Help"))).get(5, TimeUnit.SECONDS)).isTrue();
        assertThat(LoginNow.who()).isEmpty();
    }

    @Test
    void asksUntilThePasswordIsRight() throws Exception {
        logins.turnOn("test", "Dana", PASSWORD.toCharArray(), PASSWORD.toCharArray());
        CompletableFuture<Boolean> in = enter(new DLogin(logins, List.of(), dialog -> new JButton("Help")));
        JDialog dialog = showing();
        assertThat(dialog.getTitle()).isEqualTo("Log in to Sketch");
        logIn(dialog, "Dana", "wrong password");
        assertThat(onSwing(() -> named(dialog, JTextComponent.class, "message").getText())).contains("don't match");
        assertThat(onSwing(() -> named(dialog, JTextComponent.class, "password").getText())).isEmpty();
        assertThat(in).isNotDone();
        logIn(dialog, "Dana", PASSWORD);
        assertThat(in.get(5, TimeUnit.SECONDS)).isTrue();
        assertThat(LoginNow.who().orElseThrow().label()).isEqualTo("Dana (Owner)");
    }

    @Test
    void closingItIsNotGettingIn() throws Exception {
        logins.turnOn("test", "Dana", PASSWORD.toCharArray(), PASSWORD.toCharArray());
        CompletableFuture<Boolean> in = enter(new DLogin(logins, List.of(), dialog -> new JButton("Help")));
        JDialog dialog = showing();
        SwingUtilities.invokeLater(dialog::dispose);
        assertThat(in.get(5, TimeUnit.SECONDS)).isFalse();
        assertThat(LoginNow.who()).isEmpty();
    }
}

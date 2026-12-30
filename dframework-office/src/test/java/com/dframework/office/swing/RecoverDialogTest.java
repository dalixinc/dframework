package com.dframework.office.swing;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.office.Recovering;
import com.dframework.office.answers.Answers;
import com.dframework.office.recovery.Found;
import com.dframework.office.recovery.Recovery;
import com.dframework.office.recovery.Timing;
import com.dframework.office.verba.Desk;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Recover Documents window in Swing, and the sign in the status line. */
class RecoverDialogTest {

    private static final Timing QUICK = new Timing(Duration.ofMillis(20), Duration.ofMillis(100), Duration.ofMillis(300), 1);

    @TempDir
    Path home;
    private final Answers answers = new Answers();
    private Recovery recovery;
    private Desk desk;

    private Path folder() {
        return home.resolve("recovery");
    }

    private void start() {
        recovery = new Recovery("Office", folder(), Recovery.MOST, QUICK);
        desk = new Desk(answers, new Recent(null), recovery);
    }

    @AfterEach
    void stop() {
        recovery.mayGo();
        recovery.close();
    }

    /** Leaves some work that wasn't saved, and starts again. */
    private void left(String... words) {
        start();
        for (int i = 0; i < words.length; i++) {
            if (i > 0) {
                desk.startNew();
            }
            desk.shown().editor().type(words[i]);
        }
        recovery.close();   // with a last copy of each
        start();
    }

    private RecoverDialog dialog() {
        return new RecoverDialog(null, recovery, new Recovering.Screen() {
            @Override
            public boolean verba(Found found) {
                return desk.recover(found);
            }

            @Override
            public boolean numeri(Found found) {
                return false;
            }

            @Override
            public int choose(String title, String words, String... choices) {
                return answers.choose(title, words, choices);
            }

            @Override
            public void problem(String title, String words) {
                answers.problem(title, words);
            }
        });
    }

    private static List<JButton> buttons(Container in, String text) {
        List<JButton> all = new ArrayList<>();
        for (Component each : in.getComponents()) {
            if (each instanceof JButton button && button.getText().equals(text)) {
                all.add(button);
            } else if (each instanceof Container inside) {
                all.addAll(buttons(inside, text));
            }
        }
        return all;
    }

    private static void until(String what, BooleanSupplier so) throws Exception {
        long end = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        boolean[] is = new boolean[1];
        while (!is[0]) {
            assertThat(System.nanoTime()).as("It never came to: " + what).isLessThan(end);
            Thread.sleep(10);
            SwingUtilities.invokeAndWait(() -> is[0] = so.getAsBoolean());
        }
    }

    @Test
    void opensOneAndDeletesTheOther() throws Exception {
        left("one", "two");
        SwingUtilities.invokeAndWait(() -> {
            RecoverDialog dialog = dialog();
            try {
                assertThat(dialog.intro.getText()).contains(Recovering.FOUND);
                assertThat(dialog.later.getText()).isEqualTo("Decide Later");
                assertThat(buttons(dialog.list, "Open")).hasSize(2);
                buttons(dialog.list, "Open").getFirst().doClick();
                assertThat(desk.shown().title()).endsWith("(recovered)");
                assertThat(buttons(dialog.list, "Open")).hasSize(1);
                answers.choices.add(1);   // Cancel
                buttons(dialog.list, "Delete\u2026").getFirst().doClick();
                assertThat(recovery.found()).hasSize(1);
                answers.choices.add(0);
                dialog.deleteAll.doClick();
                assertThat(recovery.found()).isEmpty();
                assertThat(dialog.intro.getText()).contains(Recovering.NONE);
                assertThat(dialog.deleteAll.isEnabled()).isFalse();
                assertThat(dialog.later.getText()).isEqualTo("Close");
            } finally {
                dialog.dispose();
            }
        });
    }

    @Test
    void whatIsFoundLaterIsListedToo() throws Exception {
        start();
        Recovery other = new Recovery("Office", folder(), Recovery.MOST, QUICK);
        new Desk(answers, new Recent(null), other).shown().editor().type("one");
        SwingUtilities.invokeAndWait(() -> {
            RecoverDialog dialog = dialog();
            try {
                assertThat(buttons(dialog.list, "Open")).isEmpty();
                other.close();
                dialog.again();
                assertThat(buttons(dialog.list, "Open")).hasSize(1);
                assertThat(dialog.later.getText()).isEqualTo("Decide Later");
            } finally {
                dialog.dispose();
            }
        });
    }

    @Test
    void turningItOffKeepsWhatThereIsUnlessToldNotTo() throws Exception {
        left("one");
        SwingUtilities.invokeAndWait(() -> {
            RecoverDialog dialog = dialog();
            try {
                assertThat(dialog.keep.isSelected()).isTrue();
                answers.choices.add(0);   // Keep Them
                dialog.keep.doClick();
                assertThat(recovery.on()).isFalse();
                assertThat(recovery.found()).hasSize(1);
                dialog.keep.doClick();
                assertThat(recovery.on()).isTrue();
            } finally {
                dialog.dispose();
            }
        });
    }

    @Test
    void theStatusLineSaysWhatIsNotProtectedUntilItIs() throws Exception {
        Files.writeString(folder(), "in the way");
        start();
        VerbaView[] view = new VerbaView[1];
        SwingUtilities.invokeAndWait(() -> {
            view[0] = new VerbaView(desk, null);
            desk.shown().editor().type("one");
        });
        until("the sign", () -> view[0].sign.getText().equals("Not protected: Untitled"));
        SwingUtilities.invokeAndWait(() -> assertThat(view[0].sign.getToolTipText()).startsWith("\u201cUntitled\u201d: Its recovery copy can't be written"));
        Files.delete(folder());
        until("no sign", () -> view[0].sign.getText().isEmpty());
    }
}

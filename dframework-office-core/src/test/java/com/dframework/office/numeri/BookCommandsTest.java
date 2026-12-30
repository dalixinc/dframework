package com.dframework.office.numeri;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.office.answers.BookAnswers;
import java.lang.reflect.Proxy;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The names, the keys and the status line. */
class BookCommandsTest {

    private final BookDesk desk = new BookDesk(new BookAnswers(), new Recent(null));
    private final BookCommands commands = new BookCommands(desk, (BookCommands.Screen) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {BookCommands.Screen.class}, (proxy, method, given) -> null));

    private void put(String place, String text) {
        desk.shown().editor().goTo(place);
        desk.type(text);
    }

    @Test
    void noTwoHaveTheSameKeys() {
        List<String> keys = commands.all().stream().map(BookCommands.Command::keys).filter(each -> !each.isEmpty()).toList();
        assertThat(keys).doesNotHaveDuplicates().contains("Shortcut+Z", "F2");
        assertThat(commands.all()).filteredOn(each -> each.keys().equals("Shortcut+B")).singleElement()
                .satisfies(each -> assertThat(each.tip()).contains("+B)"));
    }

    @Test
    void theStatusLine() {
        put("A1", "1.5");
        put("A2", "2.5");
        put("A3", "x");
        put("A4", "=1/0");
        assertThat(BookCommands.status(desk.shown())).contains("divides by zero");
        desk.shown().editor().goTo("A1:A3");
        assertThat(BookCommands.status(desk.shown())).isEqualTo("Sum 4  \u00b7  Average 2  \u00b7  Count 3");
        assertThat(BookCommands.place(desk.shown().editor())).isEqualTo("A1:A3");
        desk.shown().editor().goTo("A3");
        assertThat(BookCommands.status(desk.shown())).startsWith("OpenDocument");
    }

    @Test
    void theShapeOfACell() {
        assertThat(BookCommands.shape(NumberFormat.GENERAL)).isZero();
        assertThat(BookCommands.shape(NumberFormat.money("$", 0))).isEqualTo(BookCommands.shape(NumberFormat.money("$", 2)));
        assertThat(BookCommands.shape(NumberFormat.money("kr", 2))).isEqualTo(-1);
        assertThat(BookCommands.SHAPES).allSatisfy(each -> assertThat(BookCommands.SHAPES.get(BookCommands.shape(each.format()))).isEqualTo(each));
    }

    @Test
    void buttonsThatStayDown() {
        BookCommands.Command left = commands.aligns.getFirst();
        left.run().run();
        assertThat(left.on().test(desk.shown().editor().look())).isTrue();
        left.run().run();
        assertThat(desk.shown().editor().look()).isEqualTo(CellFormat.USUAL);
    }
}

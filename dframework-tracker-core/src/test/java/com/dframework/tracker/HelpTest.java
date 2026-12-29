package com.dframework.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.kb.Block;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The online help has every screen, and its links go to headings in the User Guide's chapter. */
class HelpTest {

    @Test
    void everyLinkGoesSomewhere() {
        assertThat(Help.DECK.title()).isEqualTo("Tracker Three Help");
        assertThat(Help.DECK.problems()).isEmpty();
    }

    @Test
    void coversEveryScreenAndTheLogin() {
        List<String> headings = Help.DECK.topics().contents().stream().map(Block.Heading::plainText).toList();
        assertThat(headings).doesNotHaveDuplicates().containsAll(Arrays.stream(Screen.values())
                .map(screen -> screen == Screen.TIME_SHEET_REPORT ? "Time Sheet report" : screen.title()).toList());
        assertThat(headings).contains("Logging in the first time", "Changing your password", "Printing and saving a report",
                "Access levels");
    }

    /** The User Guide's table of access levels says what the levels a new database starts with allow. */
    @Test
    void theAccessLevelsAreAsTheGuideSays() {
        Block.Table table = Help.DECK.guide().blocks().stream().filter(Block.Table.class::isInstance).map(Block.Table.class::cast)
                .filter(each -> each.header().size() == 6).findFirst().orElseThrow();
        List<List<AccessFlag>> rows = List.of(
                List.of(AccessFlag.LOGIN, AccessFlag.LOG_CALLS, AccessFlag.OPEN_CALLS),
                List.of(AccessFlag.EDIT_STUFF, AccessFlag.VIEW_ALL_CALLS),
                List.of(AccessFlag.VIEW_CUSTOMERS, AccessFlag.VIEW_CONTACTS),
                List.of(AccessFlag.EDIT_CUSTOMERS, AccessFlag.EDIT_CONTACTS),
                List.of(AccessFlag.VIEW_EMPLOYEES),
                List.of(AccessFlag.EDIT_EMPLOYEES, AccessFlag.CALLS_BY_CUSTOMER_REPORT),
                List.of(AccessFlag.SET_SYSTEM_PARAMETERS));
        assertThat(table.rows()).hasSameSizeAs(rows);
        for (int column = 1; column < 6; column++) {
            AccessTemplate level = AccessTemplate.byId(6 - column).orElseThrow();
            assertThat(com.dframework.kb.Inline.plain(table.header().get(column))).isEqualTo(level.description());
            for (int row = 0; row < rows.size(); row++) {
                String said = com.dframework.kb.Inline.plain(table.rows().get(row).get(column));
                assertThat(rows.get(row)).as(level + ", row " + row).allMatch(flag -> level.flags().contains(flag) == said.equals("Yes"));
            }
        }
    }
}

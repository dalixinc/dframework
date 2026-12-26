package com.dframework.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScreenTest {

    @Test
    void theBarHasTrackerTwosLiveGroupsInOrder() {
        assertThat(titles(Screen.Group.LOGGING)).containsExactly("Log Call", "Open Call", "My Calls", "Time Sheet");
        assertThat(titles(Screen.Group.REPORTS)).containsExactly("Customers", "Customer Groups", "Call Summary",
                "Calls by Cust", "Individual Call", "Call Analysis", "Time Sheet");
        assertThat(titles(Screen.Group.ADMIN)).containsExactly("Add User", "User List", "Add Cust", "Customer List",
                "Add Contact", "Contact List", "Edit", "Edit Registry");
    }

    @Test
    void aWorkerSeesTheirCallsReportsAndTheCustomerSideOfAdmin() {
        List<String> seen = Arrays.stream(Screen.values()).filter(s -> s.allowedWith(AccessTemplate.WORKER.flags()))
                .map(Screen::title).toList();
        assertThat(seen).contains("Log Call", "My Calls", "Customers", "Individual Call", "Add Cust", "Contact List", "Edit")
                .doesNotContain("Add User", "User List", "Edit Registry", "Calls by Cust");
    }

    @Test
    void everyAdminItemNeedsTheAdminBar() {
        Arrays.stream(Screen.values()).filter(s -> s.group() == Screen.Group.ADMIN)
                .forEach(s -> assertThat(s.needs()).contains(AccessFlag.ADMIN_BAR));
    }

    @Test
    void theCartridgeIdsAreKnownAgain() {
        for (Screen screen : Screen.values()) {
            assertThat(Screen.byPluginId(screen.pluginId())).contains(screen);
        }
    }

    private static List<String> titles(Screen.Group group) {
        return Arrays.stream(Screen.values()).filter(s -> s.group() == group).map(Screen::title).toList();
    }
}

package com.dframework.tracker.page;

import com.dframework.tracker.Tracker;
import java.util.List;

/** What a screen shows to someone whose access template doesn't allow it. */
public final class NotAllowedPage extends Page {

    private final String screen;

    public NotAllowedPage(Tracker tracker, String screen) {
        super(tracker);
        this.screen = screen;
    }

    @Override
    public String title() {
        return screen;
    }

    @Override
    public String intro() {
        return "Your access level doesn't include " + screen + ". An administrator can change it on Add User.";
    }

    @Override
    public List<Section> sections() {
        return List.of();
    }

    @Override
    public List<Action> actions() {
        return List.of();
    }
}

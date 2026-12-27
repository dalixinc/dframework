package com.dframework.dscribbler.swing;

import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Notes;
import com.dframework.dscribbler.NotesDesk;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.Callable;
import javax.swing.JComponent;

/** DScribbler's notes, as a Swing Cartridge. */
public final class NotesCartridge implements DPlugin {

    private final Callable<Notes> notes;
    private NotesView view;

    /** This user's notes. */
    public NotesCartridge() {
        this(Notes::get);
    }

    NotesCartridge(Callable<Notes> notes) {
        this.notes = notes;
    }

    @Override
    public String id() {
        return DScribblerInfo.NOTES_ID;
    }

    @Override
    public String name() {
        return DScribblerInfo.NOTES_NAME;
    }

    @Override
    public String description() {
        return DScribblerInfo.NOTES_DESCRIPTION;
    }

    @Override
    public String category() {
        return DScribblerInfo.NAME;
    }

    @Override
    public String iconId() {
        return DScribblerInfo.NOTES_ICON;
    }

    @Override
    public JComponent createView(PluginContext context) {
        try {
            view = new NotesView(new NotesDesk(notes.call(), context.preferences()));
        } catch (IOException e) {
            throw new UncheckedIOException(e.getMessage(), e);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        context.addCommand(DScribblerInfo.NAME, "New Page", view::addPage);
        context.addCommand(DScribblerInfo.NAME, "New Section", view::addSection);
        context.addCommand(DScribblerInfo.NAME, "New Notebook", view::addNotebook);
        context.addCommand(DScribblerInfo.NAME, "Search Notes", view::focusSearch);
        return view;
    }

    @Override
    public void onShow() {
        view.focusPage();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}

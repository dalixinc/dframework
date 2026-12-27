package com.dframework.dscribbler.fx;

import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Notes;
import com.dframework.dscribbler.NotesDesk;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.Callable;
import javafx.application.Platform;
import javafx.scene.Node;

/** DScribbler's notes, as a JavaFX Cartridge. */
public final class FxNotesCartridge implements FxPlugin {

    private final Callable<Notes> notes;
    private FxNotesView view;

    /** This user's notes. */
    public FxNotesCartridge() {
        this(Notes::get);
    }

    FxNotesCartridge(Callable<Notes> notes) {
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
    public Node createView(FxPluginContext context) {
        try {
            view = new FxNotesView(new NotesDesk(notes.call(), context.preferences()));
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
        Platform.runLater(view::focusPage);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}

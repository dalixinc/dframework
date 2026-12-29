package com.dframework.office.verba;

import com.dframework.office.verba.PageLayout.Box;
import com.dframework.office.verba.PageStack.At;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What the mouse does on the pages: puts the cursor somewhere, selects, and makes a picture larger or smaller. */
public final class Pointer {

    /** What the pointer looks like. */
    public enum Shape { TEXT, ARROW, PICTURE, UP_AND_RIGHT, DOWN_AND_RIGHT }

    /** How large a corner of a picture is to take hold of. */
    public static final double HOLD = 9;

    private final Editor editor;
    /** The corner that's held, or -1: the top left, the top right, the bottom left and the bottom right. */
    private int corner = -1;
    private Box from;
    private Box to;
    private boolean selecting;

    public Pointer(Editor editor) {
        this.editor = editor;
    }

    /** The selected picture on the screen. */
    public Optional<Box> picture(PageStack stack) {
        return editor.picture().flatMap(picture -> stack.layout().picture(editor.from())).map(box -> stack.shown(stack.layout().page(editor.from()), box));
    }

    /** The corners of a picture, to take hold of. */
    public static List<Box> corners(Box box) {
        List<Box> corners = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            corners.add(new Box(box.x() + (i % 2) * box.width() - HOLD / 2, box.y() + (i / 2) * box.height() - HOLD / 2, HOLD, HOLD));
        }
        return corners;
    }

    private int corner(PageStack stack, double x, double y) {
        return picture(stack).map(box -> {
            List<Box> corners = corners(box);
            for (int i = 3; i >= 0; i--) {
                if (corners.get(i).has(x, y)) {
                    return i;
                }
            }
            return -1;
        }).orElse(-1);
    }

    /** @param clicks twice selects a word, and three times a paragraph */
    public void press(PageStack stack, double x, double y, int clicks, boolean extend) {
        corner = extend ? -1 : corner(stack, x, y);
        if (corner >= 0) {
            from = picture(stack).orElseThrow();
            to = from;
            return;
        }
        At at = stack.at(x, y);
        switch (Math.min(clicks, 3)) {
            case 2 -> editor.selectWord(at.page(), at.x(), at.y());
            case 3 -> editor.selectParagraph(at.page(), at.x(), at.y());
            default -> editor.click(at.page(), at.x(), at.y(), extend);
        }
        selecting = clicks < 2 && editor.picture().isEmpty();
    }

    /** Puts the cursor here for a menu, unless it's on what's selected. */
    public void menu(PageStack stack, double x, double y) {
        At at = stack.at(x, y);
        int place = stack.layout().at(at.page(), at.x(), at.y());
        if (place < editor.from() || place > editor.to() || !editor.selected()) {
            editor.click(at.page(), at.x(), at.y(), false);
        }
    }

    public void drag(PageStack stack, double x, double y) {
        if (corner >= 0) {
            boolean right = corner % 2 == 1;
            boolean below = corner / 2 == 1;
            double wide = right ? x - from.x() : from.x() + from.width() - x;
            double high = below ? y - from.y() : from.y() + from.height() - y;
            // It keeps its shape, and goes by whichever way it's been taken further.
            double now = Math.clamp(Math.max(wide, high * from.width() / from.height()), 10, stack.layout().doc().page().textWidth() * stack.scale());
            double tall = now * from.height() / from.width();
            to = new Box(right ? from.x() : from.x() + from.width() - now, below ? from.y() : from.y() + from.height() - tall, now, tall);
        } else if (selecting) {
            At at = stack.at(x, y);
            editor.click(at.page(), at.x(), at.y(), true);
        }
    }

    /** What the picture's size would be if it were let go, while it's being changed. */
    public Optional<Box> outline() {
        return corner >= 0 ? Optional.of(to) : Optional.empty();
    }

    public void release(PageStack stack) {
        boolean resized = corner >= 0 && !to.equals(from);
        corner = -1;
        selecting = false;
        if (resized) {
            editor.resize(to.width() / stack.scale());
        }
    }

    public Shape shape(PageStack stack, double x, double y) {
        int over = corner >= 0 ? corner : corner(stack, x, y);
        if (over >= 0) {
            return over == 0 || over == 3 ? Shape.DOWN_AND_RIGHT : Shape.UP_AND_RIGHT;
        }
        At at = stack.at(x, y);
        PageSetup page = stack.layout().doc().page();
        if (at.x() < 0 || at.y() < 0 || at.x() > page.width() || at.y() > page.height()) {
            return Shape.ARROW;
        }
        int under = stack.layout().under(at.page(), at.x(), at.y());
        return under >= 0 && editor.doc().after(under) instanceof Run.Picture ? Shape.PICTURE : Shape.TEXT;
    }
}

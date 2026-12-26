package com.dframework.builder.fx;

import javafx.scene.Node;

import com.dframework.fx.notify.DToast;

/**
 * Toasts from the builder and built Cartridges, shown only when there's a window to show them in, so saying
 * something never stops what's being done.
 */
final class Say {

    private Say() {
    }

    static void info(Node owner, String message) {
        show(owner, DToast.Type.INFO, message);
    }

    static void success(Node owner, String message) {
        show(owner, DToast.Type.SUCCESS, message);
    }

    static void warning(Node owner, String message) {
        show(owner, DToast.Type.WARNING, message);
    }

    static void error(Node owner, String message) {
        show(owner, DToast.Type.ERROR, message);
    }

    private static void show(Node owner, DToast.Type type, String message) {
        if (owner.getScene() != null && owner.getScene().getWindow() != null
                && owner.getScene().getWindow().isShowing()) {
            DToast.builder(owner).type(type).message(message).show();
        }
    }
}

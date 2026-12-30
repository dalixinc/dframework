package com.dframework.office.recovery;

import java.io.IOException;

/** There's no room for another copy within the limit. */
final class RecoveryFull extends IOException {

    private static final long serialVersionUID = 1L;

    RecoveryFull() {
        super("The recovery copies have reached their limit");
    }
}

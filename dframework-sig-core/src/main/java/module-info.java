/**
 * Signature Manager's engine, with no user interface: working out a file's
 * hash, reading pasted hashes and checksum files, and checking a detached
 * GPG signature with the gpg program. The Swing and JavaFX plugins both
 * build on it.
 */
module com.dframework.sig {
    requires transitive com.dframework.core;

    exports com.dframework.sig;
}

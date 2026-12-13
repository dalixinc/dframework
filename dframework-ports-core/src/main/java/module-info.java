/**
 * Port Watch's engine, with no user interface: which programs are listening
 * on which ports and who they're connected to, read from {@code ss} on Linux
 * and PowerShell's {@code Get-NetTCPConnection} on Windows. The Swing and
 * JavaFX plugins both build on it.
 */
module com.dframework.ports {
    requires transitive com.dframework.core;

    exports com.dframework.ports;
}

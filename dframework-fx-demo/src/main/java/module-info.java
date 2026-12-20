/** The JavaFX showcase for DFramework (spike). */
module com.dframework.fxdemo {
    requires com.dframework.fx;
    // The D Server's engine, which serves DFramework Web for the Web group.
    requires com.dframework.serve;
    // DFramework Web's local API (Local dig), served by WebLauncher.
    requires com.dframework.webapi;
    requires java.prefs;

    // JavaFX creates the Application subclass reflectively.
    exports com.dframework.fxdemo to javafx.graphics;
}

/** The JavaFX showcase for DFramework (spike). */
module com.dframework.fxdemo {
    requires com.dframework.fx;
    // The D Server's engine, which serves DFramework Web for the Web group.
    requires com.dframework.serve;
    requires java.prefs;

    // JavaFX creates the Application subclass reflectively.
    exports com.dframework.fxdemo to javafx.graphics;
}

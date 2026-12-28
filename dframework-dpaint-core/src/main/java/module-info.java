/**
 * DPaint's engine, with no user interface: opening and saving pictures, drawing on them, filling, cropping, scaling, and
 * undo. The Swing, JavaFX and web versions all use it.
 */
module com.dframework.dpaint {
    requires transitive com.dframework.core;
    requires transitive com.dframework.kb;   // reads the help
    requires transitive java.desktop;   // reads, writes and scales pictures; no Swing is used

    exports com.dframework.dpaint;

    // The logo is read as a resource by every version.
    opens com.dframework.dpaint;
}

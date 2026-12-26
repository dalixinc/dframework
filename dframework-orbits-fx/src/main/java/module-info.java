/**
 * Orbits for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after Spring and Spring Boot. The engine,
 * which draws the pictures and graph, is {@code com.dframework.orbits}, shared with the Swing plugin; the drawing
 * panel and the How it works window are Special Relativity's.
 */
module com.dframework.orbits.fx {
    requires com.dframework.fx;
    requires com.dframework.orbits;
    requires com.dframework.relativity.fx;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.orbits.fx.OrbitsPlugin;
}

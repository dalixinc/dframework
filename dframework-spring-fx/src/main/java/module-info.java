/**
 * Spring and Spring Boot for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after Escape Velocity.
 * The engine, which reads the tour and draws the picture, is {@code com.dframework.spring}, shared with the Swing
 * plugin; the drawing panel and the How it works window are Special Relativity's.
 */
module com.dframework.spring.fx {
    requires com.dframework.fx;
    requires com.dframework.spring;
    requires com.dframework.relativity.fx;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.spring.fx.SpringPlugin;
}

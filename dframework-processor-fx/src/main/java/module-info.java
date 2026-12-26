/**
 * How a Processor Works for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after General Relativity.
 * The engine, which runs the program and draws the picture, is {@code com.dframework.processor}, shared with the
 * Swing plugin; the drawing panel and the How it works window are Special Relativity's.
 */
module com.dframework.processor.fx {
    requires com.dframework.fx;
    requires com.dframework.processor;
    requires com.dframework.relativity.fx;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.processor.fx.ProcessorPlugin;
}

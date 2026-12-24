/**
 * Substack RSS reader for JavaFX: the public RSS feeds of the Substack publications the reader adds, with no
 * sign-in. The engine is {@code com.dframework.substack}, shared with the Swing plugin.
 */
module com.dframework.substack.fx {
    requires com.dframework.fx;
    requires com.dframework.substack;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.substack.fx.SubstackReaderPlugin;
}

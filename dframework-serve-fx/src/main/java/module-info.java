/**
 * The D Server for JavaFX: serve a folder over HTTP and watch the requests
 * arrive. The engine is {@code com.dframework.serve}, shared with the Swing
 * plugin.
 */
module com.dframework.serve.fx {
    requires com.dframework.fx;
    requires com.dframework.serve;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.serve.fx.ServePlugin;
}

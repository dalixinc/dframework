/**
 * Git Browser for JavaFX: explore a git repository, read-only, and see
 * every command that runs. The engine is {@code com.dframework.git}, shared
 * with the Swing plugin.
 */
module com.dframework.git.fx {
    requires com.dframework.fx;
    requires com.dframework.git;

    provides com.dframework.fx.plugin.FxPlugin with com.dframework.git.fx.GitPlugin;
}

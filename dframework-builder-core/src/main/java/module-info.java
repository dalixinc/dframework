/**
 * Cartridge Builder's engine, with no user interface: the design of a Cartridge built from DFramework's widgets,
 * the file it's saved in, the checks on it, and the runner for its SQL and REST connectors. The builder and the
 * Cartridges it builds share it.
 */
module com.dframework.builder {
    requires transitive com.dframework.core;
    requires transitive com.dframework.connectors;

    exports com.dframework.builder;
}

/**
 * Escape Velocity's engine, with no user interface: the planets, escape velocity, the rocket's path after its
 * engines stop, the speed read from what's typed, the pictures and graph, and every word both screens show. It
 * draws with Special Relativity's pen, and its How it works file is in the same format.
 */
module com.dframework.escape {
    requires transitive com.dframework.relativity;

    exports com.dframework.escape;
}

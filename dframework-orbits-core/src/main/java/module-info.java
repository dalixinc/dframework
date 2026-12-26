/**
 * Orbits' engine, with no user interface: the rocket's path after its engines stop sideways above a planet, the
 * circular orbital speed and escape velocity at that height, the height read from what's typed, the pictures and
 * graph, and every word both screens show. Its planets, the speed read from what's typed and its words for numbers
 * are Escape Velocity's; it draws with Special Relativity's pen, and its How it works file is in the same format.
 */
module com.dframework.orbits {
    requires transitive com.dframework.escape;

    exports com.dframework.orbits;
}

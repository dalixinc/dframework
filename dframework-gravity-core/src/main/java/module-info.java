/**
 * General Relativity's engine, with no user interface: its four parts (the equivalence principle, curved spacetime,
 * light bending and gravitational time dilation), the place in each, the numbers, the pictures, and every word both
 * screens show. The height is read as Orbits reads it; Earth and the Moon are Escape Velocity's; it draws with
 * Special Relativity's pen, and its How it works file is in the same format.
 */
module com.dframework.gravity {
    requires transitive com.dframework.orbits;

    exports com.dframework.gravity;
}

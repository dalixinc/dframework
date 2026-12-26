/**
 * How a Processor Works' engine, with no user interface: a small processor (memory, the program counter, the
 * instruction register, the control unit, two registers and the arithmetic unit) carrying out a short program one
 * stage at a time, the place in each choice, the pictures, and every word both screens show. It draws with Special
 * Relativity's pen, and its How it works file is in the same format.
 */
module com.dframework.processor {
    requires transitive com.dframework.relativity;

    exports com.dframework.processor;
}

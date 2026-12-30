package com.dframework.office.numeri;

/**
 * What the status line says about the cells that are selected.
 *
 * @param filled  how many have something in them
 * @param numbers how many are numbers
 * @param sum     of the numbers, or null if there are none
 * @param average or null
 */
public record Summary(long filled, long numbers, Value.Number sum, Value.Number average) {
}

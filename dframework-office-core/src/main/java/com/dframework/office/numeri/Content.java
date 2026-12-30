package com.dframework.office.numeri;

/** What's in a cell: a plain value, or a formula that's worked out. */
public sealed interface Content permits Value, Formula {
}

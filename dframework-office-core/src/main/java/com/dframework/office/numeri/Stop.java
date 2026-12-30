package com.dframework.office.numeri;

import com.dframework.office.numeri.Value.Problem;

/** Ends the working out of a formula with a problem, which is then its value. */
final class Stop extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient Problem problem;

    Stop(Problem problem) {
        super(problem.why(), null, false, false);   // there can be thousands, and nobody reads where they came from
        this.problem = problem;
    }

    Stop(Problem.Kind kind, String why) {
        this(new Problem(kind, why));
    }

    Problem problem() {
        return problem;
    }
}

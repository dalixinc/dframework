package com.dframework.dpaint;

/** Something chosen with a slider. */
public interface Amount {

    String label();

    int least();

    int most();

    /** Where the slider starts. */
    int first();
}

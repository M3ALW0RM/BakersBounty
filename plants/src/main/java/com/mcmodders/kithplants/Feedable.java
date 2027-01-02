package com.mcmodders.kithplants;

/**
 * Something beans can feed that isn't just any crop, because it has a climate of its own or time does more to it than make it
 * ripen. One that doesn't suit its place yet does as well as one a step closer (Benji's rule). One that does grows faster.
 */
public interface Feedable {

    /** Whether it suits its place as it is and time would only do it good. */
    boolean canGrowFaster();

    /** Whether it has taken the step. */
    boolean isFed();
}

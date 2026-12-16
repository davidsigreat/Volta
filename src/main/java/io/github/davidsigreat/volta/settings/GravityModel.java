package io.github.davidsigreat.volta.settings;

/** How kG applies. */
public enum GravityModel {
    /** The same everywhere: a lift or slide that gravity pulls equally at any height. */
    CONSTANT,
    /**
     * kG times the cosine of the arm's angle from horizontal: full when level, none when straight
     * up or down. Set armHorizontalPosition and positionToRadians in LoopSettings.
     */
    COSINE
}

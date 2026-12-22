package dev.skyoverlays;

/** One clock for every sky, so changing the speed never makes the picture jump. */
public final class SkyClock {
    /** Wraps after hours, before float precision makes the motion visibly step. */
    private static final double WRAP = 20000.0;

    private static long last;
    private static double animated;
    private static double elapsed;

    private SkyClock() {
    }

    public static void advance(float speed) {
        long now = System.nanoTime();
        // A long gap means nothing was drawn; do not jump ahead by it.
        double seconds = last == 0L ? 0.0 : Math.min((now - last) / 1.0e9, 0.25);
        last = now;
        animated = (animated + seconds * speed) % WRAP;
        elapsed = (elapsed + seconds) % WRAP;
    }

    /** Seconds, at the player's speed. */
    public static double animated() {
        return animated;
    }

    /** Seconds, always at normal speed. */
    public static double elapsed() {
        return elapsed;
    }
}

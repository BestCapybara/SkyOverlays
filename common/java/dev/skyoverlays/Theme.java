package dev.skyoverlays;

import java.awt.Color;

/** Four colors, dark to bright: shadow, body, light, highlight. Some themes change over time. */
public final class Theme {
    /** A color along an animated theme: how far along (0 = brightest slot) and the time in milliseconds. */
    interface Wave {
        int color(int step, double millis);
    }

    public final String id;
    public final String label;
    private final int[] fixed;
    private final Wave wave;

    private Theme(String id, String label, int[] fixed, Wave wave) {
        this.id = id;
        this.label = label;
        this.fixed = fixed;
        this.wave = wave;
    }

    static Theme of(String id, String label, int... colors) {
        return new Theme(id, label, colors, null);
    }

    /** Spreads two or three equal colors over the four slots, darkest first. */
    static Theme blend(String id, String label, int... colors) {
        int[] c = colors.clone();
        for (int i = 0; i < c.length; i++) {
            for (int j = i + 1; j < c.length; j++) {
                if (luma(c[j]) < luma(c[i])) {
                    int swap = c[i];
                    c[i] = c[j];
                    c[j] = swap;
                }
            }
        }
        int light = c[1];
        int bright = c[c.length - 1];
        return of(id, label, scale(c[0], 0.25F), scale(c[0], 0.8F), light, mix(bright, 0xFFFFFF, 0.45F));
    }

    static Theme animated(String id, String label, Wave wave) {
        return new Theme(id, label, null, wave);
    }

    public int[] colors() {
        if (fixed != null) {
            return fixed.clone();
        }
        // Slower than in a HUD: the whole sky flashing every few seconds would be hard to look at.
        double millis = SkyClock.animated() * 120.0;
        return new int[]{
            scale(wave.color(9, millis), 0.22F), scale(wave.color(6, millis), 0.6F),
            wave.color(3, millis), mix(wave.color(0, millis), 0xFFFFFF, 0.4F)
        };
    }

    public static float luma(int c) {
        return ((c >> 16 & 255) * 0.299F + (c >> 8 & 255) * 0.587F + (c & 255) * 0.114F) / 255.0F;
    }

    public static int scale(int c, float by) {
        return mix(0, c, by);
    }

    public static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int blue = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | blue;
    }

    static int hsb(double hue, float saturation, float brightness) {
        return Color.HSBtoRGB((float) (hue - Math.floor(hue)), saturation, brightness) & 0xFFFFFF;
    }
}

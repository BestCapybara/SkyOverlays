package dev.skyoverlays.menu;

import dev.skyoverlays.SkyStyle;

/** What the menu needs from each Minecraft version. All positions are real screen pixels. */
public interface Host {
    int width();

    int height();

    int guiScale();

    void rect(int x, int y, int w, int h, int argb);

    /** Creates or replaces a texture, ARGB rows from the top. */
    void texture(String key, int w, int h, int[] argb);

    /** Draws part of a texture, multiplied by a color. */
    void image(String key, int x, int y, int w, int h, int sx, int sy, int sw, int sh, int argb);

    /** A live picture of a sky. */
    void sky(SkyStyle style, int x, int y, int w, int h, int radius);

    void clip(int x, int y, int w, int h);

    void unclip();

    /** Minecraft's font, scaled up by a whole number. */
    void minecraftText(String text, int x, int y, int scale, int argb);

    int minecraftTextWidth(String text);

    /** Minecraft's button, scaled up by a whole number. Size is in unscaled units. */
    void minecraftButton(int x, int y, int w, int h, int scale, boolean enabled, boolean hovered);

    void clickSound();

    String clipboard();

    /** 1.8.9 cannot draw the vanilla stars over the overlay. */
    boolean hasVanillaStars();

    void close();
}

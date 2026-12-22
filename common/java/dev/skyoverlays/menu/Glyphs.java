package dev.skyoverlays.menu;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/** One font at one pixel size, drawn into a texture so text is sharp at every scale. */
final class Glyphs {
    private static final int FIRST = 32;
    private static final int LAST = 255;
    private static final int COLUMNS = 16;

    private final String key;
    private final float[] advance = new float[LAST - FIRST + 1];
    private final int cellWidth;
    private final int cellHeight;
    private final int baseline;
    private final int capHeight;

    Glyphs(Host host, Font base, String key, int size) {
        this.key = key;
        Font font = base.deriveFont((float) size);
        FontRenderContext context = new FontRenderContext(null, true, true);
        int widest = 0;
        for (int i = 0; i < advance.length; i++) {
            advance[i] = (float) font.getStringBounds(String.valueOf((char) (FIRST + i)), context).getWidth();
            widest = Math.max(widest, (int) Math.ceil(advance[i]));
        }
        cellWidth = widest + 4;
        baseline = (int) Math.ceil(size * 1.1F);
        cellHeight = baseline + (int) Math.ceil(size * 0.4F);
        capHeight = Math.round(size * 0.727F);

        int rows = (advance.length + COLUMNS - 1) / COLUMNS;
        BufferedImage image = new BufferedImage(cellWidth * COLUMNS, cellHeight * rows, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setFont(font);
        g.setColor(Color.WHITE);
        for (int i = 0; i < advance.length; i++) {
            g.drawString(String.valueOf((char) (FIRST + i)), i % COLUMNS * cellWidth + 2, i / COLUMNS * cellHeight + baseline);
        }
        g.dispose();
        int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] |= 0xFFFFFF;
        }
        host.texture(key, image.getWidth(), image.getHeight(), pixels);
    }

    static Font load(String name) {
        try (InputStream in = Glyphs.class.getResourceAsStream("/assets/skyoverlays/fonts/" + name)) {
            return in == null ? null : Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (Exception | LinkageError e) {
            System.err.println("[Sky Overlays] No menu font, using the Minecraft style: " + e);
            return null;
        }
    }

    private static int index(char c) {
        return c >= FIRST && c <= LAST ? c - FIRST : '?' - FIRST;
    }

    float width(String text) {
        float width = 0.0F;
        for (int i = 0; i < text.length(); i++) {
            width += advance[index(text.charAt(i))];
        }
        return width;
    }

    /** Capital letters are centered on the given line. */
    void draw(Host host, String text, float x, float centerY, int argb) {
        int top = Math.round(centerY + capHeight / 2.0F) - baseline;
        for (int i = 0; i < text.length(); i++) {
            int glyph = index(text.charAt(i));
            if (glyph != 0) {
                host.image(key, Math.round(x) - 2, top, cellWidth, cellHeight,
                    glyph % COLUMNS * cellWidth, glyph / COLUMNS * cellHeight, cellWidth, cellHeight, argb);
            }
            x += advance[glyph];
        }
    }
}

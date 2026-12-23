package dev.skyoverlays;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class SkyConfig {
    public enum Blend {
        COVER("Cover"), GLOW("Glow");

        public final String label;

        Blend(String label) {
            this.label = label;
        }
    }

    /** How much smaller than the screen the soft part of the sky is drawn. Stars are always full size. */
    public enum Quality {
        LOW("Low", 4), MEDIUM("Medium", 3), HIGH("High", 2), FULL("Full", 1);

        public final String label;
        public final int divisor;

        Quality(String label, int divisor) {
            this.label = label;
            this.divisor = divisor;
        }
    }

    /** What the pattern on the player is fixed to. */
    public enum Pattern {
        MODEL("Model"), SCREEN("Screen");

        public final String label;

        Pattern(String label) {
            this.label = label;
        }
    }

    /** What of the player can be painted with a sky. */
    public enum Part {
        CAPE, ARMOR, BODY
    }

    /** A theme the player made and named. */
    public static final class Preset {
        public String name;
        public int[] colors;

        public Preset(String name, int[] colors) {
            this.name = name;
            this.colors = colors;
        }
    }

    /** Uses the theme that suits the sky. */
    public static final String MATCH_SKY = "STYLE";
    public static final String CUSTOM = "CUSTOM";
    private static final String PRESET = "preset:";
    /** Settings in one shader block, as four floats each. Matches params.glsl. */
    public static final int PARAM_VECTORS = 9;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private transient Path file;

    public boolean enabled = true;
    public SkyStyle style = SkyStyle.FLOW;
    /** MATCH_SKY, CUSTOM, "preset:name", or the id of a built-in theme. */
    public String palette = MATCH_SKY;
    public int[] customColors = {0x1E1A3C, 0x5B4AA6, 0xA590FF, 0xE6D2FF};
    public List<Preset> presets = new ArrayList<>();
    /** Names of skies, and ids of themes and presets, that are listed first. */
    public List<String> starredSkies = new ArrayList<>();
    public List<String> starredThemes = new ArrayList<>();
    public Blend blend = Blend.COVER;
    public Quality quality = Quality.HIGH;
    public float opacity = 1.0F;
    public float speed = 1.0F;
    public float brightness = 1.0F;
    public float scale = 1.0F;
    public float stars = 1.0F;
    public boolean sunAndMoon = true;
    public boolean vanillaStars = false;
    public boolean clouds = false;
    public boolean tintFog = true;
    public boolean overworld = true;
    public boolean nether = true;
    public boolean end = true;
    /** Which parts of the player are painted, and with what. */
    public boolean paintCape = false;
    public boolean paintArmor = false;
    public boolean paintBody = false;
    public boolean playerMatchesSky = true;
    public SkyStyle playerStyle = SkyStyle.NEBULA;
    public String playerPalette = MATCH_SKY;
    public Pattern playerPattern = Pattern.MODEL;
    public float playerScale = 1.0F;
    public float playerDetail = 0.35F;
    public boolean playerGlow = true;
    public boolean playerOutline = true;
    public boolean minecraftMenu = false;
    public float menuScale = 1.0F;
    /** Where the menu is, from 0 (left, top) to 1 (right, bottom). */
    public float menuX = 0.5F;
    public float menuY = 0.5F;
    /** The tab that was open, and how far down each one was. */
    public int menuTab = 0;
    public float[] menuScroll = new float[4];

    public static SkyConfig load(Path file) {
        SkyConfig config = null;
        if (Files.exists(file)) {
            try {
                config = GSON.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), SkyConfig.class);
            } catch (IOException | JsonParseException e) {
                System.err.println("[Sky Overlays] Could not read " + file + ", using defaults: " + e);
            }
        }
        if (config == null) {
            config = new SkyConfig();
        }
        config.file = file;
        config.repair();
        return config;
    }

    public void save() {
        try {
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(temp, GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("[Sky Overlays] Could not save " + file + ": " + e);
        }
    }

    /** Fixes values a hand-edited file can get wrong. Unknown enum names load as null. */
    private void repair() {
        SkyConfig fresh = new SkyConfig();
        if (style == null) style = fresh.style;
        if (blend == null) blend = fresh.blend;
        if (quality == null) quality = fresh.quality;
        if (customColors == null || customColors.length != 4) customColors = fresh.customColors;
        if (presets == null) presets = fresh.presets;
        if (starredSkies == null) starredSkies = fresh.starredSkies;
        if (starredThemes == null) starredThemes = fresh.starredThemes;
        presets.removeIf(p -> p == null || p.name == null || p.colors == null || p.colors.length != 4);
        if (!exists(palette)) palette = MATCH_SKY;
        if (!exists(playerPalette)) playerPalette = MATCH_SKY;
        if (playerStyle == null) playerStyle = fresh.playerStyle;
        if (playerPattern == null) playerPattern = fresh.playerPattern;
        playerScale = clamp(playerScale, 0.4F, 3.0F);
        playerDetail = clamp(playerDetail, 0.0F, 1.0F);
        opacity = clamp(opacity, 0.0F, 1.0F);
        speed = clamp(speed, 0.0F, 4.0F);
        brightness = clamp(brightness, 0.2F, 2.0F);
        scale = clamp(scale, 0.4F, 3.0F);
        stars = clamp(stars, 0.0F, 2.0F);
        menuScale = clamp(menuScale, 0.5F, 1.5F);
        menuX = clamp(menuX, 0.0F, 1.0F);
        menuY = clamp(menuY, 0.0F, 1.0F);
        menuTab = Math.max(0, Math.min(menuTab, 3));
        if (menuScroll == null || menuScroll.length != 4) menuScroll = fresh.menuScroll;
        for (int i = 0; i < 4; i++) {
            menuScroll[i] = clamp(menuScroll[i], 0.0F, 100000.0F);
        }
    }

    private boolean exists(String id) {
        return id != null && (id.equals(MATCH_SKY) || id.equals(CUSTOM) || Themes.get(id) != null || preset(id) != null);
    }

    /** NaN becomes the lower bound. */
    private static float clamp(float value, float min, float max) {
        return value >= min ? Math.min(value, max) : min;
    }

    public static String presetId(String name) {
        return PRESET + name;
    }

    /** The saved preset in use, or null. */
    public Preset activePreset() {
        return preset(palette);
    }

    private Preset preset(String id) {
        if (id.startsWith(PRESET)) {
            for (Preset preset : presets) {
                if (presetId(preset.name).equals(id)) {
                    return preset;
                }
            }
        }
        return null;
    }

    /** Saves the custom colors under a name and switches to it. The same name is overwritten. */
    public void savePreset(String name) {
        Preset saved = null;
        for (Preset preset : presets) {
            if (preset.name.equalsIgnoreCase(name)) {
                saved = preset;
            }
        }
        if (saved == null) {
            saved = new Preset(name, null);
            presets.add(saved);
        }
        // The name can change between upper and lower case; the star stays.
        String oldId = presetId(saved.name);
        starredThemes.replaceAll(id -> id.equals(oldId) ? presetId(name) : id);
        if (playerPalette.equals(oldId)) {
            playerPalette = presetId(name);
        }
        saved.name = name;
        saved.colors = customColors.clone();
        palette = presetId(name);
    }

    /** Removes a preset. If it was in use its colors stay as the custom ones, so the sky does not change. */
    public void deletePreset(Preset preset) {
        if (activePreset() == preset) {
            customColors = preset.colors.clone();
            palette = CUSTOM;
        }
        presets.remove(preset);
        if (playerPalette.equals(presetId(preset.name))) {
            playerPalette = MATCH_SKY;
        }
        starredThemes.remove(presetId(preset.name));
    }

    public int[] colors(SkyStyle forStyle) {
        return colors(palette, forStyle);
    }

    private int[] colors(String id, SkyStyle forStyle) {
        if (id.equals(CUSTOM)) {
            return customColors.clone();
        }
        Preset preset = preset(id);
        if (preset != null) {
            return preset.colors.clone();
        }
        Theme theme = Themes.get(id);
        return (theme != null ? theme : Themes.get(forStyle.theme)).colors();
    }

    public boolean paints(Part part) {
        switch (part) {
            case CAPE: return paintCape;
            case ARMOR: return paintArmor;
            default: return paintBody;
        }
    }

    public boolean paintsPlayer() {
        return paintCape || paintArmor || paintBody;
    }

    /** The sky on the player. */
    public SkyStyle playerSky() {
        return playerMatchesSky ? style : playerStyle;
    }

    public int[] playerColors() {
        return playerMatchesSky ? colors(style) : colors(playerPalette, playerStyle);
    }

    /** The line around the painted parts, ARGB. */
    public int playerOutlineColor() {
        int[] colors = playerColors();
        return 0xFF000000 | Theme.mix(colors[2], colors[3], 0.5F);
    }

    /** What distant terrain fades to, 0 to 1 per channel. */
    public float[] fogColor(SkyStyle forStyle) {
        int[] colors = colors(forStyle);
        int c = Theme.mix(colors[0], colors[1], forStyle.fogLevel);
        return new float[]{
            Math.min((c >> 16 & 255) / 255.0F * brightness, 1.0F),
            Math.min((c >> 8 & 255) / 255.0F * brightness, 1.0F),
            Math.min((c & 255) / 255.0F * brightness, 1.0F)
        };
    }

    /** Vanilla fog color blended with the sky's. */
    public float[] tintFog(float red, float green, float blue) {
        float[] vanilla = {red, green, blue};
        float[] tint = fogColor(style);
        for (int i = 0; i < 3; i++) {
            tint[i] = blend == Blend.GLOW
                ? Math.min(vanilla[i] + tint[i] * opacity, 1.0F)
                : vanilla[i] + (tint[i] - vanilla[i]) * opacity;
        }
        return tint;
    }

    /** Everything the shaders need. Radius rounds the corners of a preview, in pixels. */
    public float[] params(SkyStyle forStyle, int width, int height, boolean preview, float radius) {
        return params(forStyle, colors(forStyle), width, height, preview, radius);
    }

    /** For the picture that is painted on the player. There is no terrain in front of it, so no haze either. */
    public float[] playerParams(int size) {
        float[] out = params(playerSky(), playerColors(), size, size, true, 0.0F);
        out[15] = 0.0F;
        return out;
    }

    private float[] params(SkyStyle forStyle, int[] colors, int width, int height, boolean preview, float radius) {
        float[] fog = fogColor(forStyle);
        float[] out = new float[PARAM_VECTORS * 4];
        put(out, 0, (float) SkyClock.animated(), (float) SkyClock.elapsed(), scale, preview ? 1.0F : opacity);
        put(out, 1, brightness, forStyle.stars * stars, forStyle.meteors, !preview && blend == Blend.GLOW ? 1.0F : 0.0F);
        put(out, 2, 1.0F / width, 1.0F / height, width, height);
        put(out, 3, fog[0], fog[1], fog[2], tintFog ? 0.85F : 0.0F);
        put(out, 4, radius, 0.0F, 0.0F, 0.0F);
        for (int i = 0; i < 4; i++) {
            put(out, 5 + i, (colors[i] >> 16 & 255) / 255.0F, (colors[i] >> 8 & 255) / 255.0F, (colors[i] & 255) / 255.0F, 1.0F);
        }
        return out;
    }

    private static void put(float[] out, int vector, float x, float y, float z, float w) {
        out[vector * 4] = x;
        out[vector * 4 + 1] = y;
        out[vector * 4 + 2] = z;
        out[vector * 4 + 3] = w;
    }
}

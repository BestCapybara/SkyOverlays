package dev.skyoverlays;

/** The order matches the STYLE numbers in common/shaders/skies.glsl. */
public enum SkyStyle {
    FLOW("Flow", "VIOLET", 0.0F, 0.0F, 0.85F),
    NEBULA("Nebula", "VIOLET", 1.0F, 0.0F, 0.3F),
    AURORA("Aurora", "POLAR", 1.0F, 0.0F, 0.1F),
    GALAXY("Galaxy", "STARDUST", 1.0F, 0.0F, 0.1F),
    METEORS("Meteors", "MIDNIGHT", 1.0F, 1.0F, 0.45F),
    SILK("Silk", "ROSE", 0.6F, 0.0F, 0.3F),
    INFERNO("Inferno", "EMBER", 0.0F, 0.0F, 0.45F),
    TIDES("Tides", "OCEAN", 0.0F, 0.0F, 0.5F),
    CLOUDS("Clouds", "DAYLIGHT", 0.0F, 0.0F, 1.0F),
    SUNSET("Sunset", "SUNSET", 0.7F, 0.0F, 0.9F, 0.75F, 0.2F, 0.55F),
    STORM("Storm", "THUNDER", 0.0F, 0.0F, 0.15F),
    PLASMA("Plasma", "CANDY", 0.0F, 0.0F, 0.6F),
    CRYSTAL("Crystal", "GLACIER", 0.0F, 0.0F, 0.4F),
    EMBERS("Embers", "EMBER", 0.0F, 0.0F, 0.3F),
    KALEIDOSCOPE("Kaleidoscope", "CANDY", 0.0F, 0.0F, 0.5F),
    CONTOURS("Contours", "POLAR", 0.0F, 0.0F, 0.4F),
    MARBLE("Marble", "VIOLET", 0.0F, 0.0F, 0.4F),
    ECLIPSE("Eclipse", "BLOODMOON", 0.8F, 0.0F, 0.3F, 0.5F, 0.55F, -0.67F),
    SPIRAL("Spiral", "STARDUST", 1.0F, 0.0F, 0.05F, 0.25F, 0.65F, 0.6F);

    public final String label;
    /** The theme it uses unless the player picks one. */
    public final String theme;
    public final float stars;
    public final float meteors;
    /** Where the fog color sits between the two darkest colors, to match the sky at the horizon. */
    public final float fogLevel;
    /** Camera angles for pictures of this sky, in radians. */
    public final float previewYaw;
    public final float previewPitch;

    SkyStyle(String label, String theme, float stars, float meteors, float fogLevel) {
        this(label, theme, stars, meteors, fogLevel, 0.5F, 0.4F, -0.78F);
    }

    /** x, y and z point at what this sky is about, so that pictures of it show that. */
    SkyStyle(String label, String theme, float stars, float meteors, float fogLevel, float x, float y, float z) {
        this.label = label;
        this.theme = theme;
        this.stars = stars;
        this.meteors = meteors;
        this.fogLevel = fogLevel;
        this.previewYaw = (float) Math.atan2(x, -z);
        this.previewPitch = (float) -Math.atan2(y, Math.sqrt(x * x + z * z));
    }
}

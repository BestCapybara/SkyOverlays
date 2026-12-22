package dev.skyoverlays;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Every built-in theme. Ids are saved in the config, so do not rename them. */
public final class Themes {
    private static final Map<String, Theme> BY_ID = new HashMap<>();

    private static final List<Theme> LIST = new ArrayList<>();
    public static final List<Theme> ALL = Collections.unmodifiableList(LIST);

    static {
        of("VIOLET", "Violet", 0x1E1A3C, 0x5B4AA6, 0xA590FF, 0xE6D2FF);
        of("ROSE", "Rose", 0x2A1030, 0x8A2F6E, 0xFF8FC0, 0xFFE0C8);
        of("OCEAN", "Ocean", 0x06203A, 0x0F6A92, 0x5FE0F0, 0xD8FFF4);
        of("EMERALD", "Emerald", 0x06251C, 0x14694A, 0x5CF0A8, 0xE2FFC8);
        of("SUNSET", "Sunset", 0x2B1440, 0xA83C6A, 0xFF9A5C, 0xFFE3A0);
        of("EMBER", "Ember", 0x2A0810, 0xA02A16, 0xFF8A2B, 0xFFE08A);
        of("MIDNIGHT", "Midnight", 0x0C1230, 0x2F3F86, 0x8FB4FF, 0xFFFFFF);
        of("POLAR", "Polar", 0x0B1430, 0x1C4A6E, 0x4DF0B0, 0xB07CFF);
        of("STARDUST", "Stardust", 0x120F2E, 0x4B3A8C, 0xD9B8FF, 0xFFD9B0);
        of("SILVER", "Silver", 0x14161B, 0x4A505C, 0xB8C0CC, 0xFFFFFF);
        of("DAYLIGHT", "Daylight", 0x1D4E89, 0x4F97D8, 0xBFE3FA, 0xFFF6E8);
        of("THUNDER", "Thunder", 0x141A28, 0x465070, 0xA9BEE8, 0xF2F6FF);
        of("HONEY", "Honey", 0x1A1206, 0x7A4A12, 0xF5B14A, 0xFFF0C0);
        of("VAPORWAVE", "Vaporwave", 0x1A0B3B, 0x7A1FA2, 0xFF4FA3, 0xFFD166);
        of("TERMINAL", "Terminal", 0x04140A, 0x0F5A2A, 0x4CFF7A, 0xE4FFE0);
        of("REGAL", "Regal", 0x0D0B33, 0x3A2BA8, 0x5FA8FF, 0xF0D8FF);
        of("GLACIER", "Glacier", 0x12304A, 0x4B8DB8, 0xBFEBFF, 0xFFFFFF);
        of("BLOODMOON", "Blood Moon", 0x1C0508, 0x6E1018, 0xFF5A3C, 0xFFD9B8);
        of("CANDY", "Candy", 0x3A2A6A, 0x9A6AD0, 0xFF9AD5, 0xB8F2FF);
        of("SAKURA", "Sakura", 0x3A1C2E, 0xB0607F, 0xFFC2D6, 0xFFF4F0);
        of("MINT", "Mint", 0x0D2B2A, 0x2F8077, 0x9FF0D8, 0xF4FFF8);
        of("CYBER", "Cyber", 0x0A0A1F, 0x3A0CA3, 0x00F5D4, 0xF72585);
        of("AUTUMN", "Autumn", 0x2A1408, 0x8A3F14, 0xE08A2E, 0xFFD98A);
        of("MATCHA", "Matcha", 0x18240F, 0x55702F, 0xB5D07A, 0xF5F7D0);
        of("ABYSS", "Abyss", 0x020B14, 0x08344A, 0x1899A8, 0x8CFFE6);
        of("PEACH", "Peach", 0x4A2230, 0xD07060, 0xFFC09A, 0xFFF0DC);
        of("WARPED", "Warped", 0x0A1F24, 0x14655F, 0x3BD6C6, 0xC86BFF);
        of("GRAPE", "Grape", 0x1C0A2A, 0x5E1F86, 0xB65CFF, 0xFFC4F6);
        of("COCOA", "Cocoa", 0x1C120E, 0x5C3A2A, 0xB98A68, 0xF2DEC8);
        of("LAGOON", "Lagoon", 0x0A2540, 0x1B7A9C, 0x7CE0C0, 0xFFE9A8);
        animated("RAINBOW", "Rainbow", (i, t) -> Theme.hsb(t / 4000.0 - i * 0.07, 1.0F, 1.0F));
        blend("AURORA", "Aurora", 0x7800C8, 0x00FFB4);
        blend("CHERRY", "Cherry", 0xFFC8C8, 0xF33A6A);
        blend("COTTON_CANDY", "Cotton Candy", 0x63F9FF, 0xFF68CC);
        blend("FLARE", "Flare", 0xF12711, 0xF5AF19);
        blend("ORCHID", "Orchid", 0xD7A6E7, 0xD35AE8);
        blend("FOREST", "Forest", 0x228B22, 0x9ACD32);
        blend("FROST", "Frost", 0xFDFDFD, 0xD2E1E6);
        blend("GOLD", "Gold", 0xFFFA00, 0xFFFDC3);
        blend("GRAYSCALE", "Grayscale", 0xF0F0F0, 0x6E6E6E);
        blend("INFERNO", "Inferno", 0xFF3300, 0x320000);
        blend("ROYAL", "Royal", 0x7DCCF1, 0x1E47AA);
        blend("SANDSTORM", "Sandstorm", 0xC2B280, 0xFFECB3);
        blend("SKY", "Sky", 0x8CFEFA, 0x0ED2F7);
        blend("VINE", "Vine", 0x00FF19, 0xB4FFB4);
        blend("NEON_PURPLE", "Neon Purple", 0xB945FF, 0xFF67FF);
        animated("SOFT_RAINBOW", "Soft Rainbow", (i, t) -> Theme.hsb(t / 4500.0 + i * 0.05, 0.7F, 1.0F));
        blend("BLUE_MINT", "Blue Mint", 0x4794FD, 0x47FDA0);
        blend("CANDY_CANE", "Candy Cane", 0xFFFFFF, 0xFF0000);
        blend("DEEP_BLUE", "Deep Blue", 0x0400BB, 0x7CF3FF);
        blend("MAGENTA_FIRE", "Magenta Fire", 0xFF4005, 0xDB00DC);
        blend("BLAZE", "Blaze", 0xFF0000, 0xFFC800);
        blend("CHARCOAL", "Charcoal", 0x404040, 0xFFFFFF);
        blend("ELECTRIC_VIOLET", "Electric Violet", 0xBE00FF, 0x00BEFF);
        blend("AUBERGINE", "Aubergine", 0xAA076B, 0x61045F);
        blend("AQUA", "Aqua", 0xB9FAFF, 0x4FC7C8);
        blend("BANANA", "Banana", 0xFDECB1, 0xFFFFFF);
        blend("LAVENDER_TEAL", "Lavender Teal", 0xE2D0F9, 0x317773);
        blend("BUBBLEGUM", "Bubblegum", 0xF391D8, 0x98A5F3);
        blend("RASPBERRY", "Raspberry", 0xBB377D, 0xFBD3E9);
        blend("CHRISTMAS", "Christmas", 0xFF4040, 0xFFFFFF, 0x40FF40);
        blend("CORAL", "Coral", 0xF4A896, 0x348597);
        blend("BLUE_ROSE", "Blue Rose", 0x5FC3E4, 0xE55D87);
        blend("PLUM", "Plum", 0xAD5389, 0x3C1053);
        blend("LIME_WATER", "Lime Water", 0x12FFF7, 0xB3FFAB);
        blend("FRESH_GREEN", "Fresh Green", 0xA8E063, 0x56AB2F);
        blend("NEON_RED", "Neon Red", 0xFF416C, 0xFF4B2B);
        blend("PINK_BLUE", "Pink Blue", 0xEC6EAD, 0x3494E6);
        blend("INDIGO", "Indigo", 0x4A00E0, 0x8E2DE2);
        blend("HOT_PINK", "Hot Pink", 0xEE4FEE, 0xFDDBF5);
        blend("ORANGE_JUICE", "Orange Juice", 0xFC4A1A, 0xF7B733);
        blend("PASTEL_PINK", "Pastel Pink", 0xF39BB2, 0xCFC4F3);
        blend("PUMPKIN", "Pumpkin", 0xF1A662, 0xFFD8A9, 0xE38B2A);
        blend("CRIMSON", "Crimson", 0xD73C43, 0x8C1727);
        blend("TEAL_SNOW", "Teal Snow", 0x01ABB3, 0xEAEAEA, 0x12E8E8);
        blend("STEEL_BLUE", "Steel Blue", 0x4286F4, 0x373B44);
        blend("BERRY", "Berry", 0xCE4A7E, 0x7A2C4D);
        blend("GOLDEN_ORANGE", "Golden Orange", 0xF2C94C, 0xF2994A);
        blend("TURQUOISE", "Turquoise", 0x0CE8C7, 0x0CA3E8);
        blend("SKY_BLUE", "Sky Blue", 0x70CEFF, 0x70CEFF);
        blend("WHITE", "White", 0xFFFFFF, 0xFFFFFF);
        blend("LILAC", "Lilac", 0xE2D0F9, 0xCFABFF);
        blend("PERIWINKLE", "Periwinkle", 0x6183FF, 0xCED4FF);
        blend("MOSS_AND_WOOD", "Moss and Wood", 0x4F6D51, 0xAA8B57, 0xF0EBCE);
        blend("SLATE", "Slate", 0x9EA7E4, 0x36394E);
        blend("POWDER_BLUE", "Powder Blue", 0x9ACAEB, 0x5882A1);
        blend("ASH", "Ash", 0x1F1E1E, 0xC4BEBE);
        blend("PINK_AND_BLACK", "Pink and Black", 0xEA76B0, 0x1F1E1E);
        blend("PURPLE", "Purple", 0x524391, 0x755FCF);
        animated("PASTEL_RAINBOW", "Pastel Rainbow", (i, t) -> Theme.hsb(t / 3600.0 + i * 0.05, 0.6F, 1.0F));
        animated("PALE_RAINBOW", "Pale Rainbow", (i, t) -> Theme.hsb(t / 3960.0 - i * 0.05, 0.459F, 1.0F));
        animated("RAINBOW_WAVE", "Rainbow Wave", (i, t) -> Theme.hsb(fold(t / 3960.0 - i * 0.05), 0.459F, 1.0F));
        animated("PERIWINKLE_PULSE", "Periwinkle Pulse", (i, t) -> Theme.scale(0x8A8AFF, breathe(t / 6000.0 - i * 0.05, 0.6)));
        animated("MUTED_RAINBOW", "Muted Rainbow", (i, t) -> Theme.hsb(t / 1020.0 / 4.0 + i * 0.05, 0.55F, 0.9F));
        animated("BLUE_PULSE", "Blue Pulse", (i, t) -> Theme.mix(0x00C0FF, 0x007399, breathe(t / 6000.0 + i * 0.05, 1.0)));
        animated("MAGENTA_PULSE", "Magenta Pulse", (i, t) -> Theme.scale(0xA43691, breathe(t / 4500.0 - i * 0.06, 0.6)));
        animated("COOL_RAINBOW", "Cool Rainbow", (i, t) -> Theme.hsb(breathe(t / 4500.0 - i * 0.03, 0.5), 0.5F, 1.0F));
        of("TRANS_FLAG", "Trans Flag", 0x16364A, 0x55CDFC, 0xF7A8B8, 0xFFFFFF);
    }

    private Themes() {
    }

    /** Null when there is no such theme. */
    public static Theme get(String id) {
        return BY_ID.get(id);
    }

    private static void add(Theme theme) {
        LIST.add(theme);
        if (BY_ID.put(theme.id, theme) != null) {
            throw new IllegalStateException("Duplicate theme " + theme.id);
        }
    }

    private static void of(String id, String label, int... colors) {
        add(Theme.of(id, label, colors));
    }

    private static void blend(String id, String label, int... colors) {
        add(Theme.blend(id, label, colors));
    }

    private static void animated(String id, String label, Theme.Wave wave) {
        add(Theme.animated(id, label, wave));
    }

    /** 1 at the top of the cycle, down to 1 - depth and back, twice per turn. */
    private static float breathe(double turn, double depth) {
        return (float) (1.0 - Math.abs(Math.sin(turn * Math.PI * 2.0)) * depth);
    }

    /** Runs a hue down for half the turn and up for the other half. */
    private static double fold(double turn) {
        double t = turn - Math.floor(turn);
        return t < 0.5 ? -t : t;
    }
}

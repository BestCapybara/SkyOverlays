package dev.skyoverlays.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.skyoverlays.SkyConfig;
import dev.skyoverlays.SkyOverlays;
import dev.skyoverlays.SkyScreen;
import dev.skyoverlays.SkyStyle;
import dev.skyoverlays.Theme;
import dev.skyoverlays.Themes;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.ChatScreen;

public final class SkyTest implements FabricClientGameTest {
    private ClientGameTestContext context;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        SkyConfig config = SkyOverlays.config();
        SkyOverlays.LOGGER.info("Graphics device: {}", RenderSystem.getDevice().getDeviceInfo());
        // Resizing through the test API hangs the GPU on Vulkan (NVIDIA 620), with or without this mod.
        if (RenderSystem.getDevice().getDeviceInfo().backendName().equals("OpenGL")) {
            context.getInput().resizeWindow(1280, 720);
        }
        context.runOnClient(client -> {
            client.options.guiScale().set(3);
            client.resizeGui();
        });

        context.setScreen(() -> new SkyScreen(null));
        context.waitTicks(3);
        shot("menu-title");
        context.setScreen(() -> null);

        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("tp @a 0 -40 0 40 -12");
            world.getConnection().waitForChunksRender();

            // -PtestPart=skies or menus runs half of the test, so both can run at once.
            String part = System.getProperty("skyoverlays.testPart", "all");
            if (part.equals("all") || part.equals("skies")) {
                testSkies(config, world);
            }
            if (part.equals("all") || part.equals("menus")) {
                testMenus(config);
            }
            if (part.equals("all") || part.equals("player")) {
                testPlayer(config, world);
            }
            if (part.equals("all") || part.equals("hand")) {
                testHand(config, world);
            }
        }
    }

    private void testSkies(SkyConfig config, TestSingleplayerContext world) {
        config.enabled = false;
        Path vanilla = shot("off");
        config.enabled = true;
        for (SkyStyle style : SkyStyle.values()) {
            config.style = style;
            Path first = shot("sky-" + style.label);
            check(difference(vanilla, first) > 0.03, style + " did not change the sky");
            context.waitTicks(20);
            Path second = shot("sky-" + style.label + "-later");
            check(difference(first, second) > 0.0005, style + " is not moving");
        }

        config.style = SkyStyle.AURORA;
        config.blend = SkyConfig.Blend.GLOW;
        shot("glow-day");
        config.blend = SkyConfig.Blend.COVER;
        config.style = SkyStyle.FLOW;
        config.opacity = 0.4F;
        shot("opacity-40");
        config.opacity = 1.0F;
        world.getServer().runCommand("time set 13500");
        context.waitTicks(5);
        world.getServer().runCommand("tp @a 0 -40 0 90 -10");
        context.waitTicks(5);
        shot("sunset-sun-over-sky");
        config.sunAndMoon = false;
        shot("sunset-no-sun");
        config.sunAndMoon = true;

        config.style = SkyStyle.NEBULA;
        world.getServer().runCommand("execute in minecraft:the_end run tp @a 200 90 0 40 -12");
        context.waitTicks(40);
        shot("end");
        world.getServer().runCommand("execute in minecraft:the_nether run tp @a 0 140 0 40 -12");
        context.waitTicks(40);
        shot("nether");
        config.nether = false;
        shot("nether-off");
        config.nether = true;
    }

    private void testPlayer(SkyConfig config, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode creative @a");
        world.getServer().runCommand("tp @a 0 -60 0 40 10");
        world.getServer().runCommand("item replace entity @a armor.head with player_head");
        world.getServer().runCommand("item replace entity @a armor.chest with diamond_chestplate[enchantments={protection:1}]");
        world.getServer().runCommand("item replace entity @a armor.legs with leather_leggings");
        world.getServer().runCommand("item replace entity @a armor.feet with iron_boots");
        config.style = SkyStyle.NEBULA;
        context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        context.waitTicks(30);
        Path plain = shot("player-off");
        config.paintCape = true;
        Path cape = shot("player-cape");
        check(middle(plain, cape) > 0.01, "The cape was not painted");
        context.waitTicks(20);
        config.paintArmor = true;
        Path armor = shot("player-cape-armor");
        check(middle(cape, armor) > 0.004, "The armor was not painted");
        config.paintBody = true;
        shot("player-all");
        config.playerPattern = SkyConfig.Pattern.SCREEN;
        shot("player-all-screen");
        config.playerPattern = SkyConfig.Pattern.MODEL;
        context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        shot("player-front");
        world.getServer().runCommand("item replace entity @a armor.head with air");
        world.getServer().runCommand("item replace entity @a armor.chest with air");
        world.getServer().runCommand("item replace entity @a armor.legs with air");
        context.waitTicks(10);
        shot("player-body-front");
        config.playerMatchesSky = false;
        config.playerStyle = SkyStyle.INFERNO;
        config.playerPalette = "OCEAN";
        shot("player-own-look");
        config.playerMatchesSky = true;
        context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        world.getServer().runCommand("time set midnight");
        context.waitTicks(10);
        shot("player-night-glow");
        config.playerGlow = false;
        config.playerOutline = false;
        shot("player-night-dark");
        config.playerGlow = config.playerOutline = true;
        world.getServer().runCommand("item replace entity @a armor.chest with elytra");
        context.waitTicks(10);
        shot("player-elytra");
        world.getServer().runCommand("gamemode survival @a");
        context.waitTicks(10);
        context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(5);
        shot("player-inventory");
        context.setScreen(() -> null);
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F1);
        config.paintCape = config.paintArmor = config.paintBody = false;
        context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
    }

    private void testHand(SkyConfig config, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode creative @a");
        world.getServer().runCommand("tp @a 0 -60 0 40 10");
        config.style = SkyStyle.NEBULA;
        context.waitTicks(30);
        Path plain = shot("hand-off");
        config.handChams = true;
        Path arm = shot("hand-arm");
        check(lowerRight(plain, arm) > 0.01, "The arm was not painted");
        check(difference(plain, arm, 0.0, 0.4, 0.6, 0.85) < 0.01, "More than the hand was painted");
        world.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_sword[enchantments={sharpness:1}]");
        world.getServer().runCommand("item replace entity @a weapon.offhand with shield");
        context.waitTicks(20);
        Path sword = shot("hand-sword-shield");
        context.waitTicks(20);
        check(lowerRight(sword, shot("hand-sword-later")) > 0.001, "The hand does not move");
        config.handPattern = SkyConfig.HandPattern.HAND;
        shot("hand-follows");
        config.handPattern = SkyConfig.HandPattern.WORLD;
        shot("hand-world");
        config.handPattern = SkyConfig.HandPattern.SCREEN;
        world.getServer().runCommand("item replace entity @a weapon.mainhand with grass_block");
        world.getServer().runCommand("item replace entity @a weapon.offhand with air");
        config.handMatchesSky = false;
        config.handStyle = SkyStyle.INFERNO;
        config.handPalette = "OCEAN";
        config.handLineColor = SkyConfig.LineColor.RAINBOW;
        context.waitTicks(20);
        shot("hand-block-own");
        config.handFill = 0.0F;
        config.handDetail = 0.0F;
        shot("hand-only-outline");
        config.handDetail = 1.0F;
        config.handLineOpacity = 0.0F;
        Path bare = shot("hand-nothing");
        config.handFill = 0.95F;
        config.handDetail = 0.25F;
        config.handLineOpacity = 1.0F;
        config.handLineColor = SkyConfig.LineColor.THEME;
        config.handGlowSize = 40.0F;
        config.handLineWidth = 12.0F;
        config.handMatchesSky = true;
        check(lowerRight(bare, shot("hand-wide-glow")) > 0.01, "The hand is no longer painted");
        config.handGlowSize = 14.0F;
        config.handLineWidth = 2.5F;
        config.handChams = false;
    }

    private static double lowerRight(Path a, Path b) {
        return difference(a, b, 0.6, 1.0, 0.5, 0.95);
    }

    private void testMenus(SkyConfig config) {
        context.getInput().pressKey(InputConstants.KEY_K);
        context.waitTicks(3);
        check(context.computeOnClient(client -> client.gui.screen() == null), "K still opens a screen");
        context.getInput().pressKey(options -> options.keyChat);
        context.waitForScreen(ChatScreen.class);
        context.getInput().typeChars("/skyoverlay");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitForScreen(SkyScreen.class);
        context.waitTicks(3);
        testModernMenu(config);
        testMinecraftMenu(config);
    }

    /** Positions are in the menu's own units; see SkyMenu. */
    private void testModernMenu(SkyConfig config) {
        shot("menu-skies");
        testMoveAndSize(config);
        // The fourth sky, then the same one from its new place in front
        click(357, 305);
        check(config.starredSkies.equals(java.util.Collections.singletonList("GALAXY")), "Starred skies: " + config.starredSkies);
        context.waitTicks(3);
        shot("menu-skies-starred");
        click(110, 230);
        check(config.style == SkyStyle.GALAXY, "The starred sky is not first: " + config.style);
        click(183, 179);
        check(config.starredSkies.isEmpty(), "The star did not come off: " + config.starredSkies);
        SkyStyle before = config.style;
        click(290, 230);
        check(config.style == SkyStyle.NEBULA, "Clicking the second sky chose " + config.style + " after " + before);
        context.getInput().scroll(-6);
        context.waitTicks(20);
        shot("menu-skies-scrolled");
        float place = config.menuScroll[0];
        check(place > 100.0F, "Scrolling was not remembered: " + place);
        context.setScreen(() -> null);
        SkyConfig saved = SkyConfig.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skyoverlays.json"));
        check(saved.menuScroll[0] == place, "The place was not saved: " + saved.menuScroll[0]);
        context.setScreen(() -> new SkyScreen(null));
        context.waitTicks(3);
        check(config.menuScroll[0] == place, "The menu reopened at " + config.menuScroll[0] + " instead of " + place);
        shot("menu-skies-reopened");
        click(200, 134);
        context.getInput().typeChars("storm");
        context.waitTicks(20);
        shot("menu-skies-search");
        click(110, 230);
        check(config.style == SkyStyle.STORM, "Search then click chose " + config.style);

        click(136, 94);
        context.waitTicks(10);
        shot("menu-colors");
        // The second theme
        click(354, 340);
        check(config.starredThemes.size() == 1, "Starred themes: " + config.starredThemes);
        String favorite = config.starredThemes.get(0);
        check(favorite.equals(dev.skyoverlays.Themes.ALL.get(1).id), "Starred " + favorite);
        context.waitTicks(3);
        shot("menu-colors-starred");
        click(110, 260);
        check(config.palette.equals(favorite), "The starred theme is not first: " + config.palette);
        click(178, 260);
        check(config.starredThemes.isEmpty(), "The star did not come off: " + config.starredThemes);
        config.palette = SkyConfig.MATCH_SKY;
        context.waitTicks(3);
        click(200, 182);
        check(config.palette.equals(SkyConfig.CUSTOM), "Customize chose " + config.palette);
        context.waitTicks(3);
        int light = config.customColors[2];
        click(120, 320);
        check(config.customColors[2] != light, "The color square did nothing");
        light = config.customColors[2];
        click(354, 290);
        check(config.customColors[2] != light, "The hue strip did nothing");
        click(250, 398);
        for (int i = 0; i < 7; i++) {
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        }
        context.getInput().typeChars("#12AB9F");
        context.waitTicks(2);
        check(config.customColors[2] == 0x12AB9F, "Typed hex gave " + Integer.toHexString(config.customColors[2]));
        click(140, 438);
        context.getInput().typeChars("My Sky 1");
        shot("menu-custom");
        click(330, 438);
        check(config.presets.size() == 1 && config.presets.get(0).name.equals("My Sky 1")
            && config.presets.get(0).colors[2] == 0x12AB9F && config.palette.equals("preset:My Sky 1"), "Preset was not saved");
        context.waitTicks(3);
        shot("menu-preset-saved");
        SkyConfig loaded = SkyConfig.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skyoverlays.json"));
        check(loaded.palette.equals("preset:My Sky 1") && loaded.colors(loaded.style)[2] == 0x12AB9F, "Preset did not survive a reload");
        // The preset is in the third tile of "Yours"; its delete button is at the right end.
        click(184, 306);
        check(config.presets.isEmpty() && config.palette.equals(SkyConfig.CUSTOM), "Preset was not deleted");
        config.palette = SkyConfig.MATCH_SKY;
        context.waitTicks(2);
        context.getInput().scroll(-13);
        context.waitTicks(20);
        shot("menu-themes");
        click(200, 134);
        context.getInput().typeChars("cotton");
        context.waitTicks(20);
        click(110, 204);
        check(config.palette.equals("COTTON_CANDY"), "Theme search chose " + config.palette);
        shot("menu-theme-search");
        config.palette = "RAINBOW";
        int[] now = Themes.get("RAINBOW").colors();
        context.waitTicks(20);
        check(!java.util.Arrays.equals(now, Themes.get("RAINBOW").colors()), "Rainbow is not animated");
        for (Theme theme : Themes.ALL) {
            check(theme.colors().length == 4, theme.id);
        }
        shot("menu-rainbow");
        config.palette = SkyConfig.MATCH_SKY;

        // The player tab, first with the sky's own look, then with another
        click(202, 94);
        context.waitTicks(10);
        shot("menu-player");
        for (int row = 0; row < 3; row++) {
            click(200, 173 + row * 44);
        }
        check(config.paintCape && config.paintArmor && config.paintBody, "The player switches did nothing");
        click(200, 331);
        check(!config.playerMatchesSky, "The match switch did nothing");
        context.getInput().scroll(-7);
        context.waitTicks(20);
        shot("menu-player-own");
        config.playerMatchesSky = true;
        config.paintCape = config.paintArmor = config.paintBody = false;

        // The hand tab
        click(268, 94);
        context.waitTicks(10);
        shot("menu-hand");
        click(200, 173);
        check(config.handChams, "The hand switch did nothing");
        click(200, 217);
        check(!config.handMatchesSky, "The hand's match switch did nothing");
        context.waitTicks(10);
        shot("menu-hand-own");
        config.handChams = false;
        config.handMatchesSky = true;

        click(333, 94);
        context.waitTicks(10);
        shot("menu-options");
        click(40, 175);
        check(config.opacity < 0.2F, "Opacity slider gave " + config.opacity);
        config.opacity = 1.0F;
        context.getInput().scroll(-30);
        context.waitTicks(20);
        shot("menu-options-end");
        click(200, 459);
        check(config.minecraftMenu, "The Minecraft style switch did nothing");
    }

    private void testMinecraftMenu(SkyConfig config) {
        context.waitTicks(3);
        shot("minecraft-options");
        clickGui(26, 28);
        shot("minecraft-skies");
        // The search from before is still there, so clear it.
        clickGui(100, 50);
        for (int i = 0; i < 6; i++) {
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        }
        context.waitTicks(3);
        shot("minecraft-skies-all");
        clickGui(60, 85);
        check(config.style == SkyStyle.FLOW, "Minecraft menu chose " + config.style);
        clickGui(68, 28);
        clickGui(100, 50);
        for (int i = 0; i < 7; i++) {
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        }
        shot("minecraft-colors");
        config.palette = SkyConfig.CUSTOM;
        context.waitTicks(2);
        shot("minecraft-custom");
        config.palette = SkyConfig.MATCH_SKY;
        clickGui(166, 227);
        context.waitTicks(3);
        check(context.computeOnClient(client -> client.gui.screen() == null), "Done did not close the menu");
        config.minecraftMenu = false;
    }

    /** Drags the panel by its title, then changes its size and puts it back. */
    private void testMoveAndSize(SkyConfig config) {
        check(config.menuX == 0.5F && config.menuY == 0.5F && config.menuScale == 1.0F, "The menu did not start centered");
        double[] from = modern(190, 30, config);
        drag(from[0], from[1], from[0] + 150, from[1] - 40);
        double[] moved = modern(190, 30, config);
        check(Math.abs(moved[0] - from[0] - 150) < 2 && Math.abs(moved[1] - from[1] + 40) < 2,
            "Dragging moved the menu by " + (moved[0] - from[0]) + ", " + (moved[1] - from[1]));
        shot("menu-dragged");
        drag(moved[0], moved[1], 1, 1);
        check(config.menuX == 0.0F && config.menuY == 0.0F, "The menu left the screen: " + config.menuX + ", " + config.menuY);
        shot("menu-corner");

        click(333, 94);
        context.getInput().scroll(-30);
        context.waitTicks(20);
        // The size slider and the center button are above the last switch.
        double[] slider = modern(200, 366, config);
        double[] low = modern(100, 366, config);
        drag(slider[0], slider[1], low[0], low[1]);
        check(config.menuScale < 0.8F && config.menuScale > 0.5F, "Size slider gave " + config.menuScale);
        context.waitTicks(20);
        shot("menu-small");
        config.menuScale = 1.5F;
        context.waitTicks(20);
        shot("menu-large");
        config.menuScale = 1.0F;
        context.waitTicks(3);
        context.getInput().scroll(-30);
        context.waitTicks(20);
        click(200, 415);
        check(config.menuX == 0.5F && config.menuY == 0.5F, "The center button did nothing");
        context.getInput().scroll(30);
        context.waitTicks(20);
        click(80, 94);
        context.waitTicks(20);
    }

    /** Positions count from 16 pixels left of and above the panel. */
    private double[] modern(double x, double y, SkyConfig config) {
        int w = context.computeOnClient(client -> client.getWindow().getWidth());
        int h = context.computeOnClient(client -> client.getWindow().getHeight());
        double unit = Math.max(Math.min(w / 1075.0, h / 675.0), 0.6) * config.menuScale;
        return new double[]{
            (x - 16) * unit + (w - 372 * unit) * config.menuX,
            (y - 16) * unit + (h - Math.min(480, h / unit - 16) * unit) * config.menuY};
    }

    private void click(double x, double y) {
        double[] at = modern(x, y, SkyOverlays.config());
        press(at[0], at[1]);
    }

    private void clickGui(double x, double y) {
        int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        int w = context.computeOnClient(client -> client.getWindow().getWidth());
        int h = context.computeOnClient(client -> client.getWindow().getHeight());
        press(x * scale + (w - 224 * scale) / 2.0, y * scale + (h - Math.min(240 * scale, h)) / 2.0);
    }

    private void drag(double fromX, double fromY, double toX, double toY) {
        context.getInput().setCursorPos(fromX, fromY);
        context.waitTick();
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.getInput().setCursorPos((fromX + toX) / 2, (fromY + toY) / 2);
        context.waitTicks(2);
        context.getInput().setCursorPos(toX, toY);
        context.waitTicks(2);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private void press(double x, double y) {
        context.getInput().setCursorPos(x, y);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private Path shot(String name) {
        context.waitTicks(2);
        return context.takeScreenshot(TestScreenshotOptions.of(name));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    /** Only where the player stands in third person. */
    private static double middle(Path a, Path b) {
        return difference(a, b, 0.4, 0.6, 0.3, 0.8);
    }

    /** Mean difference per channel, 0 to 1, over the upper half of the picture. */
    private static double difference(Path a, Path b) {
        return difference(a, b, 0.0, 1.0, 0.0, 0.5);
    }

    private static double difference(Path a, Path b, double x0, double x1, double y0, double y1) {
        try (InputStream inA = Files.newInputStream(a); InputStream inB = Files.newInputStream(b);
             NativeImage left = NativeImage.read(inA); NativeImage right = NativeImage.read(inB)) {
            long sum = 0;
            int count = 0;
            for (int y = (int) (left.getHeight() * y0); y < left.getHeight() * y1; y += 4) {
                for (int x = (int) (left.getWidth() * x0); x < left.getWidth() * x1; x += 4) {
                    int p = left.getPixel(x, y);
                    int q = right.getPixel(x, y);
                    for (int shift = 0; shift < 24; shift += 8) {
                        sum += Math.abs((p >> shift & 255) - (q >> shift & 255));
                        count++;
                    }
                }
            }
            return sum / 255.0 / count;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}

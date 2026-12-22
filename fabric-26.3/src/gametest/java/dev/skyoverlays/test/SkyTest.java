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
            if (!part.equals("menus")) {
                testSkies(config, world);
            }
            if (!part.equals("skies")) {
                testMenus(config);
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
        SkyStyle before = config.style;
        click(290, 230);
        check(config.style == SkyStyle.NEBULA, "Clicking the second sky chose " + config.style + " after " + before);
        context.getInput().scroll(-6);
        context.waitTicks(20);
        shot("menu-skies-scrolled");
        click(200, 134);
        context.getInput().typeChars("storm");
        context.waitTicks(20);
        shot("menu-skies-search");
        click(110, 230);
        check(config.style == SkyStyle.STORM, "Search then click chose " + config.style);

        click(200, 94);
        context.waitTicks(10);
        shot("menu-colors");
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

        click(320, 94);
        context.waitTicks(10);
        shot("menu-options");
        click(40, 175);
        check(config.opacity < 0.2F, "Opacity slider gave " + config.opacity);
        config.opacity = 1.0F;
        context.getInput().scroll(-30);
        context.waitTicks(20);
        shot("menu-options-end");
        click(200, 487);
        check(config.minecraftMenu, "The Minecraft style switch did nothing");
    }

    private void testMinecraftMenu(SkyConfig config) {
        context.waitTicks(3);
        shot("minecraft-options");
        clickGui(40, 28);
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
        clickGui(112, 28);
        clickGui(100, 50);
        for (int i = 0; i < 7; i++) {
            context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
        }
        shot("minecraft-colors");
        config.palette = SkyConfig.CUSTOM;
        context.waitTicks(2);
        shot("minecraft-custom");
        config.palette = SkyConfig.MATCH_SKY;
        clickGui(166, context.computeOnClient(client -> client.getWindow().getGuiScaledHeight()) - 13);
        context.waitTicks(3);
        check(context.computeOnClient(client -> client.gui.screen() == null), "Done did not close the menu");
        config.minecraftMenu = false;
    }

    private void click(double x, double y) {
        double unit = context.computeOnClient(client ->
            Math.max(Math.min(client.getWindow().getWidth() / 860.0, client.getWindow().getHeight() / 540.0), 0.6));
        press(x * unit, y * unit);
    }

    private void clickGui(double x, double y) {
        int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        press(x * scale, y * scale);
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

    /** Mean difference per channel, 0 to 1, over the upper half of the picture. */
    private static double difference(Path a, Path b) {
        try (InputStream inA = Files.newInputStream(a); InputStream inB = Files.newInputStream(b);
             NativeImage left = NativeImage.read(inA); NativeImage right = NativeImage.read(inB)) {
            long sum = 0;
            int count = 0;
            for (int y = 0; y < left.getHeight() / 2; y += 4) {
                for (int x = 0; x < left.getWidth(); x += 4) {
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

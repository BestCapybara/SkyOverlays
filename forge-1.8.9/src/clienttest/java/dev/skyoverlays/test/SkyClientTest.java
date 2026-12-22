package dev.skyoverlays.test;

import dev.skyoverlays.SkyConfig;
import dev.skyoverlays.SkyStyle;
import dev.skyoverlays.forge.SkyGui;
import dev.skyoverlays.forge.SkyOverlaysForge;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.concurrent.Callable;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Teleporter;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import org.lwjgl.opengl.Display;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** Plays through the mod with real mouse and keyboard input, saves screenshots and quits. */
@Mod(modid = "skyoverlays-test", name = "Sky Overlays Test", version = "1", clientSideOnly = true)
public final class SkyClientTest {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final String part = System.getProperty("skyoverlays.testPart", "all");
    private int shots;
    private Robot robot;

    @Mod.EventHandler
    public void loaded(FMLLoadCompleteEvent event) {
        Thread thread = new Thread("Sky test") {
            @Override
            public void run() {
                String result = "PASS";
                try {
                    script();
                } catch (Throwable e) {
                    e.printStackTrace();
                    result = "FAIL " + e;
                }
                System.out.println("SKYTEST " + result);
                FMLCommonHandler.instance().exitJava(result.equals("PASS") ? 0 : 1, true);
            }
        };
        thread.setDaemon(true);
        thread.start();
    }

    private void script() throws Exception {
        robot = new Robot();
        // On Wayland the first few events only open the connection and are lost.
        for (int i = 0; i < 5; i++) {
            key(KeyEvent.VK_SHIFT);
            robot.mouseMove(300 + i, 300);
            Thread.sleep(200);
        }
        waitFor("the main menu", () -> mc.currentScreen instanceof GuiMainMenu);
        SkyConfig config = SkyOverlaysForge.config();
        run(() -> System.out.println("SKYTEST GPU " + GL11.glGetString(GL11.GL_RENDERER) + ", " + GL11.glGetString(GL11.GL_VERSION)));
        run(() -> mc.gameSettings.guiScale = 3);
        run(() -> mc.gameSettings.pauseOnLostFocus = false);
        run(() -> mc.displayGuiScreen(new SkyGui(null)));
        Thread.sleep(700);
        shot("menu-title");
        run(() -> mc.displayGuiScreen(null));
        run(() -> {
            WorldSettings settings = new WorldSettings(1L, WorldSettings.GameType.SPECTATOR, false, false, WorldType.FLAT);
            mc.launchIntegratedServer("skytest", "skytest", settings.enableCommands());
        });
        waitFor("the world", () -> mc.thePlayer != null && mc.theWorld != null && mc.currentScreen == null);
        Thread.sleep(1500);
        chat("/time set 6000");
        chat("/tp @a 0 8 0 40 -12");
        Thread.sleep(1500);

        if (!part.equals("menus")) {
            skies(config);
        }
        if (!part.equals("skies")) {
            menus(config);
        }
    }

    private void skies(SkyConfig config) throws Exception {
        config.enabled = false;
        BufferedImage off = shot("off");
        config.enabled = true;
        for (SkyStyle style : SkyStyle.values()) {
            config.style = style;
            Thread.sleep(80);
            BufferedImage first = shot("sky-" + style.label);
            check(difference(off, first) > 0.03, style + " did not change the sky");
            Thread.sleep(700);
            check(difference(first, shot("sky-" + style.label + "-later")) > 0.0005, style + " is not moving");
        }
        config.style = SkyStyle.AURORA;
        config.blend = SkyConfig.Blend.GLOW;
        shot("glow-day");
        config.blend = SkyConfig.Blend.COVER;
        config.style = SkyStyle.FLOW;
        config.opacity = 0.4F;
        shot("opacity-40");
        config.opacity = 1.0F;
        mc.gameSettings.thirdPersonView = 1;
        shot("third-person");
        mc.gameSettings.thirdPersonView = 0;
        chat("/time set 12800");
        chat("/tp @a 0 8 0 90 -10");
        Thread.sleep(1200);
        shot("sunset-sun-over-sky");
        config.opacity = 0.3F;
        shot("sunset-opacity-30");
        config.opacity = 1.0F;
        chat("/tp @a 0 8 0 -90 -10");
        chat("/time set 14000");
        Thread.sleep(1200);
        shot("moon");
        config.sunAndMoon = false;
        shot("no-moon");
        config.sunAndMoon = true;
        config.enabled = false;
        shot("moon-vanilla");
        config.enabled = true;

        config.style = SkyStyle.NEBULA;
        for (int dimension : new int[]{-1, 1}) {
            MinecraftServer server = MinecraftServer.getServer();
            server.addScheduledTask(() -> {
                EntityPlayerMP player = server.getConfigurationManager().getPlayerList().get(0);
                // Straight there: without a portal the normal way fails.
                server.getConfigurationManager().transferPlayerToDimension(player, dimension, new Teleporter(server.worldServerForDimension(dimension)) {
                    @Override
                    public void placeInPortal(Entity entity, float yaw) {
                        entity.setLocationAndAngles(0.0, 150.0, 0.0, yaw, 0.0F);
                    }
                });
            });
            waitFor("dimension " + dimension, () -> mc.theWorld != null && mc.theWorld.provider.getDimensionId() == dimension && mc.currentScreen == null);
            Thread.sleep(2500);
            chat("/tp @a ~ 150 ~ 40 -12");
            Thread.sleep(1000);
            shot("dimension" + dimension);
            config.opacity = 0.5F;
            shot("dimension" + dimension + "-half");
            config.opacity = 1.0F;
            config.enabled = false;
            shot("dimension" + dimension + "-off");
            config.enabled = true;
        }
    }

    private void menus(SkyConfig config) throws Exception {
        config.style = SkyStyle.FLOW;
        call(() -> {
            // What the chat screen does with a typed command.
            new GuiChat() {
                void send() {
                    mc = SkyClientTest.this.mc;
                    sendChatMessage("/skyoverlay");
                }
            }.send();
            return null;
        });
        check(ClientCommandHandler.instance.getCommands().containsKey("skyoverlay"), "No command");
        waitFor("the menu", () -> mc.currentScreen instanceof SkyGui);
        Thread.sleep(900);
        shot("menu-skies");
        click(290, 230);
        check(config.style == SkyStyle.NEBULA, "Clicking the second sky chose " + config.style);
        robot.mouseWheel(6);
        Thread.sleep(1200);
        shot("menu-skies-scrolled");
        click(200, 134);
        type("storm");
        Thread.sleep(700);
        shot("menu-skies-search");
        click(110, 230);
        check(config.style == SkyStyle.STORM, "Search then click chose " + config.style);

        click(200, 94);
        Thread.sleep(500);
        shot("menu-colors");
        click(200, 182);
        check(config.palette.equals(SkyConfig.CUSTOM), "Customize chose " + config.palette);
        int light = config.customColors[2];
        click(120, 320);
        check(config.customColors[2] != light, "The color square did nothing");
        light = config.customColors[2];
        click(354, 290);
        check(config.customColors[2] != light, "The hue strip did nothing");
        click(250, 398);
        for (int i = 0; i < 6; i++) {
            key(KeyEvent.VK_BACK_SPACE);
        }
        type("12ab9f");
        check(config.customColors[2] == 0x12AB9F, "Typed hex gave " + Integer.toHexString(config.customColors[2]));
        click(140, 438);
        type("my sky 1");
        shot("menu-custom");
        click(330, 438);
        check(config.presets.size() == 1 && config.palette.equals("preset:my sky 1") && config.presets.get(0).colors[2] == 0x12AB9F, "Preset was not saved");
        shot("menu-preset-saved");
        click(184, 306);
        check(config.presets.isEmpty() && config.palette.equals(SkyConfig.CUSTOM), "Preset was not deleted");
        config.palette = SkyConfig.MATCH_SKY;
        robot.mouseWheel(13);
        Thread.sleep(1200);
        shot("menu-themes");
        click(200, 134);
        type("cotton");
        Thread.sleep(700);
        click(110, 204);
        check(config.palette.equals("COTTON_CANDY"), "Theme search chose " + config.palette);
        shot("menu-theme-search");
        config.palette = SkyConfig.MATCH_SKY;

        click(320, 94);
        Thread.sleep(500);
        shot("menu-options");
        click(40, 175);
        check(config.opacity < 0.2F, "Opacity slider gave " + config.opacity);
        config.opacity = 1.0F;
        robot.mouseWheel(30);
        Thread.sleep(1200);
        shot("menu-options-end");
        click(200, 487);
        check(config.minecraftMenu, "The Minecraft style switch did nothing");

        Thread.sleep(300);
        shot("minecraft-options");
        clickAt(40 * 3, 28 * 3);
        clickAt(100 * 3, 50 * 3);
        for (int i = 0; i < 6; i++) {
            key(KeyEvent.VK_BACK_SPACE);
        }
        Thread.sleep(700);
        shot("minecraft-skies");
        clickAt(60 * 3, 85 * 3);
        check(config.style == SkyStyle.FLOW, "Minecraft menu chose " + config.style);
        clickAt(112 * 3, 28 * 3);
        clickAt(100 * 3, 50 * 3);
        for (int i = 0; i < 7; i++) {
            key(KeyEvent.VK_BACK_SPACE);
        }
        shot("minecraft-colors");
        config.palette = SkyConfig.CUSTOM;
        Thread.sleep(200);
        shot("minecraft-custom");
        config.palette = SkyConfig.MATCH_SKY;
        clickAt(166 * 3, mc.displayHeight - 13 * 3);
        Thread.sleep(300);
        check(mc.currentScreen == null, "Done did not close the menu");
        shot("after-menu");
    }

    // Menu units, like in SkyMenu
    private void click(double x, double y) throws Exception {
        double unit = Math.max(Math.min(mc.displayWidth / 860.0, mc.displayHeight / 540.0), 0.6);
        clickAt(x * unit, y * unit);
    }

    private void clickAt(double x, double y) throws Exception {
        robot.mouseMove(Display.getX() + (int) x + 3, Display.getY() + (int) y);
        Thread.sleep(50);
        robot.mouseMove(Display.getX() + (int) x, Display.getY() + (int) y);
        Thread.sleep(150);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        Thread.sleep(100);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        Thread.sleep(200);
    }

    private void type(String text) throws Exception {
        for (char c : text.toUpperCase().toCharArray()) {
            key(c);
        }
        Thread.sleep(200);
    }

    private void key(int code) throws Exception {
        robot.keyPress(code);
        Thread.sleep(25);
        robot.keyRelease(code);
        Thread.sleep(25);
    }

    private void chat(String message) throws Exception {
        run(() -> mc.thePlayer.sendChatMessage(message));
        Thread.sleep(100);
    }

    private BufferedImage shot(String name) throws Exception {
        Thread.sleep(100);
        BufferedImage image = call(this::grab);
        File file = new File(mc.mcDataDir, String.format("screenshots/%02d_%s.png", shots++, name.replace(' ', '-')));
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        return image;
    }

    /** The last finished frame, still in Minecraft's own image. */
    private BufferedImage grab() {
        int w = mc.displayWidth;
        int h = mc.displayHeight;
        ByteBuffer pixels = BufferUtils.createByteBuffer(w * h * 4);
        mc.getFramebuffer().bindFramebuffer(false);
        GL11.glReadPixels(0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < w * h; i++) {
            int rgb = (pixels.get(i * 4) & 255) << 16 | (pixels.get(i * 4 + 1) & 255) << 8 | pixels.get(i * 4 + 2) & 255;
            image.setRGB(i % w, h - 1 - i / w, rgb);
        }
        return image;
    }

    private void run(Runnable task) throws Exception {
        mc.addScheduledTask(task).get();
    }

    private <T> T call(Callable<T> task) throws Exception {
        return mc.addScheduledTask(task).get();
    }

    private static void waitFor(String what, Callable<Boolean> done) throws Exception {
        for (int i = 0; i < 600; i++) {
            if (done.call()) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Waited too long for " + what);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    /** Mean difference per channel, 0 to 1, over the upper half of the picture. */
    private static double difference(BufferedImage a, BufferedImage b) {
        long sum = 0;
        int count = 0;
        for (int y = 0; y < a.getHeight() / 2; y += 4) {
            for (int x = 0; x < a.getWidth(); x += 4) {
                int p = a.getRGB(x, y);
                int q = b.getRGB(x, y);
                for (int shift = 0; shift < 24; shift += 8) {
                    sum += Math.abs((p >> shift & 255) - (q >> shift & 255));
                    count++;
                }
            }
        }
        return sum / 255.0 / count;
    }
}

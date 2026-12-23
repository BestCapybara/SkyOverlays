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

        if (part.equals("all") || part.equals("skies")) {
            skies(config);
        }
        if (part.equals("all") || part.equals("menus")) {
            menus(config);
        }
        if (part.equals("all") || part.equals("player")) {
            player(config);
        }
        if (part.equals("all") || part.equals("hand")) {
            hand(config);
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

    private void player(SkyConfig config) throws Exception {
        chat("/gamemode 1");
        chat("/tp @a 0 4 0 40 10");
        chat("/replaceitem entity @p slot.armor.head minecraft:skull 1 3");
        chat("/replaceitem entity @p slot.armor.chest minecraft:diamond_chestplate 1 0 {ench:[{id:0,lvl:1}]}");
        chat("/replaceitem entity @p slot.armor.legs minecraft:leather_leggings");
        chat("/replaceitem entity @p slot.armor.feet minecraft:iron_boots");
        config.style = SkyStyle.NEBULA;
        mc.gameSettings.thirdPersonView = 1;
        mc.gameSettings.hideGUI = true;
        Thread.sleep(2500);
        BufferedImage plain = shot("player-off");
        config.paintCape = true;
        Thread.sleep(300);
        BufferedImage cape = shot("player-cape");
        check(middle(plain, cape) > 0.01, "The cape was not painted");
        config.paintArmor = true;
        BufferedImage armor = shot("player-cape-armor");
        check(middle(cape, armor) > 0.004, "The armor was not painted");
        config.paintBody = true;
        shot("player-all");
        config.playerPattern = SkyConfig.Pattern.SCREEN;
        shot("player-all-screen");
        config.playerPattern = SkyConfig.Pattern.MODEL;
        mc.gameSettings.thirdPersonView = 2;
        shot("player-front");
        chat("/clear");
        Thread.sleep(800);
        shot("player-body-front");
        config.playerMatchesSky = false;
        config.playerStyle = SkyStyle.INFERNO;
        config.playerPalette = "OCEAN";
        shot("player-own-look");
        config.playerMatchesSky = true;
        mc.gameSettings.thirdPersonView = 1;
        chat("/time set 18000");
        Thread.sleep(800);
        shot("player-night-glow");
        config.playerGlow = false;
        config.playerOutline = false;
        shot("player-night-dark");
        config.playerGlow = config.playerOutline = true;
        chat("/gamemode 0");
        chat("/time set 6000");
        Thread.sleep(800);
        run(() -> mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiInventory(mc.thePlayer)));
        Thread.sleep(700);
        shot("player-inventory");
        run(() -> mc.displayGuiScreen(null));
        config.paintCape = config.paintArmor = config.paintBody = false;
        BufferedImage after = shot("player-off-again");
        check(difference(after, shot("player-off-again-2")) < 0.05, "Something is left over");
        mc.gameSettings.thirdPersonView = 0;
        mc.gameSettings.hideGUI = false;
    }

    private void hand(SkyConfig config) throws Exception {
        chat("/gamemode 1");
        chat("/tp @a 0 4 0 40 10");
        chat("/clear");
        chat("/gamerule sendCommandFeedback false");
        config.style = SkyStyle.NEBULA;
        Thread.sleep(12000);
        BufferedImage plain = shot("hand-off");
        config.handChams = true;
        Thread.sleep(500);
        BufferedImage arm = shot("hand-arm");
        check(lowerRight(plain, arm) > 0.01, "The arm was not painted");
        check(difference(plain, arm, 0.0, 0.4, 0.6, 0.85) < 0.01, "More than the hand was painted");
        chat("/replaceitem entity @p slot.hotbar.0 minecraft:diamond_sword 1 0 {ench:[{id:16,lvl:1}]}");
        Thread.sleep(1200);
        BufferedImage sword = shot("hand-sword");
        Thread.sleep(700);
        check(lowerRight(sword, shot("hand-sword-later")) > 0.001, "The hand does not move");
        config.handPattern = SkyConfig.HandPattern.HAND;
        shot("hand-follows");
        config.handPattern = SkyConfig.HandPattern.WORLD;
        shot("hand-world");
        config.handPattern = SkyConfig.HandPattern.SCREEN;
        chat("/replaceitem entity @p slot.hotbar.0 minecraft:grass");
        config.handMatchesSky = false;
        config.handStyle = SkyStyle.INFERNO;
        config.handPalette = "OCEAN";
        config.handLineColor = SkyConfig.LineColor.RAINBOW;
        Thread.sleep(1200);
        shot("hand-block-own");
        config.handFill = 0.0F;
        config.handDetail = 0.0F;
        shot("hand-only-outline");
        config.handDetail = 1.0F;
        config.handLineOpacity = 0.0F;
        BufferedImage bare = shot("hand-nothing");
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

    private static double lowerRight(BufferedImage a, BufferedImage b) {
        return difference(a, b, 0.6, 1.0, 0.5, 0.95);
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
        moveAndSize(config);
        // The fourth sky, then the same one from its new place in front
        click(357, 305);
        check(config.starredSkies.equals(java.util.Collections.singletonList("GALAXY")), "Starred skies: " + config.starredSkies);
        Thread.sleep(300);
        shot("menu-skies-starred");
        click(110, 230);
        check(config.style == SkyStyle.GALAXY, "The starred sky is not first: " + config.style);
        click(183, 179);
        check(config.starredSkies.isEmpty(), "The star did not come off: " + config.starredSkies);
        click(290, 230);
        check(config.style == SkyStyle.NEBULA, "Clicking the second sky chose " + config.style);
        robot.mouseWheel(6);
        Thread.sleep(1200);
        shot("menu-skies-scrolled");
        float place = config.menuScroll[0];
        check(place > 100.0F, "Scrolling was not remembered: " + place);
        run(() -> mc.displayGuiScreen(null));
        run(() -> mc.displayGuiScreen(new SkyGui(null)));
        Thread.sleep(700);
        check(config.menuScroll[0] == place, "The menu reopened at " + config.menuScroll[0] + " instead of " + place);
        shot("menu-skies-reopened");
        click(200, 134);
        type("storm");
        Thread.sleep(700);
        shot("menu-skies-search");
        click(110, 230);
        check(config.style == SkyStyle.STORM, "Search then click chose " + config.style);

        click(136, 94);
        Thread.sleep(500);
        shot("menu-colors");
        // The second theme
        click(354, 340);
        check(config.starredThemes.size() == 1, "Starred themes: " + config.starredThemes);
        String favorite = config.starredThemes.get(0);
        check(favorite.equals(dev.skyoverlays.Themes.ALL.get(1).id), "Starred " + favorite);
        Thread.sleep(300);
        shot("menu-colors-starred");
        click(110, 260);
        check(config.palette.equals(favorite), "The starred theme is not first: " + config.palette);
        click(178, 260);
        check(config.starredThemes.isEmpty(), "The star did not come off: " + config.starredThemes);
        config.palette = SkyConfig.MATCH_SKY;
        Thread.sleep(300);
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

        // The player tab, first with the sky's own look, then with another
        click(202, 94);
        Thread.sleep(500);
        shot("menu-player");
        for (int row = 0; row < 3; row++) {
            click(200, 173 + row * 44);
        }
        check(config.paintCape && config.paintArmor && config.paintBody, "The player switches did nothing");
        click(200, 331);
        check(!config.playerMatchesSky, "The match switch did nothing");
        robot.mouseWheel(7);
        Thread.sleep(1200);
        shot("menu-player-own");
        config.playerMatchesSky = true;
        config.paintCape = config.paintArmor = config.paintBody = false;

        // The hand tab
        click(268, 94);
        Thread.sleep(500);
        shot("menu-hand");
        click(200, 173);
        check(config.handChams, "The hand switch did nothing");
        click(200, 217);
        check(!config.handMatchesSky, "The hand's match switch did nothing");
        Thread.sleep(500);
        shot("menu-hand-own");
        config.handChams = false;
        config.handMatchesSky = true;

        click(333, 94);
        Thread.sleep(500);
        shot("menu-options");
        click(40, 175);
        check(config.opacity < 0.2F, "Opacity slider gave " + config.opacity);
        config.opacity = 1.0F;
        robot.mouseWheel(30);
        Thread.sleep(1200);
        shot("menu-options-end");
        click(200, 459);
        check(config.minecraftMenu, "The Minecraft style switch did nothing");

        Thread.sleep(300);
        shot("minecraft-options");
        clickGui(26, 28);
        clickGui(100, 50);
        for (int i = 0; i < 6; i++) {
            key(KeyEvent.VK_BACK_SPACE);
        }
        Thread.sleep(700);
        shot("minecraft-skies");
        clickGui(60, 85);
        check(config.style == SkyStyle.FLOW, "Minecraft menu chose " + config.style);
        clickGui(68, 28);
        clickGui(100, 50);
        for (int i = 0; i < 7; i++) {
            key(KeyEvent.VK_BACK_SPACE);
        }
        shot("minecraft-colors");
        config.palette = SkyConfig.CUSTOM;
        Thread.sleep(200);
        shot("minecraft-custom");
        config.palette = SkyConfig.MATCH_SKY;
        clickGui(166, 227);
        Thread.sleep(300);
        check(mc.currentScreen == null, "Done did not close the menu");
        shot("after-menu");
    }

    /** Drags the panel by its title, then changes its size and puts it back. */
    private void moveAndSize(SkyConfig config) throws Exception {
        check(config.menuX == 0.5F && config.menuY == 0.5F && config.menuScale == 1.0F, "The menu did not start centered");
        double[] from = modern(190, 30);
        drag(from[0], from[1], from[0] + 100, from[1] - 40);
        double[] moved = modern(190, 30);
        check(Math.abs(moved[0] - from[0] - 100) < 3 && Math.abs(moved[1] - from[1] + 40) < 3,
            "Dragging moved the menu by " + (moved[0] - from[0]) + ", " + (moved[1] - from[1]));
        shot("menu-dragged");
        drag(moved[0], moved[1], 2, 2);
        check(config.menuX == 0.0F && config.menuY == 0.0F, "The menu left the screen: " + config.menuX + ", " + config.menuY);
        shot("menu-corner");

        click(333, 94);
        robot.mouseWheel(30);
        Thread.sleep(1200);
        double[] slider = modern(200, 366);
        double[] low = modern(100, 366);
        drag(slider[0], slider[1], low[0], low[1]);
        check(config.menuScale < 0.8F && config.menuScale > 0.5F, "Size slider gave " + config.menuScale);
        Thread.sleep(500);
        shot("menu-small");
        config.menuScale = 1.5F;
        Thread.sleep(500);
        shot("menu-large");
        config.menuScale = 1.0F;
        Thread.sleep(200);
        robot.mouseWheel(30);
        Thread.sleep(1200);
        click(200, 415);
        check(config.menuX == 0.5F && config.menuY == 0.5F, "The center button did nothing");
        robot.mouseWheel(-30);
        Thread.sleep(1200);
        click(80, 94);
        Thread.sleep(500);
    }

    /** Menu units, counted from 16 left of and above the panel. */
    private double[] modern(double x, double y) {
        SkyConfig config = SkyOverlaysForge.config();
        int w = mc.displayWidth;
        int h = mc.displayHeight;
        double unit = Math.max(Math.min(w / 1075.0, h / 675.0), 0.6) * config.menuScale;
        return new double[]{
            (x - 16) * unit + (w - 372 * unit) * config.menuX,
            (y - 16) * unit + (h - Math.min(480, h / unit - 16) * unit) * config.menuY};
    }

    private void click(double x, double y) throws Exception {
        double[] at = modern(x, y);
        clickAt(at[0], at[1]);
    }

    private void clickGui(double x, double y) throws Exception {
        clickAt(x * 3 + (mc.displayWidth - 224 * 3) / 2.0, y * 3 + (mc.displayHeight - Math.min(240 * 3, mc.displayHeight)) / 2.0);
    }

    private void drag(double fromX, double fromY, double toX, double toY) throws Exception {
        robot.mouseMove(Display.getX() + (int) fromX, Display.getY() + (int) fromY);
        Thread.sleep(200);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        Thread.sleep(200);
        for (int i = 1; i <= 5; i++) {
            robot.mouseMove(Display.getX() + (int) (fromX + (toX - fromX) * i / 5), Display.getY() + (int) (fromY + (toY - fromY) * i / 5));
            Thread.sleep(60);
        }
        Thread.sleep(150);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        Thread.sleep(200);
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

    /** Only where the player stands in third person. */
    private static double middle(BufferedImage a, BufferedImage b) {
        return difference(a, b, 0.4, 0.6, 0.3, 0.8);
    }

    /** Mean difference per channel, 0 to 1, over the upper half of the picture. */
    private static double difference(BufferedImage a, BufferedImage b) {
        return difference(a, b, 0.0, 1.0, 0.0, 0.5);
    }

    private static double difference(BufferedImage a, BufferedImage b, double x0, double x1, double y0, double y1) {
        long sum = 0;
        int count = 0;
        for (int y = (int) (a.getHeight() * y0); y < a.getHeight() * y1; y += 4) {
            for (int x = (int) (a.getWidth() * x0); x < a.getWidth() * x1; x += 4) {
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

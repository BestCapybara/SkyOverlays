package dev.skyoverlays.forge;

import dev.skyoverlays.SkyConfig;
import dev.skyoverlays.SkyStyle;
import java.io.File;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.world.WorldProvider;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = "skyoverlays", name = "Sky Overlays", version = "1.5.0+1.8.9", clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]",
    guiFactory = "dev.skyoverlays.forge.ModListConfig")
public final class SkyOverlaysForge {
    static final Logger LOGGER = LogManager.getLogger("Sky Overlays");

    private static SkyConfig config;

    private final KeyBinding toggle = new KeyBinding("key.skyoverlays.toggle", 0, "key.categories.skyoverlays");
    private final KeyBinding next = new KeyBinding("key.skyoverlays.next", 0, "key.categories.skyoverlays");
    private final SkyHandler handler = new SkyHandler();
    /** Set by the command and handled on the next tick, because chat closes the current screen after running a command. */
    private boolean openMenu;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = SkyConfig.load(new File(event.getModConfigurationDirectory(), "skyoverlays.json").toPath());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(toggle);
        ClientRegistry.registerKeyBinding(next);
        ClientCommandHandler.instance.registerCommand(new OpenCommand());
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new PlayerPaint());
        MinecraftForge.EVENT_BUS.register(new HandPaint());
    }

    public static SkyConfig config() {
        return config;
    }

    static boolean active(WorldProvider provider) {
        if (!config.enabled || config.opacity <= 0.0F || !SkyRenderer.supported()) {
            return false;
        }
        switch (provider.getDimensionId()) {
            case -1: return config.nether;
            case 1: return config.end;
            default: return config.overworld;
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        while (toggle.isPressed()) {
            config.enabled = !config.enabled;
            config.save();
        }
        while (next.isPressed()) {
            SkyStyle[] styles = SkyStyle.values();
            config.style = styles[(config.style.ordinal() + 1) % styles.length];
            config.enabled = true;
            config.save();
        }
        if (openMenu) {
            openMenu = false;
            Minecraft.getMinecraft().displayGuiScreen(new SkyGui(null));
        }
    }

    /** Before each frame, so that changes and new worlds never show a frame of the wrong sky. */
    @SubscribeEvent
    public void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            handler.attach(Minecraft.getMinecraft().theWorld);
        }
    }

    /** Distant terrain fades to the fog color, so it has to match the sky behind it. Water, lava and blindness are left alone. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onFogColor(EntityViewRenderEvent.FogColors event) {
        Material material = event.block.getMaterial();
        if (!config.tintFog || material == Material.water || material == Material.lava || !active(event.entity.worldObj.provider)
            || event.entity instanceof EntityLivingBase && ((EntityLivingBase) event.entity).isPotionActive(Potion.blindness)) {
            return;
        }
        float[] tint = config.tintFog(event.red, event.green, event.blue);
        event.red = tint[0];
        event.green = tint[1];
        event.blue = tint[2];
    }

    private final class OpenCommand extends CommandBase {
        @Override
        public String getCommandName() {
            return "skyoverlay";
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/skyoverlay";
        }

        @Override
        public int getRequiredPermissionLevel() {
            return 0;
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) {
            openMenu = true;
        }
    }
}

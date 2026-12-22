package dev.skyoverlays;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SkyOverlays implements ClientModInitializer {
    public static final String ID = "skyoverlays";
    public static final Logger LOGGER = LoggerFactory.getLogger("Sky Overlays");

    private static SkyConfig config;
    /** Set by the command and handled on the next tick, because chat closes the current screen after running a command. */
    private static boolean openMenu;

    @Override
    public void onInitializeClient() {
        config = SkyConfig.load(FabricLoader.getInstance().getConfigDir().resolve("skyoverlays.json"));

        KeyMapping.Category category = KeyMapping.Category.register(id("main"));
        KeyMapping toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyoverlays.toggle", InputConstants.UNKNOWN.getValue(), category));
        KeyMapping next = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyoverlays.next", InputConstants.UNKNOWN.getValue(), category));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) ->
            dispatcher.register(ClientCommands.literal("skyoverlay").executes(command -> {
                openMenu = true;
                return 1;
            })));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.consumeClick()) {
                config.enabled = !config.enabled;
                config.save();
            }
            while (next.consumeClick()) {
                SkyStyle[] styles = SkyStyle.values();
                config.style = styles[(config.style.ordinal() + 1) % styles.length];
                config.enabled = true;
                config.save();
            }
            if (openMenu) {
                openMenu = false;
                client.gui.setScreen(new SkyScreen(null));
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> SkyRenderer.close());
    }

    public static SkyConfig config() {
        return config;
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    /** Whether the overlay is drawn for this kind of sky. NONE is the Nether, which has no sky of its own. */
    public static boolean active(DimensionType.Skybox skybox) {
        if (config == null || !config.enabled || config.opacity <= 0.0F || skybox == null) {
            return false;
        }
        return switch (skybox) {
            case OVERWORLD -> config.overworld;
            case NONE -> config.nether;
            case END -> config.end;
        };
    }

    public static boolean activeInLevel() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && active(level.dimensionType().skybox());
    }
}

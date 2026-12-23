package dev.skyoverlays;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Paints the player's own cape, armor and skin with a live picture of a sky. */
public final class PlayerPaint {
    /** Stands in for the cape of players who have none. */
    public static final ClientAsset.Texture PLAIN_CAPE = new ClientAsset.ResourceTexture(SkyOverlays.id("cape"), SkyOverlays.id("textures/cape.png"));

    private static final Identifier PICTURE = SkyOverlays.id("player");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
        .withLocation(SkyOverlays.id("pipeline/player"))
        .withVertexShader(SkyOverlays.id("player/paint"))
        .withFragmentShader(SkyOverlays.id("player/paint"))
        .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
        .withBindGroupLayout(BindGroupLayout.builder().withUniform("SkyPicture", UniformType.COMBINED_IMAGE_SAMPLER).build())
        .withCull(false)
        .withColorTargetState(ColorTargetState.DEFAULT)
        .build();

    private record Key(Identifier texture, LayeringTransform layering) {
    }

    /** Lends the picture to Minecraft's texture manager; the renderer keeps owning it. */
    private static final class Picture extends AbstractTexture {
        void show(TextureTarget image) {
            texture = image.getColorTexture();
            textureView = image.getColorTextureView();
        }

        @Override
        protected void releaseTextures() {
            texture = null;
            textureView = null;
        }
    }

    private static final Map<Key, RenderType> TYPES = new HashMap<>();
    private static @Nullable Picture picture;
    private static long drawn;
    /** The part being submitted right now, if it is painted. */
    private static SkyConfig.@Nullable Part part;
    private static int outline;
    private static @Nullable BodyMapping mapping;

    private PlayerPaint() {
    }

    public static boolean isOwn(Object state) {
        Minecraft client = Minecraft.getInstance();
        return state instanceof AvatarRenderState avatar && client.player != null && avatar.id == client.player.getId();
    }

    /** Runs while Minecraft collects what to draw, before any render pass is open. */
    public static void prepare(AvatarRenderState state) {
        SkyConfig config = SkyOverlays.config();
        if (!config.paintsPlayer() || !isOwn(state)) {
            return;
        }
        if (config.playerOutline && state.outlineColor == 0) {
            state.outlineColor = config.playerOutlineColor();
        }
        // The world and the inventory can both show the player in one frame.
        long now = System.nanoTime();
        if (picture != null && now - drawn < 1_000_000L) {
            return;
        }
        drawn = now;
        if (picture == null) {
            picture = new Picture();
            Minecraft.getInstance().getTextureManager().register(PICTURE, picture);
        }
        picture.show(SkyRenderer.playerPicture());
    }

    public static SkyConfig.@Nullable Part partOf(RenderLayer<?, ?> layer) {
        if (layer instanceof CapeLayer) {
            return SkyConfig.Part.CAPE;
        }
        if (layer instanceof WingsLayer) {
            // An elytra shows the cape's design, and takes the armor slot.
            return SkyOverlays.config().paintCape ? SkyConfig.Part.CAPE : SkyConfig.Part.ARMOR;
        }
        return layer instanceof HumanoidArmorLayer || layer instanceof CustomHeadLayer ? SkyConfig.Part.ARMOR : null;
    }

    /** Everything submitted until {@link #end} belongs to this part. */
    public static void begin(SkyConfig.@Nullable Part next, int outlineColor, PoseStack pose, boolean isHurt) {
        part = next != null && picture != null && SkyOverlays.config().paints(next) ? next : null;
        outline = outlineColor;
        mapping = part == null ? null : BodyMapping.from(pose, settings(isHurt));
    }

    public static void end() {
        part = null;
    }

    public static boolean painting() {
        return part != null;
    }

    public static @Nullable BodyMapping mapping() {
        return mapping;
    }

    public static int outline() {
        return outline;
    }

    /** The painted version of a render type, or null if it has no texture to paint over. */
    public static @Nullable RenderType painted(RenderType type) {
        RenderSetup.TextureBinding own = type.state.textures.get("Sampler0");
        if (own == null) {
            return null;
        }
        return TYPES.computeIfAbsent(new Key(own.location(), type.state.layeringTransform), key -> RenderType.create("skyoverlays_player",
            RenderSetup.builder(PIPELINE)
                .withTexture("Sampler0", key.texture)
                .withTexture("SkyPicture", PICTURE, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                .useLightmap()
                .useOverlay()
                .setLayeringTransform(key.layering)
                .affectsCrumbling()
                .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
                .createRenderSetup()));
    }

    /** 16 bits: five for the detail, seven for the size, then hurt, fixed to the screen, and glow. */
    private static int settings(boolean isHurt) {
        SkyConfig config = SkyOverlays.config();
        return Math.round(config.playerDetail * 31.0F) << 11 | Math.round(config.playerScale / 3.0F * 127.0F) << 4
            | (isHurt ? 4 : 0) | (config.playerPattern == SkyConfig.Pattern.SCREEN ? 2 : 0) | (config.playerGlow ? 1 : 0);
    }
}

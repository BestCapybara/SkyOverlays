package dev.skyoverlays.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyoverlays.PlayerPaint;
import dev.skyoverlays.SkyConfig;
import dev.skyoverlays.SkyOverlays;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    @Unique
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @Unique
    private boolean skyoverlays$own;
    @Unique
    private int skyoverlays$outline;

    @WrapMethod(method = SUBMIT)
    private void skyoverlays$submit(LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> original) {
        SkyConfig config = SkyOverlays.config();
        skyoverlays$own = config.paintsPlayer() && PlayerPaint.isOwn(state);
        if (!skyoverlays$own) {
            original.call(state, pose, collector, camera);
            return;
        }
        // Only the painted parts get the outline, unless Minecraft itself makes the player glow.
        int outline = state.outlineColor;
        skyoverlays$outline = outline;
        if (config.playerOutline && outline == config.playerOutlineColor()) {
            state.outlineColor = 0;
        }
        try {
            original.call(state, pose, collector, camera);
        } finally {
            state.outlineColor = outline;
            skyoverlays$own = false;
        }
    }

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"))
    private void skyoverlays$body(SubmitNodeCollector collector, Model<?> model, Object state, PoseStack pose, RenderType type, int light, int overlay,
                                  int tint, UvMapping uv, int outline, Operation<Void> original) {
        boolean paint = skyoverlays$own && !((EntityRenderState) state).isInvisible;
        if (paint) {
            PlayerPaint.begin(SkyConfig.Part.BODY, skyoverlays$outline, pose, ((LivingEntityRenderState) state).hasRedOverlay);
        }
        try {
            original.call(collector, model, state, pose, type, light, overlay, tint, uv, outline);
        } finally {
            PlayerPaint.end();
        }
    }

    @WrapOperation(method = SUBMIT, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"))
    private void skyoverlays$layer(RenderLayer<?, ?> layer, PoseStack pose, SubmitNodeCollector collector, int light, EntityRenderState state,
                                   float yRot, float xRot, Operation<Void> original) {
        if (skyoverlays$own) {
            PlayerPaint.begin(PlayerPaint.partOf(layer), skyoverlays$outline, pose, ((LivingEntityRenderState) state).hasRedOverlay);
        }
        try {
            original.call(layer, pose, collector, light, state, yRot, xRot);
        } finally {
            PlayerPaint.end();
        }
    }
}

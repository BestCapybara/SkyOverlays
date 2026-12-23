package dev.skyoverlays.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.skyoverlays.HandPaint;
import dev.skyoverlays.SkyOverlays;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow
    @Final
    private Projection hudProjection;

    @Shadow
    public abstract RenderTarget mainRenderTarget();

    /** Only reached when a hand is really drawn. */
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V"))
    private void skyoverlays$beforeHand(CallbackInfo ci) {
        HandPaint.begin(mainRenderTarget());
    }

    @Inject(method = "renderItemInHand", at = @At("TAIL"))
    private void skyoverlays$afterHand(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo ci) {
        HandPaint.finish(mainRenderTarget(), depth, hudProjection.getMatrix(new Matrix4f()));
    }

    @ModifyExpressionValue(
        method = "extractOptions",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getCloudStatus()Lnet/minecraft/client/CloudStatus;"))
    private CloudStatus skyoverlays$hideClouds(CloudStatus status) {
        return !SkyOverlays.config().clouds && SkyOverlays.activeInLevel() ? CloudStatus.OFF : status;
    }
}

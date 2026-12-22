package dev.skyoverlays.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.skyoverlays.SkyOverlays;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
    @Shadow
    @Final
    private RenderTarget renderTarget;

    @Unique
    private boolean skyoverlays$active;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void skyoverlays$prepare(GpuBufferSlice skyFog, SkyRenderState state, CallbackInfo ci) {
        skyoverlays$active = SkyOverlays.active(state.skybox);
        if (state.skybox == DimensionType.Skybox.NONE) {
            // Only reached through LevelRendererMixin; there is no vanilla sky to draw here.
            if (skyoverlays$active) {
                dev.skyoverlays.SkyRenderer.drawWorldInOwnPass(renderTarget);
            }
            ci.cancel();
        } else if (skyoverlays$active) {
            dev.skyoverlays.SkyRenderer.prepareWorld(renderTarget);
        }
    }

    // After the sky color and sunrise, before the sun, moon and stars.
    @Inject(method = "renderSunriseAndSunset", at = @At("RETURN"))
    private void skyoverlays$drawOverworld(CallbackInfo ci, @Local(argsOnly = true) RenderPass pass) {
        if (skyoverlays$active) {
            dev.skyoverlays.SkyRenderer.drawWorld(pass);
        }
    }

    @Inject(method = "renderEndSky", at = @At("RETURN"))
    private void skyoverlays$drawEnd(RenderPass pass, CallbackInfo ci) {
        if (skyoverlays$active) {
            dev.skyoverlays.SkyRenderer.drawWorld(pass);
        }
    }

    @Inject(method = {"renderSun", "renderMoon"}, at = @At("HEAD"), cancellable = true)
    private void skyoverlays$hideSunAndMoon(CallbackInfo ci) {
        if (skyoverlays$active && !SkyOverlays.config().sunAndMoon) {
            ci.cancel();
        }
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void skyoverlays$hideStars(CallbackInfo ci) {
        if (skyoverlays$active && !SkyOverlays.config().vanillaStars) {
            ci.cancel();
        }
    }

    // The black disc below the horizon would cut the overlay in half.
    @Inject(method = "renderDarkDisc", at = @At("HEAD"), cancellable = true)
    private void skyoverlays$hideDarkDisc(CallbackInfo ci) {
        if (skyoverlays$active) {
            ci.cancel();
        }
    }
}

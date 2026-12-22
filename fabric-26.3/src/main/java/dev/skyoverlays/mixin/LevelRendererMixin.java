package dev.skyoverlays.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.skyoverlays.SkyOverlays;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    /** Lets the Nether, which Minecraft gives no sky pass, through to SkyRenderer.render. */
    @ModifyExpressionValue(
        method = "addSkyPass",
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/level/SkyRenderState;skybox:Lnet/minecraft/world/level/dimension/DimensionType$Skybox;"))
    private DimensionType.Skybox skyoverlays$addPassInNether(DimensionType.Skybox skybox) {
        return skybox == DimensionType.Skybox.NONE && SkyOverlays.active(skybox) ? DimensionType.Skybox.OVERWORLD : skybox;
    }
}

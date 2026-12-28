package at.milka.rauchen.mixin;

import at.milka.rauchen.High;
import at.milka.rauchen.RauchenClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public class CameraMixin {
    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float rauchen$breathingFov(float fov, float partialTick) {
        return fov * High.fovScale(partialTick);
    }

    @Shadow
    private Entity entity;

    @Shadow
    protected void setRotation(float yRot, float xRot) {}

    /** Von vorne steht bei Emotes zu zweit der andere im Weg, und wer liegt, ist kaum zu sehen. */
    @Inject(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private void rauchen$sideView(float partialTick, CallbackInfo ci) {
        float down = RauchenClient.sideView();
        if (down > 0f) setRotation(entity.getViewYRot(partialTick) - 90f, down);
    }
}

package at.milka.rauchen.mixin;

import at.milka.rauchen.High;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public class CameraMixin {
    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float rauchen$breathingFov(float fov, float partialTick) {
        return fov * High.fovScale(partialTick);
    }
}

package at.milka.rauchen.mixin;

import at.milka.rauchen.HiddenSync;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Options;
import net.minecraft.server.level.ClientInformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Options.class)
public class OptionsMixin {
    @ModifyReturnValue(method = "buildPlayerInformation", at = @At("RETURN"))
    private ClientInformation rauchen$hiddenBit(ClientInformation info) {
        return HiddenSync.withBit(info);
    }
}

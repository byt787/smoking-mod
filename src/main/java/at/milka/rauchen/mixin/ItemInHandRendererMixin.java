package at.milka.rauchen.mixin;

import at.milka.rauchen.CigaretteRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zeichnet die Zigarette in der Ich-Perspektive zusätzlich zu den normalen Händen. */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    /** Das Item der Nebenhand macht Platz, solange die Rauchhand im Bild ist. */
    @ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float rauchen$lowerOffhand(float inverseArmHeight, @Local(argsOnly = true) InteractionHand hand, @Local(argsOnly = true, ordinal = 0) float partialTick) {
        return hand == InteractionHand.OFF_HAND ? inverseArmHeight + CigaretteRenderer.offhandLowering(partialTick) : inverseArmHeight;
    }

    @Inject(method = "submitHandsWithItems", at = @At("TAIL"))
    private void rauchen$cigarette(float partialTick, PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player, int light, CallbackInfo ci) {
        CigaretteRenderer.firstPerson((ItemInHandRenderer) (Object) this, partialTick, poseStack, collector, player, light);
    }
}

package com.apex.fabric.mixin;

import com.apex.fabric.ServerLogic;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FishingBobberEntity.class)
public abstract class FishingBobberEntityMixin {
    @Inject(method = "use", at = @At("RETURN"))
    private void apex$use(ItemStack usedItem, CallbackInfoReturnable<Integer> cir) {
        // vanilla returns 1 when a fish was reeled in
        if (cir.getReturnValue() != null && cir.getReturnValue() == 1) {
            PlayerEntity owner = ((FishingBobberEntity) (Object) this).getPlayerOwner();
            if (owner instanceof ServerPlayerEntity) {
                ServerLogic.onFish((ServerPlayerEntity) owner);
            }
        }
    }
}

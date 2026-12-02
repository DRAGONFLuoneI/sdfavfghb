package com.apex.fabric.mixin;

import com.apex.fabric.ServerLogic;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PersistentProjectileEntity.class)
public abstract class PersistentProjectileEntityMixin {
    @Inject(method = "onEntityHit", at = @At("HEAD"))
    private void apex$entityHit(EntityHitResult result, CallbackInfo ci) {
        PersistentProjectileEntity self = (PersistentProjectileEntity) (Object) this;
        Entity owner = self.getOwner();
        if (!self.world.isClient && owner instanceof ServerPlayerEntity && result.getEntity() instanceof LivingEntity) {
            ServerLogic.onArrow((ServerPlayerEntity) owner, true);
        }
    }

    @Inject(method = "onBlockHit", at = @At("HEAD"))
    private void apex$blockHit(BlockHitResult result, CallbackInfo ci) {
        PersistentProjectileEntity self = (PersistentProjectileEntity) (Object) this;
        Entity owner = self.getOwner();
        if (!self.world.isClient && owner instanceof ServerPlayerEntity) {
            ServerLogic.onArrow((ServerPlayerEntity) owner, false);
        }
    }
}

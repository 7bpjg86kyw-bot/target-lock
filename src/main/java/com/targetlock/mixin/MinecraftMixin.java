package com.targetlock.mixin;

import com.targetlock.TargetManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void targetlock$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (TargetManager.shouldOutline(entity)) cir.setReturnValue(true);
    }
}

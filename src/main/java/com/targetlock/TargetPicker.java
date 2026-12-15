package com.targetlock;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Finds the player under the crosshair. Never moves the camera. */
public final class TargetPicker {
    private static final double RANGE = 64.0;

    private TargetPicker() {}

    public static Player pick(Minecraft client) {
        if (client.player == null || client.level == null) return null;
        Vec3 eye = client.player.getEyePosition();
        Vec3 look = client.player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(RANGE));

        HitResult block = client.level.clip(new ClipContext(
                eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();

        AABB area = client.player.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(client.player, eye, end, area,
                e -> e instanceof Player && !e.isSpectator() && !e.isInvisible(),
                eye.distanceToSqr(end));
        return hit != null && hit.getEntity() instanceof Player p ? p : null;
    }
}

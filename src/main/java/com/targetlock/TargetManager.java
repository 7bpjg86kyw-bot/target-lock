package com.targetlock;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Keeps only the UUID, so no entity or world is ever held after it unloads. */
public final class TargetManager {
    private static UUID target;
    private static String name = "";

    private TargetManager() {}

    public static void toggle(Minecraft client, Player aimed, boolean notifyIfNone) {
        if (!TargetConfig.get().enabled) return;
        if (target != null && (aimed == null || aimed.getUUID().equals(target))) {
            reset();
            notify(client, "Закрепление снято");
        } else if (aimed != null) {
            target = aimed.getUUID();
            name = aimed.getGameProfile().getName();
            notify(client, "Цель: " + name);
        } else if (notifyIfNone) {
            notify(client, "Игрок не выбран");
        }
    }

    public static void tick(Minecraft client) {
        if (target == null) return;
        if (!TargetConfig.get().enabled || client.getConnection() == null
                || client.getConnection().getPlayerInfo(target) == null) {
            reset();
        }
    }

    public static void reset() {
        target = null;
        name = "";
    }

    public static boolean hasTarget() {
        return target != null;
    }

    public static String targetName() {
        return name;
    }

    /** The locked player, or null while it is outside the loaded area. */
    public static Player resolve(Minecraft client) {
        if (target == null || client.level == null) return null;
        return client.level.getPlayerByUUID(target);
    }

    public static boolean shouldOutline(Entity entity) {
        if (target == null || !(entity instanceof Player) || !target.equals(entity.getUUID())) return false;
        if (TargetConfig.get().throughWalls) return true;
        Minecraft client = Minecraft.getInstance();
        return client.player != null && client.player.hasLineOfSight(entity);
    }

    private static void notify(Minecraft client, String text) {
        if (client.player != null) client.player.displayClientMessage(Component.literal(text), true);
    }
}

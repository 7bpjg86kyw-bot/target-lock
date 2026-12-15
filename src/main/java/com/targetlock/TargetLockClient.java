package com.targetlock;

import com.mojang.blaze3d.platform.InputConstants;
import com.targetlock.gui.TargetLockScreen;
import com.targetlock.hud.TargetHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

public class TargetLockClient implements ClientModInitializer {
    public static KeyMapping lockKey;
    public static KeyMapping menuKey;

    @Override
    public void onInitializeClient() {
        TargetConfig.load();

        lockKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.targetlock.lock", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.targetlock"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.targetlock.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.targetlock"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            TargetManager.tick(client);
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new TargetLockScreen());
            }
            while (lockKey.consumeClick()) {
                if (client.screen == null) TargetManager.toggle(client, TargetPicker.pick(client), true);
            }
        });

        // Shift + left click: the click is consumed only when a player is under the crosshair.
        ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
            if (!TargetConfig.get().enabled || !Screen.hasShiftDown()) return false;
            Player aimed = TargetPicker.pick(client);
            if (aimed == null) return false;
            if (clickCount > 0) TargetManager.toggle(client, aimed, false);
            return true;
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> TargetManager.reset());
        WorldRenderEvents.LAST.register(context -> TargetHud.captureProjection(context.projectionMatrix()));
        HudRenderCallback.EVENT.register(TargetHud::render);
    }
}

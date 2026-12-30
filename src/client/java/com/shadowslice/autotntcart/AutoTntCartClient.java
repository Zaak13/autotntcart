package com.shadowslice.autotntcart;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

public class AutoTntCartClient implements ClientModInitializer {
    private static KeyBinding trigger;

    @Override
    public void onInitializeClient() {
        trigger = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.autotntcart.trigger", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C,
            KeyBinding.Category.create(Identifier.of("autotntcart", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (trigger.wasPressed()) {
                if (client.player == null) return;
                if (client.crosshairTarget instanceof BlockHitResult hit
                        && hit.getType() == HitResult.Type.BLOCK) {
                    ClientPlayNetworking.send(new TriggerPayload(hit.getBlockPos()));
                }
            }
        });
    }
}

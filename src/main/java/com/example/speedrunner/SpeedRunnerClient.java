package com.example.speedrunner;

import com.example.speedrunner.config.ModConfig;
import com.example.speedrunner.gui.ConfigScreen;
import com.example.speedrunner.gui.ScreenAccess;
import com.example.speedrunner.hud.MoneyHud;
import com.example.speedrunner.hud.TimerHud;
import com.example.speedrunner.money.MoneyTracker;
import com.example.speedrunner.timer.RunTimer;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * SpeedRunner is 100% client-side. It only draws on your own screen and reads what the server
 * already shows you. It sends nothing to servers and automates nothing.
 */
public class SpeedRunnerClient implements ClientModInitializer {
    public static final String MOD_ID = "speedrunner";

    private static KeyMapping startPauseKey;
    private static KeyMapping splitKey;
    private static KeyMapping resetKey;
    private static KeyMapping moneyKey;
    private static KeyMapping menuKey;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitializeClient() {
        ModConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(id("main"));
        startPauseKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.speedrunner.start_pause", InputConstants.Type.KEYSYM, InputConstants.KEY_F6, category));
        splitKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.speedrunner.split", InputConstants.Type.KEYSYM, InputConstants.KEY_F7, category));
        resetKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.speedrunner.reset", InputConstants.Type.KEYSYM, InputConstants.KEY_F8, category));
        moneyKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.speedrunner.money_toggle", InputConstants.Type.KEYSYM, InputConstants.KEY_F9, category));
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.speedrunner.open_menu", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, category));

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("timer"),
                (graphics, delta) -> TimerHud.render(graphics, false));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("money"),
                (graphics, delta) -> MoneyHud.render(graphics, false));

        ClientTickEvents.END_CLIENT_TICK.register(SpeedRunnerClient::onTick);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (ModConfig.get().autoStartOnJoin && RunTimer.state() == RunTimer.State.IDLE) {
                RunTimer.start();
            }
        });
    }

    private static void onTick(Minecraft mc) {
        while (menuKey.consumeClick()) {
            if (ScreenAccess.current() == null) {
                ScreenAccess.open(new ConfigScreen(null));
            }
        }
        while (startPauseKey.consumeClick()) {
            RunTimer.toggle();
        }
        while (splitKey.consumeClick()) {
            RunTimer.split();
        }
        while (resetKey.consumeClick()) {
            RunTimer.reset();
        }
        while (moneyKey.consumeClick()) {
            ModConfig cfg = ModConfig.get();
            cfg.moneyEnabled = !cfg.moneyEnabled;
            ModConfig.save();
        }
        MoneyTracker.tick(mc);
    }
}

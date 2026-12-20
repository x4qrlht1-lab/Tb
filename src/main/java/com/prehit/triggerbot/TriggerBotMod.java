package com.prehit.triggerbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.SwordItem;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

public class TriggerBotMod implements ClientModInitializer {
    private static boolean enabled = false;
    private static int prevSlot = -1;
    private static int lostTicks = 0;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("tb")
                .then(ClientCommandManager.literal("aç").executes(c -> setEnabled(c.getSource().getClient(), true)))
                .then(ClientCommandManager.literal("ac").executes(c -> setEnabled(c.getSource().getClient(), true)))
                .then(ClientCommandManager.literal("kapa").executes(c -> setEnabled(c.getSource().getClient(), false))));
        });
        ClientTickEvents.END_CLIENT_TICK.register(TriggerBotMod::tick);
    }

    private static int setEnabled(MinecraftClient mc, boolean value) {
        enabled = value;
        if (!value) restore(mc);
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("TriggerBot: " + (value ? "AÇIK" : "KAPALI")), true);
        }
        return 1;
    }

    private static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.interactionManager == null) {
            prevSlot = -1;
            return;
        }
        if (!enabled || mc.currentScreen != null || p.isSpectator()) {
            restore(mc);
            return;
        }

        Entity target = null;
        if (mc.crosshairTarget != null
                && mc.crosshairTarget.getType() == HitResult.Type.ENTITY
                && mc.crosshairTarget instanceof EntityHitResult hit) {
            Entity e = hit.getEntity();
            if (e instanceof LivingEntity le && le.isAlive() && !le.isSpectator() && e != p) {
                target = e;
            }
        }

        if (target == null) {
            // hedef kaybolduysa kısa bir süre sonra eski slota dön
            if (prevSlot != -1 && ++lostTicks > 4) restore(mc);
            return;
        }
        lostTicks = 0;

        boolean holdingSword = p.getMainHandStack().getItem() instanceof SwordItem;

        if (!holdingSword) {
            int sword = findSword(p);
            if (sword == -1) return;
            prevSlot = p.getInventory().selectedSlot;
            p.getInventory().selectedSlot = sword;
            return; // cooldown sonraki tickler boyunca beklenir
        }

        if (p.getAttackCooldownProgress(0.5f) >= 1.0f) {
            mc.interactionManager.attackEntity(p, target);
            p.swingHand(Hand.MAIN_HAND);
            restore(mc); // fişeği/eski itemi geri al
        }
    }

    private static int findSword(ClientPlayerEntity p) {
        int best = -1;
        float bestDmg = -1f;
        for (int i = 0; i < 9; i++) {
            if (p.getInventory().getStack(i).getItem() instanceof SwordItem s) {
                if (s.getAttackDamage() > bestDmg) {
                    bestDmg = s.getAttackDamage();
                    best = i;
                }
            }
        }
        return best;
    }

    private static void restore(MinecraftClient mc) {
        if (prevSlot != -1 && mc.player != null) {
            mc.player.getInventory().selectedSlot = prevSlot;
        }
        prevSlot = -1;
        lostTicks = 0;
    }
}

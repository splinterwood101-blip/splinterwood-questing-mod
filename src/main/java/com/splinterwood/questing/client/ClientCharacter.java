package com.splinterwood.questing.client;

import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

/** your own character, as the server last told it */
final class ClientCharacter {
    private static CharacterData data;
    /** a class was picked and the server hasn't answered yet */
    private static boolean waiting;
    static float stamina = 100, maxStamina = 100, shownStamina = 100;
    /** ticks left of the "not enough" flash, and of the +XP note */
    static int flash, xpNote;
    static int xpAmount;

    static CharacterData get() { return data == null ? new CharacterData() : data; }

    static void receive(CompoundTag tag) {
        CharacterData.CODEC.parse(NbtOps.INSTANCE, tag).ifSuccess(d -> {
            data = d;
            waiting = false;
            if (!d.chosen() && Minecraft.getInstance().screen instanceof CharacterScreen s) s.onClose();
        });
    }
    static void stamina(float value, float max) { stamina = value; maxStamina = max; }
    static void gained(int amount) {
        xpAmount = xpNote > 0 ? xpAmount + amount : amount;
        xpNote = 40;
    }

    static boolean enough(float normal) {
        float cost = Skills.cost(normal);
        if (stamina >= cost) return true;
        if (flash == 0) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.DISPENSER_FAIL, 1.2F, 0.4F));
        flash = 10;
        return false;
    }

    static void choose(int playerClass) {
        waiting = true;
        PacketDistributor.sendToServer(new Packets.Choose(playerClass));
    }

    static void forget() { data = null; waiting = false; flash = xpNote = 0; Skills.forget(); Roll.forget(); }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (flash > 0) flash--;
        if (xpNote > 0) xpNote--;
        if (mc.screen == null && mc.player.isAlive()) {
            if (data != null && !data.chosen() && !waiting) mc.setScreen(new ClassScreen());
            else {
                while (ClientSetup.CHARACTER_KEY.consumeClick()) if (get().chosen()) mc.setScreen(new CharacterScreen());
                while (ClientSetup.PURSE_KEY.consumeClick()) mc.setScreen(new PurseScreen());
                while (ClientSetup.PERKS_KEY.consumeClick()) if (get().chosen()) mc.setScreen(new PerkScreen());
            }
        }
    }

    private ClientCharacter() {}
}

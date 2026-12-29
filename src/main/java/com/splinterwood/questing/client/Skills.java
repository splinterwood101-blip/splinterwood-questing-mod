package com.splinterwood.questing.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.Perk;
import com.splinterwood.questing.character.Perks;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.EnumMap;
import java.util.Map;

/** the perks you use with a key: pressing them, and their icons in the corner with the time left */
final class Skills {
    static final Map<Perk, KeyMapping> KEYS = new EnumMap<>(Perk.class);
    static {
        key(Perk.DODGE_ROLL, InputConstants.KEY_LALT);
        key(Perk.WAR_CRY, InputConstants.KEY_G);
        key(Perk.RAGE, InputConstants.KEY_R);
        key(Perk.CHAMPIONS_CALL, InputConstants.KEY_H);
    }
    private static void key(Perk k, int key) { KEYS.put(k, new KeyMapping("key.splinterwood_questing." + k.getSerializedName(), key, "key.categories.splinterwood_questing")); }

    private static final Perk[] SHOWN = {Perk.WAR_CRY, Perk.RAGE, Perk.CHAMPIONS_CALL, Perk.SECOND_WIND, Perk.NOT_TODAY};
    private record Time(long active, long ready) {}
    private static final Map<Perk, Time> TIMES = new EnumMap<>(Perk.class);
    private static final Time NONE = new Time(0, 0);

    static void receive(Packets.SkillNow p) {
        Perk k = Perk.byId(p.perk());
        if (k != null) TIMES.put(k, new Time(MoveTime.ticks() + p.active(), MoveTime.ticks() + p.rest()));
    }
    static void forget() { TIMES.clear(); }
    static boolean raging() { return active(Perk.RAGE); }
    private static boolean active(Perk k) { return MoveTime.ticks() < TIMES.getOrDefault(k, NONE).active; }

    /** what a skill costs right now */
    static float cost(float normal) { return Perks.stamina(ClientCharacter.get(), raging(), normal); }

    static void tick(LocalPlayer p) {
        CharacterData c = ClientCharacter.get();
        KEYS.forEach((k, key) -> {
            boolean pressed = false;
            while (key.consumeClick()) pressed = true;
            if (!pressed || !c.has(k) || !p.isAlive() || p.isSpectator()) return;
            if (k == Perk.DODGE_ROLL) { FighterInput.roll(p, c.perk(k)); return; }
            if (MoveTime.ticks() < TIMES.getOrDefault(k, NONE).ready || k == Perk.WAR_CRY && !ClientCharacter.enough(20)) return;
            PacketDistributor.sendToServer(new Packets.UseSkill(k.ordinal()));
        });
    }

    static void render(GuiGraphics g) {
        CharacterData c = ClientCharacter.get();
        var font = Minecraft.getInstance().font;
        int x = g.guiWidth() - 23, y = g.guiHeight() - 23;
        for (Perk k : SHOWN) {
            if (!c.has(k)) continue;
            Time t = TIMES.getOrDefault(k, NONE);
            long now = MoveTime.ticks();
            boolean on = now < t.active, waiting = now < t.ready;
            g.fill(x, y, x + 20, y + 20, on ? 0xFFF3D08A : waiting ? 0xFF45484E : Ui.BRASS);
            g.fill(x + 1, y + 1, x + 19, y + 19, on ? 0xFF5E4523 : 0xD01E2024);
            g.renderItem(Ui.icon(k), x + 2, y + 2);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            if (on || waiting) {
                if (!on) g.fill(x + 1, y + 1, x + 19, y + 19, 0x90101214);
                String s = "" + ((on ? t.active : t.ready) - now + 19) / 20;
                g.drawString(font, s, x + (21 - font.width(s)) / 2, y + 7, on ? 0xFFF3D08A : Ui.TEXT, true);
            } else if (KEYS.containsKey(k) && !KEYS.get(k).isUnbound()) {
                String s = KEYS.get(k).getTranslatedKeyMessage().getString();
                if (font.width(s) < 14) g.drawString(font, s, x + 19 - font.width(s), y + 12, Ui.TEXT, true);
            }
            g.pose().popPose();
            y -= 22;
        }
    }

    /** the way you're walking, or straight back if you're standing still */
    static Vec3 rollWay(LocalPlayer p) {
        double f = p.input.forwardImpulse, l = p.input.leftImpulse, a = Math.toRadians(p.getYRot());
        if (Math.abs(f) + Math.abs(l) < 1e-3) f = -1;
        return new Vec3(-Math.sin(a) * f + Math.cos(a) * l, 0, Math.cos(a) * f + Math.sin(a) * l).normalize();
    }

    private Skills() {}
}

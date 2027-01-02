package com.splinterwood.questing.client;

import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

public final class ClientPackets {
    public static void play(Packets.Play p) {
        Moves move = Moves.byId(p.move());
        var level = Minecraft.getInstance().level;
        if (move != null && level != null && level.getEntity(p.entity()) instanceof AbstractClientPlayer player) FighterAnims.play(player, move);
    }
    public static void hit(Packets.Hit p) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(p.entity()) instanceof AbstractClientPlayer player) FighterAnims.pause(player, p.pause());
    }
    public static void jobs(Packets.OpenJobs p) { Minecraft.getInstance().setScreen(new JobsScreen(p.desk(), p.line())); }
    public static void member(Packets.OpenMember p) {
        var mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(p.entity()) instanceof com.splinterwood.questing.npc.GuildMember m) mc.setScreen(new MemberScreen(p, m));
    }
    public static void person(Packets.OpenPerson p) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof PersonScreen s && s.person.getId() == p.entity()) s.say(p.line());
        else if (mc.level != null && mc.level.getEntity(p.entity()) instanceof com.splinterwood.questing.npc.Person who) mc.setScreen(new PersonScreen(who, p.line()));
    }
    public static void character(Packets.Sync p) { ClientCharacter.receive(p.data()); }
    public static void stamina(Packets.StaminaNow p) { ClientCharacter.stamina(p.value(), p.max()); }
    public static void skill(Packets.SkillNow p) { Skills.receive(p); }
    public static void xp(Packets.XpGained p) { ClientCharacter.gained(p.amount()); }
    /** flashes the stamina bar if there isn't enough */
    public static boolean enoughStamina(float cost) { return ClientCharacter.enough(cost); }
    private ClientPackets() {}
}

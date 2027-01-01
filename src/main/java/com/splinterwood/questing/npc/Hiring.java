package com.splinterwood.questing.npc;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.StatEffects;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.money.Purse;
import com.splinterwood.questing.net.Packets;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** paying a guild member to come along, and what you can ask of them. One at a time for now. */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class Hiring {
    /** what a rookie asks, in copper (2 silver). Charisma and Haggler lower it. */
    private static final long PRICE = 2 * Currency.Coin.SILVER.worth();
    public enum Choice { HIRE, FOLLOW, WAIT, GO_HOME }

    public static long price(ServerPlayer p) { return Math.max(1, Math.round(PRICE * (1 - StatEffects.discount(CharacterData.of(p))))); }

    static void open(ServerPlayer p, GuildMember m, int line) {
        CharacterData.Companion with = CharacterData.of(p).companion;
        PacketDistributor.sendToPlayer(p, new Packets.OpenMember(m.getId(), (m.boss() == p ? m.job() : GuildMember.Job.GUILD).ordinal(), price(p),
                with == null || with.id().equals(m.getUUID()) ? "" : with.name(), line, BuiltInRegistries.ITEM.getId(m.weapon().getItem())));
    }

    public static void choose(ServerPlayer p, int entity, int choice) {
        if (choice < 0 || choice >= Choice.values().length || !(p.level().getEntity(entity) instanceof GuildMember m) || !m.isAlive() || !p.isAlive() || p.isSpectator() || m.distanceToSqr(p) > 8 * 8) return;
        Choice c = Choice.values()[choice];
        if (c == Choice.HIRE) {
            if (m.job() != GuildMember.Job.GUILD) return;
            Currency money = Currency.of(p.level());
            if (!Purse.pay(p, money, price(p))) { p.displayClientMessage(Component.translatable("message.splinterwood_questing.cant_afford"), true); return; }
            // whoever was with them sees they've been let go and heads home by themselves
            CharacterData.of(p).companion = new CharacterData.Companion(m.getUUID(), m.getName().getString());
            m.hired(p);
            p.level().playSound(null, p.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 1.7F);
            say(p, m, "hired");
        } else if (m.boss() == p) switch (c) {
            case FOLLOW -> { m.setJob(GuildMember.Job.FOLLOW); say(p, m, "follow"); }
            case WAIT -> { m.setJob(GuildMember.Job.WAIT); say(p, m, "wait"); }
            case GO_HOME -> { say(p, m, "home"); letGo(p, m); m.goHome(); }
            default -> {}
        }
    }

    private static void say(ServerPlayer p, GuildMember m, String what) {
        p.sendSystemMessage(Component.translatable("chat.type.text", m.getDisplayName(), Component.translatable("npc.splinterwood_questing.guild_member." + what)));
    }

    static boolean with(ServerPlayer p, GuildMember m) { return CharacterData.of(p).companion != null && CharacterData.of(p).companion.id().equals(m.getUUID()); }
    static void letGo(ServerPlayer p, GuildMember m) { if (with(p, m)) CharacterData.of(p).companion = null; }

    /** through a portal together */
    @SubscribeEvent
    public static void onTravel(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || CharacterData.of(p).companion == null) return;
        ServerLevel from = p.server.getLevel(e.getFrom());
        if (from == null || !(from.getEntity(CharacterData.of(p).companion.id()) instanceof GuildMember m) || m.job() != GuildMember.Job.FOLLOW) return;
        m.setPortalCooldown();
        m.changeDimension(new DimensionTransition(p.serverLevel(), p.position(), Vec3.ZERO, p.getYRot(), 0, DimensionTransition.DO_NOTHING));
    }

    private Hiring() {}
}

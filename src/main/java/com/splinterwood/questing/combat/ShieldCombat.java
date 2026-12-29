package com.splinterwood.questing.combat;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.Perks;
import com.splinterwood.questing.character.Stamina;
import com.splinterwood.questing.net.Packets;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** the short shield's rules, all on the server. The numbers to tune are at the top. */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class ShieldCombat {
    /** how much of a hit a normal block stops */
    public static final float BLOCKED = 0.6F;
    /** a hit this soon (in ticks) after raising the shield is parried */
    public static final int PARRY_WINDOW = 8;
    /** lower and raise the shield again faster than this and there's no parry (so it can't be spammed) */
    public static final int PARRY_REST = 20;
    public static final int PARRY_STUN = 40, BASH_STUN = 20;
    /** a bash can't cut off the one before it (its real limit is stamina) */
    public static final int BASH_REST = 12;
    public static final float BASH_DAMAGE = 4;
    /** the part of the bash animation (in ticks) where the shield is thrust out */
    private static final int BASH_FROM = 3, BASH_TO = 7;

    private static final class State {
        long raisedAt = -1000, bashAt = -1000;
        boolean canParry;
        final Set<Integer> bashed = new HashSet<>();
    }
    private static final Map<Player, State> STATES = new WeakHashMap<>();
    private static State state(Player p) { return STATES.computeIfAbsent(p, k -> new State()); }

    static void raised(Player p) {
        State s = state(p);
        long now = p.level().getGameTime();
        s.canParry = now - s.raisedAt >= PARRY_REST;
        s.raisedAt = now;
    }

    public static boolean blocking(Player p) { return p.isUsingItem() && p.getUseItem().getItem() instanceof ShortShieldItem; }

    @SubscribeEvent
    public static void onHit(LivingShieldBlockEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !blocking(p)) return;
        DamageSource source = e.getDamageSource();
        State s = state(p);
        if (s.canParry && p.level().getGameTime() - s.raisedAt <= PARRY_WINDOW && inFront(p, source)) {
            e.setBlocked(true);
            e.setBlockedDamage(e.getOriginalBlockedDamage());
            e.setShieldDamage(0);
            parry(p, source);
        } else if (e.getOriginalBlock()) {
            e.setBlockedDamage(e.getOriginalBlockedDamage() * Perks.blocks(p, BLOCKED));
            Perks.blocked(p, false);
            p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 1.1F);
        }
    }

    private static void parry(ServerPlayer p, DamageSource source) {
        ServerLevel level = p.serverLevel();
        Perks.blocked(p, true);
        Packets.show(p, Moves.SHIELD_PARRY);
        level.playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, 1.9F);
        Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(0.9)).subtract(0, 0.3, 0);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.35);
        if (source.isDirect() && source.getEntity() instanceof LivingEntity attacker) {
            stagger(p, attacker, PARRY_STUN);
            attacker.knockback(0.5, p.getX() - attacker.getX(), p.getZ() - attacker.getZ());
        }
    }

    /** the same check Minecraft's own shield makes: is the hit coming from where you're facing? */
    private static boolean inFront(Player p, DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null || source.is(DamageTypeTags.BYPASSES_SHIELD)) return false;
        Vec3 look = p.calculateViewVector(0, p.getYHeadRot());
        Vec3 way = from.vectorTo(p.position());
        return new Vec3(way.x, 0, way.z).normalize().dot(look) < 0;
    }

    static void stagger(ServerPlayer by, LivingEntity e, int ticks) {
        e.addEffect(new MobEffectInstance(SplinterwoodQuesting.STAGGERED, Perks.stagger(by, ticks), 0, false, true));
    }

    /** a staggered enemy's own hits do nothing */
    @SubscribeEvent
    public static void onAttack(LivingIncomingDamageEvent e) {
        if (e.getSource().isDirect() && e.getSource().getEntity() instanceof LivingEntity attacker
                && attacker != e.getEntity() && attacker.hasEffect(SplinterwoodQuesting.STAGGERED)) e.setCanceled(true);
    }

    public static void startBash(ServerPlayer p) {
        State s = state(p);
        long now = p.level().getGameTime();
        // a little slack, because the player's own clock can run slightly ahead of the server's
        if (!blocking(p) || now - s.bashAt < BASH_REST - 3 || !Stamina.use(p, Stamina.BASH)) return;
        s.bashAt = now;
        s.bashed.clear();
        Packets.show(p, Moves.SHIELD_BASH);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7F, 0.7F);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p);
        if (s == null) return;
        long t = p.level().getGameTime() - s.bashAt;
        if (t < BASH_FROM || t > BASH_TO) return;
        Vec3 look = p.calculateViewVector(0, p.getYRot());
        for (LivingEntity target : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(look.scale(1.8)).inflate(0.4, 0.2, 0.4))) {
            if (target == p || !target.isAlive() || target.isSpectator() || target.isAlliedTo(p) || s.bashed.contains(target.getId())) continue;
            Vec3 to = target.position().subtract(p.position());
            if (new Vec3(to.x, 0, to.z).normalize().dot(look) < 0.3 || !p.hasLineOfSight(target)) continue;
            s.bashed.add(target.getId());
            if (!target.hurt(p.damageSources().playerAttack(p), BASH_DAMAGE)) continue;
            target.knockback(1.1, -look.x, -look.z);
            stagger(p, target, BASH_STUN);
            p.level().playSound(null, target.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1, 0.8F);
            ItemStack shield = p.getUseItem();
            if (shield.getItem() instanceof ShortShieldItem) shield.hurtAndBreak(1, p, LivingEntity.getSlotForHand(p.getUsedItemHand()));
        }
    }

    private ShieldCombat() {}
}

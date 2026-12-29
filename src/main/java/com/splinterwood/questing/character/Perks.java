package com.splinterwood.questing.character;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.SwordCombat;
import com.splinterwood.questing.net.Packets;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** what the perks do, all on the server. Times are in ticks (20 a second). The numbers to tune are at the top and in Perk. */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class Perks {
    private static final int RIPOSTE_TIME = 60;
    private static final int BLOODLUST_HITS = 5, BLOODLUST_TIME = 120;
    private static final float NEARLY_DEAD = 0.3F, IN_DANGER = 0.3F;
    private static final int FIGHT_OVER = 100, WIND_TIME = 100;
    /** a roll can't be hit for this long; the roll itself takes 9 */
    private static final int UNTOUCHABLE = 7, ROLL_REST = 10;
    private static final int RAGE_TIME = 200, CALL_TIME = 400, SCARED_TIME = 100;
    private static final float RAGE_DAMAGE = 0.3F, RAGE_STAMINA = 0.5F, CALL_DAMAGE = 0.3F;
    private static final double CRY_RANGE = 8;
    private static final float CRY_STAMINA = 20;

    /** how long until it can be used again */
    private static int rest(Perk k) {
        return switch (k) {
            case SECOND_WIND -> 20 * 90;
            case NOT_TODAY -> 20 * 300;
            case WAR_CRY -> 20 * 30;
            case RAGE -> 20 * 90;
            case CHAMPIONS_CALL -> 20 * 120;
            default -> 0;
        };
    }

    /** kept by player id, so dying doesn't reset the waiting times */
    private static final class State {
        final Map<Perk, Long> ready = new EnumMap<>(Perk.class);
        long rage = -1, call = -1, riposte = -1, rolled = -1000, fight = -1, wind = -1, lastHit = -1000;
        boolean parried;
        int hits;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();
    private record Fear(ServerPlayer of, long until) {}
    private static final Map<Mob, Fear> SCARED = new WeakHashMap<>();

    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), k -> new State()); }
    private static long now(LivingEntity e) { return e.level().getGameTime(); }
    private static int value(ServerPlayer p, Perk k) { return CharacterData.of(p).perk(k); }

    // ---- taking them ----
    public static void take(ServerPlayer p, List<Integer> adding) {
        CharacterData d = CharacterData.of(p);
        if (!d.chosen() || adding.size() != Perk.values().length) return;
        var g = d.progress();
        Map<Perk, Integer> then = new EnumMap<>(Perk.class);
        then.putAll(g.taken);
        int cost = 0;
        for (Perk k : Perk.values()) {
            int n = adding.get(k.ordinal());
            if (n == 0) continue;
            if (n < 0 || n > k.ranks || k.tree.playerClass != d.current) return;
            then.merge(k, n, Integer::sum);
            cost += n * k.cost();
        }
        if (cost == 0 || cost > g.perks || !allowed(then)) return;
        g.taken.clear();
        g.taken.putAll(then);
        g.perks -= cost;
        Characters.refresh(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6F, 1.2F);
    }

    public static int spent(Map<Perk, Integer> taken, Perk.Tree tree) {
        return taken.entrySet().stream().filter(e -> e.getKey().tree == tree).mapToInt(e -> e.getValue() * e.getKey().cost()).sum();
    }

    /** is every perk within its ranks, and every row used only after enough points in the rows above it? */
    public static boolean allowed(Map<Perk, Integer> taken) {
        for (var e : taken.entrySet()) {
            Perk k = e.getKey();
            if (e.getValue() > k.ranks) return false;
            int above = taken.entrySet().stream().filter(o -> o.getKey().tree == k.tree && o.getKey().row < k.row).mapToInt(o -> o.getValue() * o.getKey().cost()).sum();
            if (e.getValue() > 0 && above < Perk.OPENS[k.row]) return false;
        }
        return true;
    }

    static void giveBack(ServerPlayer p) {
        var g = CharacterData.of(p).progress();
        g.taken.forEach((k, n) -> g.perks += n * k.cost());
        g.taken.clear();
        State s = STATES.remove(p.getUUID());
        if (s != null) for (Perk k : s.ready.keySet()) Packets.skill(p, k, 0, 0);
        Characters.refresh(p);
    }

    // ---- skills with a key ----
    public static void use(ServerPlayer p, Perk k) {
        if (k == null || !p.isAlive() || p.isSpectator() || value(p, k) == 0 && !CharacterData.of(p).has(k)) return;
        State s = state(p);
        long now = now(p);
        if (k == Perk.DODGE_ROLL) {
            if (now - s.rolled < ROLL_REST - 2 || !Stamina.use(p, value(p, k))) return;
            s.rolled = now;
            SwordCombat.cancel(p);
            Packets.showOthers(p, Moves.DODGE_ROLL);
            sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.4F, 0.6F);
            return;
        }
        if (now < s.ready.getOrDefault(k, 0L)) return;
        switch (k) {
            case WAR_CRY -> {
                if (!Stamina.use(p, CRY_STAMINA)) return;
                wait(p, k, 0);
                cry(p, value(p, k) * 2);
            }
            case RAGE -> {
                s.rage = now + RAGE_TIME;
                wait(p, k, RAGE_TIME);
                sound(p, SoundEvents.RAVAGER_ROAR, 0.7F, 1.3F);
                ring(p, 1.2, 24, ParticleTypes.FLAME);
            }
            case CHAMPIONS_CALL -> {
                s.call = now + CALL_TIME;
                wait(p, k, CALL_TIME);
                sound(p, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), 1.2F, 1);
                ring(p, 3, 60, GOLD);
            }
            default -> {}
        }
    }

    private static void wait(ServerPlayer p, Perk k, int active) {
        state(p).ready.put(k, now(p) + rest(k));
        Packets.skill(p, k, active, rest(k));
    }

    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1, 0.8F, 0.3F), 1.4F);

    private static void ring(ServerPlayer p, double radius, int count, ParticleOptions what) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            p.serverLevel().sendParticles(what, p.getX() + Math.cos(a) * radius, p.getY() + 0.15, p.getZ() + Math.sin(a) * radius, 1, 0, 0.05, 0, 0);
        }
    }

    private static void sound(LivingEntity at, SoundEvent s, float volume, float pitch) { at.level().playSound(null, at.blockPosition(), s, SoundSource.PLAYERS, volume, pitch); }

    private static void cry(ServerPlayer p, float toughest) {
        sound(p, SoundEvents.RAVAGER_ROAR, 1, 1.7F);
        ring(p, 2, 30, ParticleTypes.CLOUD);
        for (PathfinderMob m : p.level().getEntitiesOfClass(PathfinderMob.class, p.getBoundingBox().inflate(CRY_RANGE), m -> m instanceof Enemy && m.isAlive() && m.getMaxHealth() <= toughest)) {
            SCARED.put(m, new Fear(p, now(p) + SCARED_TIME));
            m.setTarget(null);
            p.serverLevel().sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getEyeY() + 0.4, m.getZ(), 2, 0.2, 0.1, 0.2, 0);
        }
    }

    // ---- things that happen elsewhere ----
    public static boolean raging(ServerPlayer p) { return now(p) < state(p).rage; }
    private static boolean calling(ServerPlayer p) { return now(p) < state(p).call; }

    /** what a skill really costs. Your own screen uses the same sum. */
    public static float stamina(CharacterData c, boolean raging, float cost) {
        return cost * (1 - c.perk(Perk.DEEP_BREATHS) / 100F) * (raging ? RAGE_STAMINA : 1);
    }

    /** how much of a hit a normal block stops, from 0 to 1 */
    public static float blocks(ServerPlayer p, float normal) { return Math.max(normal, value(p, Perk.STEADY_SHIELD) / 100F); }

    public static void blocked(ServerPlayer p, boolean parried) {
        State s = state(p);
        s.riposte = now(p) + RIPOSTE_TIME;
        s.parried = parried;
    }

    public static int stagger(ServerPlayer p, int ticks) { return Math.round(ticks * (1 + value(p, Perk.RINGING_BLOWS) / 100F)); }

    /** the last swing of a combo landed */
    public static void comboDone(ServerPlayer p) { if (value(p, Perk.FLOW) > 0) Stamina.give(p, value(p, Perk.FLOW)); }

    // ---- damage ----
    /** the gladiator's bonuses, for blows with the class's own weapons */
    private static float bonus(ServerPlayer p, LivingEntity target) {
        State s = state(p);
        long now = now(p);
        float more = raging(p) ? RAGE_DAMAGE : 0;
        if (now <= s.riposte && value(p, Perk.RIPOSTE) > 0) {
            more += value(p, Perk.RIPOSTE) / 100F * (s.parried ? 2 : 1);
            s.riposte = now; // this one blow only, but everything it hits
        }
        if (now - s.lastHit < BLOODLUST_TIME) more += value(p, Perk.BLOODLUST) / 100F * s.hits;
        if (target.hasEffect(SplinterwoodQuesting.STAGGERED)) more += value(p, Perk.NO_MERCY) / 100F;
        if (target.getHealth() < target.getMaxHealth() * NEARLY_DEAD) more += value(p, Perk.FINISHER) / 100F;
        return more;
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent e) {
        LivingEntity target = e.getEntity();
        DamageSource source = e.getSource();
        if (target instanceof ServerPlayer p) {
            // rolling out of the way: works on blows, arrows and blasts, not on falling or fire
            if (now(p) - state(p).rolled < UNTOUCHABLE && (source.getEntity() != null || source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION))
                    && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) { e.setCanceled(true); return; }
        } else {
            ServerPlayer leader = Allies.leader(target);
            if (leader != null) e.setAmount(e.getAmount() * (1 - value(leader, Perk.LOYAL_BAND) / 200F));
        }
        if (source.getEntity() instanceof ServerPlayer p) {
            CharacterData d = CharacterData.of(p);
            if (d.chosen() && StatEffects.weaponBlow(source) && StatEffects.weapon(p, source).is(d.current.weapons)) e.setAmount(e.getAmount() * (1 + bonus(p, target)));
        } else if (source.getEntity() instanceof LivingEntity ally) {
            ServerPlayer leader = Allies.leader(ally);
            if (leader != null) e.setAmount(e.getAmount() * (1 + value(leader, Perk.LOYAL_BAND) / 100F + (calling(leader) ? CALL_DAMAGE : 0)));
        }
    }

    @SubscribeEvent
    public static void afterDamage(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0) return;
        DamageSource source = e.getSource();
        if (source.getEntity() instanceof ServerPlayer p && p != e.getEntity()) {
            State s = state(p);
            long now = now(p);
            if (e.getEntity() instanceof Enemy) s.fight = now;
            if (now - s.lastHit >= BLOODLUST_TIME) s.hits = 0;
            if (now != s.lastHit) s.hits = Math.min(BLOODLUST_HITS, s.hits + 1); // one blow counts once, however many it hits
            s.lastHit = now;
        }
        if (e.getEntity() instanceof ServerPlayer p) {
            State s = state(p);
            long now = now(p);
            s.hits = 0;
            if (source.getEntity() instanceof Enemy) s.fight = now;
            if (p.getHealth() > 0 && p.getHealth() < p.getMaxHealth() * IN_DANGER && CharacterData.of(p).has(Perk.SECOND_WIND) && now >= s.ready.getOrDefault(Perk.SECOND_WIND, 0L)) {
                s.wind = now + WIND_TIME;
                wait(p, Perk.SECOND_WIND, WIND_TIME);
                Stamina.give(p, 10000);
                sound(p, SoundEvents.PLAYER_BREATH, 1, 0.8F);
            }
        }
    }

    // ---- life and death ----
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent e) {
        LivingEntity who = e.getEntity();
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return; // the void, and /kill
        if (who instanceof ServerPlayer p) {
            if (!CharacterData.of(p).has(Perk.NOT_TODAY) || now(p) < state(p).ready.getOrDefault(Perk.NOT_TODAY, 0L)) return;
            e.setCanceled(true);
            wait(p, Perk.NOT_TODAY, 0);
            p.setHealth(p.getMaxHealth() * 0.3F);
            p.clearFire();
            p.invulnerableTime = 40;
            sound(p, SoundEvents.TOTEM_USE, 0.7F, 0.9F);
            p.serverLevel().sendParticles(GOLD, p.getX(), p.getY() + 1, p.getZ(), 40, 0.5, 0.8, 0.5, 0);
            return;
        }
        ServerPlayer leader = Allies.leader(who);
        if (leader != null && calling(leader)) {
            e.setCanceled(true);
            who.setHealth(1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Enemy) || !(e.getSource().getEntity() instanceof ServerPlayer p) || value(p, Perk.LEAD_BY_EXAMPLE) == 0) return;
        for (LivingEntity ally : Allies.near(p)) heal(ally, value(p, Perk.LEAD_BY_EXAMPLE) * 2);
    }

    private static void heal(LivingEntity e, float amount) {
        if (e.getHealth() >= e.getMaxHealth()) return;
        e.heal(amount);
        if (e.level() instanceof net.minecraft.server.level.ServerLevel level) level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 1, 0.2, 0.1, 0.2, 0);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        long now = now(p);
        if (s.fight >= 0 && now - s.fight >= FIGHT_OVER) {
            s.fight = -1;
            if (value(p, Perk.BREATHER) > 0) heal(p, value(p, Perk.BREATHER) * 2);
        }
        if (now <= s.wind && s.wind - now < WIND_TIME && (s.wind - now) % 20 == 0) p.heal(value(p, Perk.SECOND_WIND) * 2 / (WIND_TIME / 20F));
        if (now < s.rage && now % 4 == 0) p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.9, p.getZ(), 1, 0.35, 0.5, 0.35, 0.01);
        if (now >= s.call) return;
        if (now % 5 == 0) ring(p, 2 + now % 20 * 0.1, 16, GOLD);
        if ((s.call - now) % 20 == 0) {
            p.heal(1);
            for (LivingEntity ally : Allies.near(p)) heal(ally, 2);
        }
    }

    // ---- fear ----
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        if (SCARED.isEmpty() || e.getServer().getTickCount() % 5 != 0) return;
        SCARED.entrySet().removeIf(s -> !s.getKey().isAlive() || now(s.getKey()) >= s.getValue().until);
        SCARED.forEach((m, fear) -> {
            if (!(m instanceof PathfinderMob walker) || !m.getNavigation().isDone()) return;
            flee(walker, fear.of.position());
        });
    }

    /** straight away from there, or whichever side gets it furthest */
    private static void flee(PathfinderMob m, Vec3 from) {
        Vec3 away = m.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        Path best = null;
        double furthest = m.position().distanceToSqr(from);
        for (float turn : new float[]{0, 0.8F, -0.8F, 1.6F, -1.6F}) {
            Vec3 to = m.position().add(away.yRot(turn).scale(9));
            Path path = m.getNavigation().createPath(to.x, to.y, to.z, 1);
            if (path == null || path.getEndNode() == null) continue;
            double d = path.getEndNode().asVec3().distanceToSqr(from);
            if (d > furthest) { furthest = d; best = path; }
            if (turn == 0 && d > 64) break; // the way is clear
        }
        if (best != null) m.getNavigation().moveTo(best, 1.4);
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() != null && e.getEntity() instanceof Mob m && SCARED.containsKey(m)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent e) { STATES.clear(); SCARED.clear(); }

    private Perks() {}
}

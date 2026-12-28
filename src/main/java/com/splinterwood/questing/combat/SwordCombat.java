package com.splinterwood.questing.combat;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.net.Packets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** weapon swings on the server: damage lands when the weapon gets there, on everything it passes through */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class SwordCombat {
    /** enemies caught in the swing besides the main target take this much of the damage (Sweeping Edge raises it) */
    public static final float OTHERS = 0.5F;
    /** no real swing follows another faster than this */
    private static final int FASTEST = 6;

    private record Swing(Moves move, long at, ItemStack sword) {}
    private static final Map<Player, Swing> SWINGS = new WeakHashMap<>();
    private static final Map<Player, Long> LAST = new WeakHashMap<>();

    /** the hit being dealt right now (the server does one thing at a time) */
    private static Player hitting;
    private static float share = 1;
    private static boolean landed;

    public static void start(ServerPlayer p, Moves move) {
        long now = p.level().getGameTime(), last = LAST.getOrDefault(p, -1000L);
        if (now >= last && now - last < FASTEST || p.isSpectator() || !right(p, move)) return;
        LAST.put(p, now);
        SWINGS.put(p, new Swing(move, now, p.getMainHandItem()));
        Packets.showOthers(p, move);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Swing s = SWINGS.get(p);
        if (s == null) return;
        long age = p.level().getGameTime() - s.at;
        if (age == s.move.hit - 2) p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5F, s.move.pause > 2 ? 0.85F : 1.2F);
        if (age >= 0 && age < s.move.hit - 1) return;
        SWINGS.remove(p);
        if (age >= 0 && p.isAlive() && p.getMainHandItem() == s.sword) hit(p, s.move);
    }

    private static void hit(ServerPlayer p, Moves move) {
        double reach = p.entityInteractionRange() + WeaponKind.of(p.getMainHandItem()).extraReach;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), end = eye.add(look.scale(reach));
        // the main target: what you're aiming at, or else the enemy closest to where you look
        Entity main = null;
        double best = Double.MAX_VALUE;
        List<Entity> near = p.level().getEntities(p, p.getBoundingBox().inflate(reach), e -> e.isPickable() && !e.isSpectator() && e.getRootVehicle() != p.getRootVehicle());
        near.removeIf(e -> !p.hasLineOfSight(e));
        for (Entity e : near) {
            AABB box = e.getBoundingBox().inflate(e.getPickRadius());
            double d = box.contains(eye) ? 0 : box.clip(eye, end).map(eye::distanceTo).orElse(Double.MAX_VALUE);
            if (d < best) { best = d; main = e; }
        }
        List<Entity> swept = new ArrayList<>();
        for (Entity e : near) if (e != main && inSwing(eye, look, e, reach, move.width) && fair(p, e, main)) swept.add(e);
        if (main == null && !swept.isEmpty()) {
            main = swept.getFirst();
            for (Entity e : swept) if (aim(eye, look, e) > aim(eye, look, main)) main = e;
            swept.remove(main);
        }
        if (main == null) return;

        hitting = p;
        landed = false;
        try {
            strike(p, main, 1);
            float others = OTHERS + (1 - OTHERS) * (float) p.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO);
            for (Entity e : swept) if (right(p, move)) strike(p, e, others);
        } finally {
            hitting = null;
            share = 1;
        }
        // the trident's hook throws them up in the air
        if (landed && move == Moves.TRIDENT_COMBO_3) for (Entity e : lifted(main, swept)) {
            e.setDeltaMovement(e.getDeltaMovement().add(0, 0.42, 0));
            e.hurtMarked = true;
        }
        if (landed) Packets.hit(p, move.pause);
    }

    /** is the player still holding the weapon this move belongs to? */
    private static boolean right(ServerPlayer p, Moves move) {
        WeaponKind k = WeaponKind.of(p.getMainHandItem());
        return k != null && k.combo.contains(move);
    }

    private static List<Entity> lifted(Entity main, List<Entity> swept) {
        List<Entity> all = new ArrayList<>(swept);
        all.add(main);
        all.removeIf(e -> !(e instanceof LivingEntity l) || l.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) > 0.5);
        return all;
    }

    private static void strike(ServerPlayer p, Entity target, float part) {
        share = part;
        p.attackStrengthTicker = 100;
        p.attack(target); // Minecraft's own attack: enchantments, criticals, knockback, durability
    }

    private static double aim(Vec3 eye, Vec3 look, Entity e) { return e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look); }

    /** is it in front of you, close enough, and inside the swing? */
    public static boolean inSwing(Vec3 eye, Vec3 look, Entity e, double reach, double width) {
        AABB b = e.getBoundingBox();
        Vec3 closest = new Vec3(Mth.clamp(eye.x, b.minX, b.maxX), Mth.clamp(eye.y, b.minY, b.maxY), Mth.clamp(eye.z, b.minZ, b.maxZ));
        return closest.distanceTo(eye) <= reach && aim(eye, look, e) >= width;
    }

    /** a swing never catches bystanders: only monsters, things attacking you, and more of what you aimed at */
    private static boolean fair(Player p, Entity e, Entity main) {
        if (!(e instanceof LivingEntity) || e.isAlliedTo(p)) return false;
        return e instanceof Enemy || e instanceof Mob m && m.getTarget() == p || main != null && !(main instanceof Player) && e.getType() == main.getType();
    }

    /** our swing already hits everything it should, so Minecraft's sweep stays out of it */
    @SubscribeEvent
    public static void onSweep(SweepAttackEvent e) { if (e.getEntity() == hitting) e.setSweeping(false); }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent e) {
        if (hitting != null && share != 1 && e.getSource().getDirectEntity() == hitting) e.setAmount(e.getAmount() * share);
    }

    @SubscribeEvent
    public static void onLanded(LivingDamageEvent.Post e) { if (hitting != null && e.getSource().getDirectEntity() == hitting) landed = true; }

    private SwordCombat() {}
}

package com.splinterwood.questing.npc;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;

/** someone with a name and a job at the guild, with their own shape and animations from Blockbench. Nothing but a creative player can hurt them. */
public abstract class Person extends PathfinderMob {
    /** one of their animations. Each person lists theirs in an enum; the first is what they do when nothing else is going on. */
    public interface Act {
        /** its name in Blockbench, with _ for spaces */
        String file();
        int ticks();
        int ordinal();
        /** shown with their smiling face, if they have one */
        default boolean happy() { return false; }
    }

    /** the act, plus 16 every time a new one starts so that the same one can play twice */
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(Person.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SEATED = SynchedEntityData.defineId(Person.class, EntityDataSerializers.BOOLEAN);
    private static final int AWAY = 600;
    private final Map<UUID, Integer> seen = new HashMap<>();
    private int left, showing;
    private Act then = acts()[0];
    private Seats.Seat seat;
    /** for drawing: this act and the one before it, with when they began */
    public Act act = acts()[0], before = acts()[0];
    public int began, beganBefore;

    protected Person(EntityType<? extends Person> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public abstract Act[] acts();
    /** "hilda": their name in the language file, and their model's */
    public abstract String key();
    /** what they do when somebody comes in; null for nothing */
    protected Act greeting() { return null; }
    protected abstract void talk(ServerPlayer p);
    /** whether they look for a chair to work in */
    public boolean sits() { return false; }

    public static AttributeSupplier.Builder attributes() { return createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.KNOCKBACK_RESISTANCE, 1); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACT, 0);
        b.define(SEATED, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, sits() ? 5 : 8, 0.2F));
        if (!sits()) goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        setInvulnerable(true); // only creative players can remove them
        if (!hasCustomName()) setCustomName(Component.translatable("npc.splinterwood_questing." + key()));
        Player p = level.getNearestPlayer(this, 8);
        if (p != null) {
            lookAt(p, 360, 0);
            yBodyRot = yHeadRot = getYRot();
        }
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    public void play(Act a) { play(a, acts()[0]); }

    public void play(Act a, Act next) {
        then = next;
        left = a.ticks();
        entityData.set(ACT, ((entityData.get(ACT) >> 4) + 1 & 0xFFFF) << 4 | a.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> what) {
        super.onSyncedDataUpdated(what);
        if (!ACT.equals(what)) return;
        before = act;
        beganBefore = began;
        act = act();
        began = tickCount;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (sits()) stayInChair();
        if (left > 0 && --left == 0) play(then);
        if (greeting() == null || tickCount % 10 != 0) return;
        for (Player p : level().players()) {
            if (p.isSpectator() || distanceToSqr(p) > 9 * 9 || !hasLineOfSight(p)) continue;
            Integer last = seen.put(p.getUUID(), tickCount);
            if ((last == null || tickCount - last > AWAY) && left == 0) { getLookControl().setLookAt(p); play(greeting()); }
        }
    }

    /** the chair they were put on, or the nearest one within two blocks */
    private void stayInChair() {
        if (seat != null && tickCount % 20 == 0 && Seats.at(level(), seat.pos()) == null) leaveChair();
        if (seat == null && tickCount % 20 == 1) {
            seat = BlockPos.betweenClosedStream(blockPosition().offset(-2, -1, -2), blockPosition().offset(2, 1, 2)).map(p -> Seats.at(level(), p)).filter(s -> s != null)
                    .min(Comparator.comparingDouble(s -> s.top().distanceToSqr(getX(), getY() + GuildMember.SITTING, getZ()))).orElse(null);
            if (seat == null && isSeated()) leaveChair();
        }
        if (seat == null) return;
        entityData.set(SEATED, true);
        noPhysics = true;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        setPos(seat.top().x, seat.top().y - GuildMember.SITTING, seat.top().z);
        setYRot(seat.yaw());
        yBodyRot = seat.yaw();
        fallDistance = 0;
    }

    private void leaveChair() {
        seat = null;
        entityData.set(SEATED, false);
        noPhysics = false;
        setNoGravity(false);
        setPos(getX(), getY() + GuildMember.SITTING + 0.1, getZ());
    }

    public boolean isSeated() { return entityData.get(SEATED); }
    @Override public void travel(Vec3 to) { if (isSeated()) calculateEntityAnimation(false); else super.travel(to); }
    @Override public boolean isInWall() { return !isSeated() && super.isInWall(); }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer p) {
            getLookControl().setLookAt(player);
            if (player.isSecondaryUseActive() && player.isCreative()) { // to look at their animations one by one
                showing = showing % (acts().length - 1) + 1;
                play(acts()[showing]);
                player.displayClientMessage(Component.literal(act().file().replace('_', ' ')), true);
            } else talk(p);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public Act act() { return acts()[Math.min(entityData.get(ACT) & 15, acts().length - 1)]; }

    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeLeashed() { return false; }
}

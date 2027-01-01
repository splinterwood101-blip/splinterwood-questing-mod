package com.splinterwood.questing.npc;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Hilda, at the guild's front desk: waves when you come in and talks when you click her. Jobs come later. */
public class Receptionist extends PathfinderMob {
    /** her animations, with the names they have in Blockbench */
    public enum Act {
        NONE("", 0), WAVE("waving", 30), TALK("talking_normal", 60), HAPPY("talking_happy", 60), HAND_OVER("handing_you_a_item", 20);
        public final String file;
        public final int ticks;
        Act(String file, int ticks) { this.file = file; this.ticks = ticks; }
    }

    /** the act, plus 8 every time a new one starts so that the same one can play twice */
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(Receptionist.class, EntityDataSerializers.INT);
    private static final int LINES = 4, AWAY = 600;
    private final Map<UUID, Integer> seen = new HashMap<>();
    private int left, showing;
    /** for drawing: this act and the one before it, with when they began */
    public Act act = Act.NONE, before = Act.NONE;
    public int began, beganBefore;

    public Receptionist(EntityType<? extends Receptionist> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() { return createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.KNOCKBACK_RESISTANCE, 1); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACT, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8, 0.2F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        setInvulnerable(true); // only creative players can remove her
        if (!hasCustomName()) setCustomName(Component.translatable("npc.splinterwood_questing.hilda"));
        Player p = level.getNearestPlayer(this, 8);
        if (p != null) {
            lookAt(p, 360, 0);
            yBodyRot = yHeadRot = getYRot();
        }
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    public void play(Act a) {
        left = a.ticks;
        entityData.set(ACT, ((entityData.get(ACT) >> 3) + 1 & 0xFFFF) << 3 | a.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> what) {
        super.onSyncedDataUpdated(what);
        if (!ACT.equals(what)) return;
        before = act;
        beganBefore = began;
        act = Act.values()[Math.min(entityData.get(ACT) & 7, Act.values().length - 1)];
        began = tickCount;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (left > 0 && --left == 0) play(Act.NONE);
        if (tickCount % 10 != 0) return;
        for (Player p : level().players()) {
            if (p.isSpectator() || distanceToSqr(p) > 9 * 9 || !hasLineOfSight(p)) continue;
            Integer last = seen.put(p.getUUID(), tickCount);
            if ((last == null || tickCount - last > AWAY) && left == 0) { getLookControl().setLookAt(p); play(Act.WAVE); }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (!level().isClientSide) {
            getLookControl().setLookAt(player);
            if (player.isSecondaryUseActive() && player.isCreative()) { // to look at her animations one by one
                showing = showing % (Act.values().length - 1) + 1;
                play(Act.values()[showing]);
                player.displayClientMessage(Component.literal(act().file.replace('_', ' ')), true);
            } else {
                int line = 1 + random.nextInt(LINES);
                play(line == LINES ? Act.HAPPY : Act.TALK);
                player.sendSystemMessage(Component.translatable("chat.type.text", getDisplayName(), Component.translatable("npc.splinterwood_questing.hilda." + line)));
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public Act act() { return Act.values()[entityData.get(ACT) & 7]; }

    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeLeashed() { return false; }
}

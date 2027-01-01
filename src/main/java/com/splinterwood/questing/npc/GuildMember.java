package com.splinterwood.questing.npc;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** someone who belongs to the guild: a random name and look, class armor, and a bag with their gear */
public class GuildMember extends PathfinderMob implements OwnableEntity {
    public enum Hair {
        BROWN(0x6A5432), RED(0xBA4201), BLACK(0x1E1D1D), BLONDE(0xD9B24C), PURPLE(0x6B2FA0);
        public final int color;
        Hair(int color) { this.color = color; }
    }
    /** GUILD: lives at the guild. FOLLOW and WAIT: hired. HOME: on the way back. */
    public enum Job { GUILD, FOLLOW, WAIT, HOME }
    public enum Doing { NOTHING, EATING, DRINKING }

    private static final EntityDataAccessor<Boolean> FEMALE = SynchedEntityData.defineId(GuildMember.class, EntityDataSerializers.BOOLEAN), SEATED = SynchedEntityData.defineId(GuildMember.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> HAIR = SynchedEntityData.defineId(GuildMember.class, EntityDataSerializers.BYTE), DOING = SynchedEntityData.defineId(GuildMember.class, EntityDataSerializers.BYTE);
    /** from the feet to the bottom of someone sitting down */
    private static final double SITTING = 0.59;
    private static final int HELMET = 0, WEAPON = 1, SHIELD = 2, LINES = 6;

    /** what they carry and use; the helmet and weapon come out for a fight */
    public final SimpleContainer bag = new SimpleContainer(9);
    Seats.Seat seat;
    private Vec3 stood;
    private Job job = Job.GUILD;
    private UUID boss;
    private GlobalPos home;
    private int hurtAt = -1000;
    private int next = 60, left;
    private ItemStack snack = ItemStack.EMPTY;
    /** how far the hand is up to the mouth, on the player's screen */
    private float up, upBefore;

    public GuildMember(EntityType<? extends GuildMember> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        for (EquipmentSlot s : EquipmentSlot.values()) setDropChance(s, 0); // stealing comes later
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 20);
    }

    /** opens doors, and walks around furniture instead of over it */
    @Override
    protected PathNavigation createNavigation(Level level) {
        GroundPathNavigation walk = new GroundPathNavigation(this, level) {
            @Override
            protected PathFinder createPathFinder(int most) {
                nodeEvaluator = new WalkNodeEvaluator() {
                    @Override
                    public PathType getPathType(PathfindingContext c, int x, int y, int z) {
                        PathType type = super.getPathType(c, x, y, z);
                        return type != PathType.BLOCKED && type != PathType.OPEN && Seats.furniture(c.getBlockState(new BlockPos(x, y - 1, z))) ? PathType.BLOCKED : type;
                    }
                };
                nodeEvaluator.setCanPassDoors(true);
                return new PathFinder(nodeEvaluator, most);
            }
        };
        walk.setCanOpenDoors(true);
        return walk;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(FEMALE, false).define(SEATED, false).define(HAIR, (byte) 0).define(DOING, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(3, new SitGoal(this));
        goalSelector.addGoal(3, new HiredGoals.Follow(this));
        goalSelector.addGoal(3, new HiredGoals.GoHome(this));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override public boolean canUse() { return job == Job.GUILD && super.canUse(); }
            @Override public boolean canContinueToUse() { return job == Job.GUILD && super.canContinueToUse(); }
        });
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 5, 0.03F));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, GuildMember.class, 5, 0.03F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        // they fight back against monsters and help each other, but forgive a player's stray hit
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class, GuildMember.class).setAlertOthers());
        targetSelector.addGoal(2, new HiredGoals.Help(this));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        entityData.set(FEMALE, random.nextBoolean());
        entityData.set(HAIR, (byte) random.nextInt(Hair.values().length));
        if (!hasCustomName()) {
            List<GuildMember> near = level.getEntitiesOfClass(GuildMember.class, getBoundingBox().inflate(64), m -> m != this);
            for (int i = 0; i < 20; i++) {
                String name = Names.random(random, isFemale());
                setCustomName(Component.literal(name));
                String first = name.split(" ")[0];
                if (near.stream().noneMatch(m -> m.hasCustomName() && m.getCustomName().getString().startsWith(first + " "))) break;
            }
        }
        // a fighter; other classes' gear comes with the classes
        setItemSlot(EquipmentSlot.CHEST, SplinterwoodQuesting.ROOKIE_CHESTPLATE.toStack());
        setItemSlot(EquipmentSlot.LEGS, SplinterwoodQuesting.ROOKIE_LEGGINGS.toStack());
        setItemSlot(EquipmentSlot.FEET, SplinterwoodQuesting.ROOKIE_BOOTS.toStack());
        bag.setItem(HELMET, SplinterwoodQuesting.ROOKIE_HELMET.toStack());
        Item weapon = List.of(Items.IRON_SWORD, SplinterwoodQuesting.IRON_SPEAR.get(), SplinterwoodQuesting.IRON_TRIDENT.get(), SplinterwoodQuesting.IRON_MACE.get()).get(random.nextInt(4));
        bag.setItem(WEAPON, new ItemStack(weapon));
        if (weapon == Items.IRON_SWORD || random.nextBoolean()) bag.setItem(SHIELD, SplinterwoodQuesting.SHORT_SHIELD.toStack());
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    // ---- sitting

    void sit() {
        stood = position();
        getNavigation().stop();
        entityData.set(SEATED, true);
        keepSeat();
        next = 20 + random.nextInt(80);
    }

    void stand() {
        seat = null;
        if (!isSeated()) return;
        entityData.set(SEATED, false);
        finishSnack();
        noPhysics = false;
        setNoGravity(false);
        if (stood != null) setPos(stood); else setPos(getX(), getY() + SITTING + 0.5, getZ());
        setDeltaMovement(Vec3.ZERO);
    }

    private void keepSeat() {
        noPhysics = true;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        setPos(seat.top().x, seat.top().y - SITTING, seat.top().z);
        setYRot(seat.yaw());
        yBodyRot = seat.yaw();
        fallDistance = 0;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSeated()) {
            if (seat == null || tickCount % 20 == 0 && Seats.at(level(), seat.pos()) == null) { stand(); return; }
            keepSeat();
            snack();
        }
        LivingEntity enemy = getTarget();
        if (enemy != null && (!enemy.isAlive() || enemy.isRemoved() || distanceToSqr(enemy) > 24 * 24)) setTarget(null); // it's over, put the weapons away
        boolean busy = getTarget() != null;
        if (job == Job.GUILD) fightReady(busy);
        else hiredStep(busy);
    }

    // ---- hired

    public Job job() { return job; }
    /** the player they work for, if they're in the game */
    public ServerPlayer boss() { return boss != null && level() instanceof ServerLevel s ? s.getServer().getPlayerList().getPlayer(boss) : null; }
    /** what makes them one of your allies: they feel Champion's Call, the perks for pets, and so on */
    @Override public UUID getOwnerUUID() { return boss; }
    public ItemStack weapon() { return bag.getItem(WEAPON).isEmpty() ? getMainHandItem() : bag.getItem(WEAPON); }
    void setJob(Job to) { job = to; }

    void hired(ServerPlayer p) {
        home = GlobalPos.of(level().dimension(), BlockPos.containing(isSeated() && stood != null ? stood : position()));
        stand();
        finishSnack();
        getNavigation().stop();
        boss = p.getUUID();
        job = Job.FOLLOW;
    }

    void goHome() {
        setTarget(null);
        boss = null;
        job = home == null ? Job.GUILD : Job.HOME;
    }

    private void hiredStep(boolean busy) {
        ServerPlayer p = boss();
        if (p != null && tickCount % 20 == 0 && !Hiring.with(p, this)) { goHome(); return; } // someone else took their place
        if (busy) hurtAt = Math.max(hurtAt, tickCount - 60);
        else if (getHealth() < getMaxHealth() && doing() == Doing.NOTHING && tickCount - hurtAt > 100 && job != Job.HOME) { // sit-down meals aren't the only ones
            fightReady(false);
            have(false);
        }
        if (!busy && doing() != Doing.NOTHING) chew();
        else fightReady(job != Job.HOME || busy);
        if (job == Job.FOLLOW && p != null && p.isAlive() && !p.isSpectator() && p.level() == level() && distanceToSqr(p) > 22 * 22) catchUp(p);
    }

    /** too far behind: appear next to you, the way wolves do */
    private void catchUp(ServerPlayer p) {
        for (int i = 0; i < 12; i++) {
            BlockPos at = p.blockPosition().offset(random.nextIntBetweenInclusive(-3, 3), random.nextIntBetweenInclusive(-1, 1), random.nextIntBetweenInclusive(-3, 3));
            if (at.distManhattan(p.blockPosition()) < 2 || WalkNodeEvaluator.getPathTypeStatic(this, at) != PathType.WALKABLE || !level().noCollision(this, getBoundingBox().move(Vec3.atBottomCenterOf(at).subtract(position())))) continue;
            setTarget(null);
            getNavigation().stop();
            moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, getYRot(), getXRot());
            return;
        }
    }

    boolean nearHome() { return home.dimension() == level().dimension() && home.pos().closerToCenterThan(position(), 3); }
    void walkHome() { if (home.dimension() == level().dimension()) getNavigation().moveTo(home.pos().getX() + 0.5, home.pos().getY(), home.pos().getZ() + 0.5, 1); }
    void atHome() { job = Job.GUILD; home = null; }

    void arriveHome() {
        ServerLevel there = level() instanceof ServerLevel s ? s.getServer().getLevel(home.dimension()) : null;
        Vec3 at = Vec3.atBottomCenterOf(home.pos());
        atHome();
        if (there == null) return;
        ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        getNavigation().stop();
        there.getChunkAt(BlockPos.containing(at));
        if (there == level()) moveTo(at.x, at.y, at.z, getYRot(), 0);
        else changeDimension(new DimensionTransition(there, at, Vec3.ZERO, getYRot(), 0, DimensionTransition.DO_NOTHING));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (boss != null && source.getEntity() != null && boss.equals(source.getEntity().getUUID())) return false; // you can't hit your own friend
        boolean hit = super.hurt(source, amount);
        if (hit) hurtAt = tickCount;
        return hit;
    }

    @Override public boolean isAlliedTo(Entity e) { return boss != null && boss.equals(e.getUUID()) || super.isAlliedTo(e); }

    @Override
    public void die(DamageSource source) {
        ServerPlayer p = boss();
        super.die(source);
        if (p == null || !isDeadOrDying()) return;
        p.sendSystemMessage(getCombatTracker().getDeathMessage());
        p.sendSystemMessage(Component.translatable("message.splinterwood_questing.friend_died", getName()));
        Hiring.letGo(p, this);
    }

    /** helmet on and weapon out, or put away again */
    private void fightReady(boolean fight) {
        if (fight == !bag.getItem(WEAPON).isEmpty()) {
            if (fight) finishSnack();
            swap(HELMET, EquipmentSlot.HEAD);
            swap(WEAPON, EquipmentSlot.MAINHAND);
            swap(SHIELD, EquipmentSlot.OFFHAND);
        }
    }

    private void swap(int at, EquipmentSlot slot) {
        ItemStack worn = getItemBySlot(slot);
        setItemSlot(slot, bag.getItem(at));
        bag.setItem(at, worn);
    }

    // ---- eating and drinking

    private void snack() {
        if (doing() == Doing.NOTHING) {
            if (--next > 0) return;
            have(random.nextBoolean());
        } else chew();
    }

    private void chew() {
        if (--left <= 0) {
            if (doing() == Doing.EATING) heal(8);
            finishSnack();
        } else if (left % 8 == 0 && left < 45) {
            boolean drink = doing() == Doing.DRINKING;
            playSound(drink ? SoundEvents.GENERIC_DRINK : SoundEvents.GENERIC_EAT, 0.25F, 0.9F + random.nextFloat() * 0.2F);
            if (!drink && level() instanceof ServerLevel level) {
                Vec3 mouth = getEyePosition().add(getViewVector(1).scale(0.35)).add(0, -0.2, 0);
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, snack), mouth.x, mouth.y, mouth.z, 3, 0.05, 0.05, 0.05, 0.03);
            }
        }
    }

    public void have(boolean drink) {
        snack = drink ? drink() : new ItemStack(List.of(Items.BREAD, Items.COOKED_BEEF, Items.COOKED_CHICKEN, Items.BAKED_POTATO, Items.PUMPKIN_PIE).get(random.nextInt(5)));
        setItemSlot(EquipmentSlot.MAINHAND, snack);
        entityData.set(DOING, (byte) (drink ? Doing.DRINKING : Doing.EATING).ordinal());
        left = 50 + random.nextInt(30);
    }

    private void finishSnack() {
        if (doing() == Doing.NOTHING) return;
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        snack = ItemStack.EMPTY;
        entityData.set(DOING, (byte) 0);
        next = 80 + random.nextInt(200);
    }

    /** the brewery mod's beer when it's there */
    private ItemStack drink() {
        for (int i = 0; i < 6; i++) {
            String kind = List.of("wheat", "hops", "barley", "oat", "haley").get(random.nextInt(5));
            Item beer = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("brewery", "beer_" + kind));
            if (beer != Items.AIR) return new ItemStack(beer);
        }
        return new ItemStack(Items.HONEY_BOTTLE);
    }

    // ---- talking

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() || getTarget() != null) return super.mobInteract(player, hand);
        if (!level().isClientSide) {
            getLookControl().setLookAt(player);
            if (job != Job.HOME && (boss == null || boss() == player)) Hiring.open((ServerPlayer) player, this, 1 + random.nextInt(LINES));
            else player.sendSystemMessage(Component.translatable("chat.type.text", getDisplayName(), Component.translatable("npc.splinterwood_questing.guild_member.busy")));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public boolean isFemale() { return entityData.get(FEMALE); }
    public boolean isSeated() { return entityData.get(SEATED); }
    public Hair hair() { return Hair.values()[Math.floorMod(entityData.get(HAIR), Hair.values().length)]; }
    public Doing doing() { return Doing.values()[entityData.get(DOING)]; }
    public float handUp(float partial) { return Mth.lerp(partial, upBefore, up); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        upBefore = up;
        up = Mth.approach(up, doing() == Doing.NOTHING ? 0 : 1, 0.15F);
    }

    @Override
    public void travel(Vec3 to) {
        if (!isSeated()) super.travel(to);
        else calculateEntityAnimation(false); // or the arms stay stuck in the middle of a step, and shake
    }
    @Override public boolean isPushable() { return !isSeated() && super.isPushable(); }
    @Override protected void pushEntities() { if (!isSeated()) super.pushEntities(); }
    @Override public boolean isInWall() { return !isSeated() && super.isInWall(); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeLeashed() { return false; }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (isSeated()) {
                    yBodyRot = getYRot();
                    yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, 70);
                } else super.clientTick();
            }
        };
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Female", isFemale());
        tag.putString("Hair", hair().name());
        tag.put("Bag", ContainerHelper.saveAllItems(new CompoundTag(), bag.getItems(), registryAccess()));
        tag.putString("Job", job.name());
        if (boss != null) tag.putUUID("Boss", boss);
        if (home != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, home).ifSuccess(t -> tag.put("Home", t));
        if (isSeated() && seat != null) {
            tag.put("Seat", NbtUtils.writeBlockPos(seat.pos()));
            if (stood != null) { tag.putDouble("StoodX", stood.x); tag.putDouble("StoodY", stood.y); tag.putDouble("StoodZ", stood.z); }
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FEMALE, tag.getBoolean("Female"));
        for (Hair h : Hair.values()) if (h.name().equals(tag.getString("Hair"))) entityData.set(HAIR, (byte) h.ordinal());
        for (Job j : Job.values()) if (j.name().equals(tag.getString("Job"))) job = j;
        boss = tag.hasUUID("Boss") ? tag.getUUID("Boss") : null;
        home = tag.contains("Home") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Home")).result().orElse(null) : null;
        if (job == Job.HOME && home == null) job = Job.GUILD;
        bag.clearContent();
        ContainerHelper.loadAllItems(tag.getCompound("Bag"), bag.getItems(), registryAccess());
        if (isNoGravity() && !tag.contains("Seat")) setNoGravity(false);
        // find the chair again on the first tick, when the world is there
        NbtUtils.readBlockPos(tag, "Seat").ifPresent(p -> {
            waiting = p;
            if (tag.contains("StoodX")) stood = new Vec3(tag.getDouble("StoodX"), tag.getDouble("StoodY"), tag.getDouble("StoodZ"));
        });
        // a snack in hand isn't part of their gear
        if (!bag.getItem(WEAPON).isEmpty()) setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    private BlockPos waiting;

    @Override
    public void aiStep() {
        if (waiting != null && !level().isClientSide) {
            // the guild hall may have been copied somewhere else: only sit if the chair is really right here
            if (waiting.distToCenterSqr(position()) < 4) seat = Seats.at(level(), waiting);
            else if (Seats.at(level(), blockPosition()) != null) { seat = Seats.at(level(), blockPosition()); stood = null; }
            waiting = null;
            if (seat != null) { entityData.set(SEATED, true); keepSeat(); }
            else { setNoGravity(false); if (stood != null && stood.distanceToSqr(position()) < 9) setPos(stood); }
        }
        super.aiStep();
    }
}

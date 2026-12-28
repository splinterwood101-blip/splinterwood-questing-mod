package com.splinterwood.questing.combat;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** a trident in the air, or stuck where it landed. It waits there until someone picks it up. */
public class ThrownWeapon extends AbstractArrow {
    private static final EntityDataAccessor<ItemStack> SHOWN = SynchedEntityData.defineId(ThrownWeapon.class, EntityDataSerializers.ITEM_STACK);
    /** a throw hits this much harder than a stab */
    private static final float BONUS = 2;
    private boolean hit;

    public ThrownWeapon(EntityType<? extends ThrownWeapon> type, Level level) { super(type, level); }
    public ThrownWeapon(Level level, LivingEntity owner, ItemStack stack) {
        super(SplinterwoodQuesting.THROWN_TRIDENT.get(), owner, level, stack.copyWithCount(1), null);
        entityData.set(SHOWN, stack.copyWithCount(1));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHOWN, ItemStack.EMPTY);
    }

    public ItemStack shown() { return entityData.get(SHOWN); }
    /** stuck in the ground (as opposed to flying or falling) */
    public boolean stuck() { return inGround; }
    @Override public ItemStack getWeaponItem() { return getPickupItemStackOrigin(); }
    @Override protected ItemStack getDefaultPickupItem() { return new ItemStack(SplinterwoodQuesting.IRON_TRIDENT.get()); }

    @Override
    protected EntityHitResult findHitEntity(Vec3 from, Vec3 to) { return hit ? null : super.findHitEntity(from, to); }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity(), owner = getOwner();
        ItemStack weapon = getWeaponItem();
        DamageSource source = damageSources().trident(this, owner == null ? this : owner);
        double[] damage = {1 + BONUS};
        weapon.forEachModifier(EquipmentSlot.MAINHAND, (a, m) -> { if (a.is(Attributes.ATTACK_DAMAGE)) damage[0] += m.amount(); });
        float amount = (float) damage[0];
        if (level() instanceof ServerLevel level) amount = EnchantmentHelper.modifyDamage(level, weapon, target, source, amount);
        hit = true;
        if (target.hurt(source, amount)) {
            if (target.getType() == EntityType.ENDERMAN) return;
            if (level() instanceof ServerLevel level) EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, weapon);
            if (target instanceof LivingEntity living) {
                doKnockback(living, source);
                doPostHurtEffects(living);
            }
        }
        deflect(ProjectileDeflection.REVERSE, target, owner, false);
        setDeltaMovement(getDeltaMovement().multiply(0.02, 0.2, 0.02));
        playSound(SoundEvents.TRIDENT_HIT, 1, 1);
    }

    @Override protected SoundEvent getDefaultHitGroundSoundEvent() { return SoundEvents.TRIDENT_HIT_GROUND; }
    /** arrows vanish after a minute; a weapon doesn't */
    @Override protected void tickDespawn() { if (pickup != Pickup.ALLOWED) super.tickDespawn(); }
    @Override protected float getWaterInertia() { return 0.99F; }
    @Override public boolean shouldRender(double x, double y, double z) { return true; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("AlreadyHit", hit);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        hit = tag.getBoolean("AlreadyHit");
        entityData.set(SHOWN, getPickupItemStackOrigin().copy());
    }
}

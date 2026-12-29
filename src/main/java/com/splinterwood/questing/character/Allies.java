package com.splinterwood.questing.character;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;

import java.util.List;

/** who fights at your side: every pet you've tamed. Mercenaries and friends will be added here too. */
public final class Allies {
    /** how far away you still inspire them (blocks) */
    public static final double RANGE = 16;

    /** the player this one fights for, if they're near enough to matter */
    public static ServerPlayer leader(LivingEntity e) {
        return e instanceof OwnableEntity o && o.getOwner() instanceof ServerPlayer p && p != e && p.isAlive() && p.level() == e.level() && p.distanceToSqr(e) < RANGE * RANGE ? p : null;
    }

    public static List<LivingEntity> near(ServerPlayer p) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RANGE), e -> e.isAlive() && leader(e) == p);
    }

    private Allies() {}
}

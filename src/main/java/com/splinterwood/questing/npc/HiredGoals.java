package com.splinterwood.questing.npc;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/** what someone you've hired does */
final class HiredGoals {
    /** stays close to you */
    static final class Follow extends Goal {
        private final GuildMember who;
        private int again;
        Follow(GuildMember who) { this.who = who; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        private boolean ready(double far) {
            ServerPlayer p = who.boss();
            return who.job() == GuildMember.Job.FOLLOW && p != null && p.level() == who.level() && !p.isSpectator() && who.getTarget() == null && who.doing() == GuildMember.Doing.NOTHING && who.distanceToSqr(p) > far * far;
        }
        @Override public boolean canUse() { return ready(5); }
        @Override public boolean canContinueToUse() { return ready(2.8); }
        @Override public void start() { again = 0; }
        @Override public void stop() { who.getNavigation().stop(); }
        @Override
        public void tick() {
            ServerPlayer p = who.boss();
            if (p == null || p.level() != who.level()) return; // just left the game or went through a portal
            who.getLookControl().setLookAt(p, 10, who.getMaxHeadXRot());
            if (--again > 0) return;
            again = adjustedTickDelay(8);
            who.getNavigation().moveTo(p, who.distanceToSqr(p) > 8 * 8 ? 1.3 : 1);
        }
    }

    /** walks back to where you hired them; if it's a long way, the rest happens while nobody is looking */
    static final class GoHome extends Goal {
        private static final int WALK = 160;
        private final GuildMember who;
        private int walked;
        GoHome(GuildMember who) { this.who = who; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return who.job() == GuildMember.Job.HOME && who.getTarget() == null; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { walked = 0; }
        @Override public void stop() { who.getNavigation().stop(); }
        @Override
        public void tick() {
            if (who.job() != GuildMember.Job.HOME) return; // just got there
            if (who.nearHome()) { who.atHome(); return; }
            if (walked++ % 20 == 0) who.walkHome();
            if (walked > WALK || walked > 10 && who.getNavigation().isDone()) who.arriveHome();
        }
    }

    /** fights whatever you fight, and whatever fights you. Leaves creepers alone. */
    static final class Help extends TargetGoal {
        private static final int RECENT = 100;
        private final GuildMember who;
        private LivingEntity enemy;
        Help(GuildMember who) { super(who, false); this.who = who; setFlags(EnumSet.of(Flag.TARGET)); }

        @Override
        public boolean canUse() {
            ServerPlayer p = who.boss();
            if (p == null || p.level() != who.level() || who.job() != GuildMember.Job.FOLLOW && who.job() != GuildMember.Job.WAIT || who.distanceToSqr(p) > 20 * 20) return false;
            enemy = null;
            if (p.tickCount - p.getLastHurtByMobTimestamp() < RECENT && fair(p.getLastHurtByMob())) enemy = p.getLastHurtByMob();
            else if (p.tickCount - p.getLastHurtMobTimestamp() < RECENT && fair(p.getLastHurtMob())) enemy = p.getLastHurtMob();
            else if (who.tickCount % 10 < 2) for (Mob m : who.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12, 5, 12), m -> (m.getTarget() == p || m.getTarget() == who) && fair(m)))
                if (enemy == null || who.distanceToSqr(m) < who.distanceToSqr(enemy)) enemy = m;
            return enemy != null;
        }

        private boolean fair(LivingEntity e) {
            return e != null && e.isAlive() && e != who && !(e instanceof Player) && !(e instanceof GuildMember) && !(e instanceof Receptionist) && !(e instanceof Creeper)
                    && !(e instanceof OwnableEntity o && o.getOwnerUUID() != null && o.getOwnerUUID().equals(who.getOwnerUUID())) && who.distanceToSqr(e) < 20 * 20 && who.canAttack(e);
        }

        @Override public void start() { who.setTarget(enemy); super.start(); }
    }

    private HiredGoals() {}
}

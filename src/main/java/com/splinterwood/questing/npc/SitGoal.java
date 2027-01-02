package com.splinterwood.questing.npc;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** walk to a free chair and stay there */
final class SitGoal extends Goal {
    private static final int FAR = 12, UP = 3;
    private final GuildMember who;
    private Path path;
    private int wait = 20, walking;

    SitGoal(GuildMember who) {
        this.who = who;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (who.job() != GuildMember.Job.GUILD) return false;
        if (who.isSeated()) return true; // still sitting from before the world was closed
        if (who.getTarget() != null || !who.onGround() || --wait > 0) return false;
        wait = reducedTickDelay(60 + who.getRandom().nextInt(60));
        Set<BlockPos> taken = new HashSet<>();
        for (GuildMember m : who.level().getEntitiesOfClass(GuildMember.class, who.getBoundingBox().inflate(FAR * 2), m -> m != who && m.seat != null)) taken.add(m.seat.pos());
        for (Person m : who.level().getEntitiesOfClass(Person.class, who.getBoundingBox().inflate(FAR * 2), Person::isSeated)) BlockPos.betweenClosed(m.blockPosition().offset(-1, 0, -1), m.blockPosition().offset(1, 1, 1)).forEach(p -> taken.add(p.immutable())); // the guild master's own
        List<Seats.Seat> free = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(who.blockPosition().offset(-FAR, -UP, -FAR), who.blockPosition().offset(FAR, UP, FAR))) {
            Seats.Seat s = Seats.at(who.level(), p);
            if (s != null && !taken.contains(s.pos())) free.add(s);
        }
        Collections.shuffle(free, new Random(who.getRandom().nextLong()));
        for (int i = 0; i < Math.min(5, free.size()); i++) {
            path = who.getNavigation().createPath(free.get(i).pos(), 1);
            if (path != null && (path.canReach() || path.getEndNode() != null && path.getEndNode().distanceManhattan(free.get(i).pos()) <= 2)) {
                who.seat = free.get(i); // so nobody else picks it
                return true;
            }
        }
        return false;
    }

    @Override
    public void start() {
        walking = 0;
        if (!who.isSeated()) who.getNavigation().moveTo(path, 0.7);
    }

    @Override public boolean canContinueToUse() { return who.seat != null && who.job() == GuildMember.Job.GUILD && who.getTarget() == null && walking < 400; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        if (who.isSeated() || who.seat == null) return; // hired a moment ago: the chair is already given up
        walking++;
        double x = who.seat.top().x - who.getX(), z = who.seat.top().z - who.getZ();
        if (x * x + z * z < 1.7 * 1.7 && Math.abs(who.seat.top().y - who.getY()) < 1.3) who.sit();
        else if (who.getNavigation().isDone()) walking = 400; // can't get there
    }

    @Override
    public void stop() {
        who.stand();
        who.getNavigation().stop();
        wait = reducedTickDelay(100);
    }
}

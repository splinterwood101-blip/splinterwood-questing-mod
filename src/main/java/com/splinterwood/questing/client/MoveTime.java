package com.splinterwood.questing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntPredicate;

/** each player's animation clock, in ticks. It stands still for a moment when their hit lands. */
final class MoveTime {
    private static final class Clock { double lost, stoppedAt = -1, until, seen; }
    private static final Map<Integer, Clock> CLOCKS = new HashMap<>();
    private static long ticks;

    static void tick() { ticks++; }
    /** a plain count of ticks, for everything that shouldn't pause */
    static long ticks() { return ticks; }
    static float partial() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }

    static double of(Player p, float partial) {
        double now = ticks + partial;
        Clock c = CLOCKS.get(p.getId());
        if (c == null) CLOCKS.put(p.getId(), c = new Clock());
        c.seen = Math.max(c.seen, now);
        if (c.stoppedAt >= 0) {
            if (now < c.stoppedAt) return now - c.lost; // about to stop
            if (now < c.until) return c.stoppedAt - c.lost;
            c.lost += c.until - c.stoppedAt;
            c.stoppedAt = -1;
        }
        return now - c.lost;
    }

    /** stand still for this many ticks, starting when the clock reads `from` (or right now, if that's already past) */
    static void pause(Player p, double from, float length) {
        of(p, 0);
        Clock c = CLOCKS.get(p.getId());
        if (c.stoppedAt >= 0) return;
        c.stoppedAt = Math.max(Math.clamp(c.seen, ticks, ticks + 1), from + c.lost); // never jumps back from what was on screen
        c.until = c.stoppedAt + length;
    }

    static void forget(IntPredicate gone) { CLOCKS.keySet().removeIf(gone::test); }
    private MoveTime() {}
}

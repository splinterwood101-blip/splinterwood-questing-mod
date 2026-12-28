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
            if (now < c.until) return c.stoppedAt - c.lost;
            c.lost += c.until - c.stoppedAt;
            c.stoppedAt = -1;
        }
        return now - c.lost;
    }

    static void pause(Player p, int length) {
        of(p, 0);
        Clock c = CLOCKS.get(p.getId());
        if (c.stoppedAt >= 0) return;
        c.stoppedAt = Math.clamp(c.seen, ticks, ticks + 1); // exactly what was last on screen
        c.until = ticks + 1 + length;
    }

    static boolean paused(Player p) { of(p, 0); return CLOCKS.get(p.getId()).stoppedAt >= 0; }
    static void forget(IntPredicate gone) { CLOCKS.keySet().removeIf(gone::test); }
    private MoveTime() {}
}

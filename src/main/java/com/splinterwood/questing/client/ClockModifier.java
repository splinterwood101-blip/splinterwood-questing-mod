package com.splinterwood.questing.client;

import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import net.minecraft.world.entity.player.Player;

/** makes Player Animation Library follow our clock, so the arms freeze at the same instant as the sword and its trail */
final class ClockModifier extends AbstractModifier {
    private final Player player;
    private double last = -1;
    private float part;

    ClockModifier(Player player) { this.player = player; }

    /** a new animation starts now: whatever time passed before it doesn't count */
    void restart() {
        last = MoveTime.of(player, 0);
        part = 0;
    }

    @Override
    public void tick(AnimationData state) {} // only the clock moves the animation, once per frame

    @Override
    public void setupAnim(AnimationData state) {
        double now = MoveTime.of(player, MoveTime.partial());
        if (last < 0) last = now;
        part += (float) Math.clamp(now - last, 0, 20);
        last = Math.max(last, now);
        while (part > 1) {
            part -= 1;
            super.tick(state);
        }
        state.setPartialTick(part);
        super.setupAnim(state);
    }
}

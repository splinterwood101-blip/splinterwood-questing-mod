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

    @Override
    public void tick(AnimationData state) { follow(1, state); } // our own count goes up at the very end of the tick

    @Override
    public void setupAnim(AnimationData state) {
        follow(MoveTime.partial(), state);
        super.setupAnim(state);
    }

    private void follow(float partial, AnimationData state) {
        double now = MoveTime.of(player, partial);
        double passed = last < 0 ? 0 : Math.clamp(now - last, 0, 20);
        last = now;
        part += (float) passed;
        while (part > 1) {
            part -= 1;
            super.tick(state);
        }
        state.setPartialTick(part);
    }
}

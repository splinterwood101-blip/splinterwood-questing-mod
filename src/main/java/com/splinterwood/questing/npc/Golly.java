package com.splinterwood.questing.npc;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Golly, upstairs under the canopy: sells what each class fights with. */
public class Golly extends Person implements Shop.Keeper {
    public enum Act implements Person.Act {
        IDLE("idle", 0), WAVE("waving", 30), TALK("talking_normal", 80), HAND_OVER("handing_you_a_item", 30);
        private final String file;
        private final int ticks;
        Act(String file, int ticks) { this.file = file; this.ticks = ticks; }
        @Override public String file() { return file; }
        @Override public int ticks() { return ticks; }
        @Override public boolean happy() { return false; }
    }

    public Golly(EntityType<? extends Golly> type, Level level) { super(type, level); }

    @Override public Act[] acts() { return Act.values(); }
    @Override public String key() { return "golly"; }
    @Override protected Act greeting() { return Act.WAVE; }
    @Override protected void talk(ServerPlayer p) { play(Act.TALK); Shop.open(p, this, "" + (1 + random.nextInt(4))); }
    @Override public Shop shop() { return Shop.CLASS_GEAR; }
    @Override public void sold() { play(Act.HAND_OVER); }
    @Override public void chat() { play(Act.TALK); }
}

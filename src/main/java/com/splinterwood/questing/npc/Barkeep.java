package com.splinterwood.questing.npc;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Barty, behind the bar: food and drinks for copper, and he hears everything. */
public class Barkeep extends Person implements Shop.Keeper {
    public enum Act implements Person.Act {
        POLISH("polishing_a_mug", 0), WAVE("waving", 30), TALK("talking_normal", 60), HAND_OVER("serving_a_drink", 30), LAUGH("laughing", 60), CHEERS("cheers", 30);
        private final String file;
        private final int ticks;
        Act(String file, int ticks) { this.file = file; this.ticks = ticks; }
        @Override public String file() { return file; }
        @Override public int ticks() { return ticks; }
        @Override public boolean happy() { return this == LAUGH || this == CHEERS; }
    }

    public Barkeep(EntityType<? extends Barkeep> type, Level level) { super(type, level); }

    @Override public Act[] acts() { return Act.values(); }
    @Override public String key() { return "barkeep"; }
    @Override protected Act greeting() { return Act.WAVE; }
    @Override protected void talk(ServerPlayer p) { play(Act.TALK); Shop.open(p, this, "" + (1 + random.nextInt(4))); }
    @Override public Shop shop() { return Shop.BAR; }
    @Override public void sold() { play(Act.HAND_OVER); }
    @Override public void chat() { play(Act.LAUGH); }
}

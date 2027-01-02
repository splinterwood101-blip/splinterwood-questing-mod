package com.splinterwood.questing.npc;

import com.splinterwood.questing.jobs.Jobs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Hilda, at the guild's front desk: waves when you come in and you turn in your jobs to her. */
public class Receptionist extends Person {
    public enum Act implements Person.Act {
        NONE("", 0), WAVE("waving", 30), TALK("talking_normal", 60), HAPPY("talking_happy", 60), HAND_OVER("handing_you_a_item", 20);
        private final String file;
        private final int ticks;
        Act(String file, int ticks) { this.file = file; this.ticks = ticks; }
        @Override public String file() { return file; }
        @Override public int ticks() { return ticks; }
        @Override public boolean happy() { return this == HAPPY; }
    }

    public Receptionist(EntityType<? extends Receptionist> type, Level level) { super(type, level); }

    @Override public Act[] acts() { return Act.values(); }
    @Override public String key() { return "hilda"; }
    @Override protected Act greeting() { return Act.WAVE; }
    @Override protected void talk(ServerPlayer p) { Jobs.openDesk(p, this); }
}

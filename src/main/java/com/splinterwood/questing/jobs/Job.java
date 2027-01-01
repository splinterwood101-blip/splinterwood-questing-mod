package com.splinterwood.questing.jobs;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * one job from the board.
 * what: the monster or item; nothing for a delivery. who: who asked for it, or who the package is for.
 * to: the village a package goes to. person: the villager it's for, picked when you get there.
 */
public record Job(int id, Kind kind, Rank rank, String what, int count, int done, long pay, String who, Optional<GlobalPos> to, Optional<UUID> person) {
    public enum Kind implements StringRepresentable {
        KILL, GATHER, DELIVER;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final Codec<Job> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(Job::id),
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(Job::kind),
            Rank.CODEC.fieldOf("rank").forGetter(Job::rank),
            Codec.STRING.fieldOf("what").forGetter(Job::what),
            Codec.INT.fieldOf("count").forGetter(Job::count),
            Codec.INT.fieldOf("done").forGetter(Job::done),
            Codec.LONG.fieldOf("pay").forGetter(Job::pay),
            Codec.STRING.fieldOf("who").forGetter(Job::who),
            GlobalPos.CODEC.optionalFieldOf("to").forGetter(Job::to),
            UUIDUtil.STRING_CODEC.optionalFieldOf("person").forGetter(Job::person)
    ).apply(i, Job::new));

    Job withDone(int n) { return new Job(id, kind, rank, what, count, n, pay, who, to, person); }
    Job withPerson(UUID p) { return new Job(id, kind, rank, what, count, done, pay, who, to, Optional.of(p)); }
}

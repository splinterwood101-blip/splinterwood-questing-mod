package com.splinterwood.questing.jobs;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

/** what the guild has written down about a player: rank points, today's offers, and the jobs they've taken */
public final class GuildRecord {
    public static final int MOST = 3;
    public int points, nextId = 1;
    /** the last rank (its place in the list) the guild master has given you something for */
    public int gifts;
    /** the day the offers are from */
    public long day = -1;
    public final List<Job> offers = new ArrayList<>(), taken = new ArrayList<>();

    public static final Codec<GuildRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("points").forGetter(g -> g.points),
            Codec.INT.fieldOf("next_id").forGetter(g -> g.nextId),
            Codec.LONG.fieldOf("day").forGetter(g -> g.day),
            Job.CODEC.listOf().fieldOf("offers").forGetter(g -> g.offers),
            Job.CODEC.listOf().fieldOf("taken").forGetter(g -> g.taken),
            Codec.INT.optionalFieldOf("gifts", 0).forGetter(g -> g.gifts)
    ).apply(i, (points, nextId, day, offers, taken, gifts) -> {
        GuildRecord g = new GuildRecord();
        g.points = points; g.nextId = nextId; g.day = day; g.gifts = gifts;
        g.offers.addAll(offers);
        g.taken.addAll(taken);
        return g;
    }));

    public Rank rank() { return Rank.at(points); }
}

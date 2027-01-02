package com.splinterwood.questing.npc;

import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.jobs.GuildRecord;
import com.splinterwood.questing.jobs.Rank;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.money.Purse;
import com.splinterwood.questing.net.Packets;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Harrald, in his office: writes all day, and hands you something for every new rank. */
public class GuildMaster extends Person {
    public enum Act implements Person.Act {
        WRITE("writing", 0), LISTEN("", 80), HAND_OVER("handing_you_somthing2", 27);
        private final String file;
        private final int ticks;
        Act(String file, int ticks) { this.file = file; this.ticks = ticks; }
        @Override public String file() { return file; }
        @Override public int ticks() { return ticks; }
        @Override public boolean happy() { return false; }
    }

    /** what you can ask of him */
    public static final int GIFT = 0, ADVICE = 1;

    public GuildMaster(EntityType<? extends GuildMaster> type, Level level) { super(type, level); }

    @Override public Act[] acts() { return Act.values(); }
    @Override public String key() { return "guild_master"; }
    @Override public boolean sits() { return true; }

    /** the first rank he still owes you something for; null if there's none */
    public static Rank owed(GuildRecord g) { return g.gifts < g.rank().ordinal() ? Rank.values()[g.gifts + 1] : null; }
    /** two good jobs' worth */
    public static long gift(Rank r) { return r.pay * 2L; }

    @Override
    protected void talk(ServerPlayer p) {
        play(Act.LISTEN);
        GuildRecord g = CharacterData.of(p).guild;
        say(p, owed(g) != null ? "owed" : g.points == 0 ? "new" : "" + (1 + random.nextInt(4)));
    }

    private void say(ServerPlayer p, String line) { PacketDistributor.sendToPlayer(p, new Packets.OpenPerson(getId(), line)); }

    public void asked(ServerPlayer p, int what) {
        GuildRecord g = CharacterData.of(p).guild;
        if (what == ADVICE) { play(Act.LISTEN); say(p, "rank." + g.rank().getSerializedName()); return; }
        Rank r = owed(g);
        if (what != GIFT || r == null) return;
        g.gifts = r.ordinal();
        Purse.add(p, Currency.of(p.level()), gift(r)); // also tells the client
        p.level().playSound(null, blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 0.7F, 1.7F);
        play(Act.HAND_OVER, Act.LISTEN);
        say(p, "given");
    }
}

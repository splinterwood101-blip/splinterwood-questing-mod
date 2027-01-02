package com.splinterwood.questing.net;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.Characters;
import com.splinterwood.questing.character.Perk;
import com.splinterwood.questing.character.Perks;
import com.splinterwood.questing.character.PlayerClass;
import com.splinterwood.questing.client.ClientPackets;
import com.splinterwood.questing.jobs.Jobs;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.money.Purse;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.ShieldCombat;
import com.splinterwood.questing.combat.SwordCombat;
import com.splinterwood.questing.npc.Hiring;
import com.splinterwood.questing.npc.Shop;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

public final class Packets {
    /** server to client: this player does this move */
    public record Play(int entity, int move) implements CustomPacketPayload {
        public static final Type<Play> TYPE = new Type<>(SplinterwoodQuesting.id("play_move"));
        public static final StreamCodec<ByteBuf, Play> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Play::entity, ByteBufCodecs.VAR_INT, Play::move, Play::new);
        @Override public Type<Play> type() { return TYPE; }
    }

    /** client to server: I pressed attack for this move (a sword swing, or a bash while blocking) */
    public record Start(int move) implements CustomPacketPayload {
        public static final Type<Start> TYPE = new Type<>(SplinterwoodQuesting.id("start_move"));
        public static final StreamCodec<ByteBuf, Start> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Start::move, Start::new);
        @Override public Type<Start> type() { return TYPE; }
    }

    /** server to client: this player's swing connected, so freeze it for a moment */
    public record Hit(int entity, int pause) implements CustomPacketPayload {
        public static final Type<Hit> TYPE = new Type<>(SplinterwoodQuesting.id("hit"));
        public static final StreamCodec<ByteBuf, Hit> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Hit::entity, ByteBufCodecs.VAR_INT, Hit::pause, Hit::new);
        @Override public Type<Hit> type() { return TYPE; }
    }

    /** server to client: your character, whole */
    public record Sync(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(SplinterwoodQuesting.id("character"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(Sync::new, Sync::data);
        @Override public Type<Sync> type() { return TYPE; }
    }

    public record StaminaNow(float value, float max) implements CustomPacketPayload {
        public static final Type<StaminaNow> TYPE = new Type<>(SplinterwoodQuesting.id("stamina"));
        public static final StreamCodec<ByteBuf, StaminaNow> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, StaminaNow::value, ByteBufCodecs.FLOAT, StaminaNow::max, StaminaNow::new);
        @Override public Type<StaminaNow> type() { return TYPE; }
    }

    public record XpGained(int amount) implements CustomPacketPayload {
        public static final Type<XpGained> TYPE = new Type<>(SplinterwoodQuesting.id("xp_gained"));
        public static final StreamCodec<ByteBuf, XpGained> CODEC = ByteBufCodecs.VAR_INT.map(XpGained::new, XpGained::amount);
        @Override public Type<XpGained> type() { return TYPE; }
    }

    /** client to server */
    public record Choose(int playerClass) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(SplinterwoodQuesting.id("choose_class"));
        public static final StreamCodec<ByteBuf, Choose> CODEC = ByteBufCodecs.VAR_INT.map(Choose::new, Choose::playerClass);
        @Override public Type<Choose> type() { return TYPE; }
    }

    /** client to server: points to add, one number per stat */
    public record Spend(List<Integer> points) implements CustomPacketPayload {
        public static final Type<Spend> TYPE = new Type<>(SplinterwoodQuesting.id("spend_points"));
        public static final StreamCodec<ByteBuf, Spend> CODEC = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)).map(Spend::new, Spend::points);
        @Override public Type<Spend> type() { return TYPE; }
    }

    /** client to server: ranks to add, one number per perk */
    public record TakePerks(List<Integer> ranks) implements CustomPacketPayload {
        public static final Type<TakePerks> TYPE = new Type<>(SplinterwoodQuesting.id("take_perks"));
        public static final StreamCodec<ByteBuf, TakePerks> CODEC = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256)).map(TakePerks::new, TakePerks::ranks);
        @Override public Type<TakePerks> type() { return TYPE; }
    }

    /** client to server: I pressed this perk's key */
    public record UseSkill(int perk) implements CustomPacketPayload {
        public static final Type<UseSkill> TYPE = new Type<>(SplinterwoodQuesting.id("use_skill"));
        public static final StreamCodec<ByteBuf, UseSkill> CODEC = ByteBufCodecs.VAR_INT.map(UseSkill::new, UseSkill::perk);
        @Override public Type<UseSkill> type() { return TYPE; }
    }

    /** server to client: this perk works for so many more ticks, and can be used again after so many */
    public record SkillNow(int perk, int active, int rest) implements CustomPacketPayload {
        public static final Type<SkillNow> TYPE = new Type<>(SplinterwoodQuesting.id("skill"));
        public static final StreamCodec<ByteBuf, SkillNow> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SkillNow::perk, ByteBufCodecs.VAR_INT, SkillNow::active, ByteBufCodecs.VAR_INT, SkillNow::rest, SkillNow::new);
        @Override public Type<SkillNow> type() { return TYPE; }
    }

    /** client to server: take this many of a coin out of the purse, or (0) put every coin you're carrying in */
    public record UsePurse(int currency, int coin, int count) implements CustomPacketPayload {
        public static final Type<UsePurse> TYPE = new Type<>(SplinterwoodQuesting.id("purse"));
        public static final StreamCodec<ByteBuf, UsePurse> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, UsePurse::currency, ByteBufCodecs.VAR_INT, UsePurse::coin, ByteBufCodecs.VAR_INT, UsePurse::count, UsePurse::new);
        @Override public Type<UsePurse> type() { return TYPE; }
    }

    /** server to client: talk to this guild member. other: who's already with you; weapon: an item number */
    public record OpenMember(int entity, int job, long price, String other, int line, int weapon) implements CustomPacketPayload {
        public static final Type<OpenMember> TYPE = new Type<>(SplinterwoodQuesting.id("open_member"));
        public static final StreamCodec<ByteBuf, OpenMember> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, OpenMember::entity, ByteBufCodecs.VAR_INT, OpenMember::job, ByteBufCodecs.VAR_LONG, OpenMember::price,
                ByteBufCodecs.STRING_UTF8, OpenMember::other, ByteBufCodecs.VAR_INT, OpenMember::line, ByteBufCodecs.VAR_INT, OpenMember::weapon, OpenMember::new);
        @Override public Type<OpenMember> type() { return TYPE; }
    }

    /** client to server: what you asked them to do (Hiring.Choice) */
    public record MemberChoice(int entity, int choice) implements CustomPacketPayload {
        public static final Type<MemberChoice> TYPE = new Type<>(SplinterwoodQuesting.id("member_choice"));
        public static final StreamCodec<ByteBuf, MemberChoice> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MemberChoice::entity, ByteBufCodecs.VAR_INT, MemberChoice::choice, MemberChoice::new);
        @Override public Type<MemberChoice> type() { return TYPE; }
    }

    /** server to client: look at the board, or talk to Hilda (line: what she says) */
    public record OpenJobs(boolean desk, String line) implements CustomPacketPayload {
        public static final Type<OpenJobs> TYPE = new Type<>(SplinterwoodQuesting.id("open_jobs"));
        public static final StreamCodec<ByteBuf, OpenJobs> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, OpenJobs::desk, ByteBufCodecs.STRING_UTF8, OpenJobs::line, OpenJobs::new);
        @Override public Type<OpenJobs> type() { return TYPE; }
    }

    /** client to server: Jobs.Choice, and which job */
    public record JobChoice(int choice, int job) implements CustomPacketPayload {
        public static final Type<JobChoice> TYPE = new Type<>(SplinterwoodQuesting.id("job_choice"));
        public static final StreamCodec<ByteBuf, JobChoice> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, JobChoice::choice, ByteBufCodecs.VAR_INT, JobChoice::job, JobChoice::new);
        @Override public Type<JobChoice> type() { return TYPE; }
    }

    /** server to client: a shopkeeper or the guild master says this line to you */
    public record OpenPerson(int entity, String line) implements CustomPacketPayload {
        public static final Type<OpenPerson> TYPE = new Type<>(SplinterwoodQuesting.id("open_person"));
        public static final StreamCodec<ByteBuf, OpenPerson> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, OpenPerson::entity, ByteBufCodecs.STRING_UTF8, OpenPerson::line, OpenPerson::new);
        @Override public Type<OpenPerson> type() { return TYPE; }
    }

    /** client to server: buy or ask something, see Shop.ask */
    public record AskPerson(int entity, int what, int count) implements CustomPacketPayload {
        public static final Type<AskPerson> TYPE = new Type<>(SplinterwoodQuesting.id("ask_person"));
        public static final StreamCodec<ByteBuf, AskPerson> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, AskPerson::entity, ByteBufCodecs.VAR_INT, AskPerson::what, ByteBufCodecs.VAR_INT, AskPerson::count, AskPerson::new);
        @Override public Type<AskPerson> type() { return TYPE; }
    }

    /** server to client: the guild halls around you, so that your own screen also knows you can't break them */
    public record HallsNear(java.util.List<net.minecraft.world.level.levelgen.structure.BoundingBox> boxes) implements CustomPacketPayload {
        public static final Type<HallsNear> TYPE = new Type<>(SplinterwoodQuesting.id("halls_near"));
        public static final StreamCodec<ByteBuf, HallsNear> CODEC = ByteBufCodecs.fromCodec(net.minecraft.world.level.levelgen.structure.BoundingBox.CODEC.listOf()).map(HallsNear::new, HallsNear::boxes);
        @Override public Type<HallsNear> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("9");
        r.playToClient(HallsNear.TYPE, HallsNear.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.splinterwood.questing.world.Halls.shown = p.boxes()));
        r.playToClient(OpenPerson.TYPE, OpenPerson.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.person(p)));
        r.playToServer(AskPerson.TYPE, AskPerson.CODEC, (p, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer s) Shop.ask(s, p.entity(), p.what(), p.count()); }));
        r.playToClient(OpenJobs.TYPE, OpenJobs.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.jobs(p)));
        r.playToServer(JobChoice.TYPE, JobChoice.CODEC, (p, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer s) Jobs.choose(s, p.choice(), p.job()); }));
        r.playToClient(OpenMember.TYPE, OpenMember.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.member(p)));
        r.playToServer(MemberChoice.TYPE, MemberChoice.CODEC, (p, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer s) Hiring.choose(s, p.entity(), p.choice()); }));
        r.playToServer(UsePurse.TYPE, UsePurse.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            Currency c = Currency.byId(p.currency());
            if (c == null || !(ctx.player() instanceof ServerPlayer s)) return;
            if (p.count() == 0) Purse.putAllIn(s, c);
            else Purse.takeOut(s, c, Currency.Coin.byId(p.coin()), p.count());
        }));
        r.playToClient(SkillNow.TYPE, SkillNow.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.skill(p)));
        r.playToServer(TakePerks.TYPE, TakePerks.CODEC, (p, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer s) Perks.take(s, p.ranks()); }));
        r.playToServer(UseSkill.TYPE, UseSkill.CODEC, (p, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer s) Perks.use(s, Perk.byId(p.perk())); }));
        r.playToClient(Sync.TYPE, Sync.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.character(p)));
        r.playToClient(StaminaNow.TYPE, StaminaNow.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.stamina(p)));
        r.playToClient(XpGained.TYPE, XpGained.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.xp(p)));
        r.playToServer(Choose.TYPE, Choose.CODEC, (p, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer s) Characters.choose(s, PlayerClass.byId(p.playerClass())); }));
        r.playToServer(Spend.TYPE, Spend.CODEC, (p, ctx) -> ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer s) Characters.spend(s, p.points()); }));
        r.playToClient(Play.TYPE, Play.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.play(p)));
        r.playToClient(Hit.TYPE, Hit.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.hit(p)));
        r.playToServer(Start.TYPE, Start.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            Moves move = Moves.byId(p.move());
            if (move == null || !(ctx.player() instanceof ServerPlayer player)) return;
            if (move == Moves.SHIELD_BASH) ShieldCombat.startBash(player);
            else if (move.swing()) SwordCombat.start(player, move);
        }));
    }

    /** everyone who can see the player, and the player */
    public static void show(Player p, Moves move) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Play(p.getId(), move.ordinal()));
    }

    /** everyone but the player, who already started it on their own screen */
    public static void showOthers(Player p, Moves move) {
        PacketDistributor.sendToPlayersTrackingEntity(p, new Play(p.getId(), move.ordinal()));
    }

    public static void hit(Player p, int pause) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Hit(p.getId(), pause));
    }

    public static void sync(ServerPlayer p, CharacterData d) {
        CharacterData.CODEC.encodeStart(NbtOps.INSTANCE, d).ifSuccess(t -> PacketDistributor.sendToPlayer(p, new Sync((CompoundTag) t)));
    }
    public static void stamina(ServerPlayer p, float value, float max) { PacketDistributor.sendToPlayer(p, new StaminaNow(value, max)); }
    public static void xp(ServerPlayer p, int amount) { PacketDistributor.sendToPlayer(p, new XpGained(amount)); }

    public static void skill(ServerPlayer p, Perk k, int active, int wait) { PacketDistributor.sendToPlayer(p, new SkillNow(k.ordinal(), active, wait)); }

    private Packets() {}
}

package com.splinterwood.questing.net;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.client.ClientPackets;
import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.combat.ShieldCombat;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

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

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToClient(Play.TYPE, Play.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientPackets.play(p)));
        r.playToServer(Start.TYPE, Start.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            Moves move = Moves.byId(p.move());
            if (move == null || !(ctx.player() instanceof ServerPlayer player)) return;
            if (move == Moves.SHIELD_BASH) ShieldCombat.startBash(player);
            else if (move.sword()) PacketDistributor.sendToPlayersTrackingEntity(player, new Play(player.getId(), move.ordinal()));
        }));
    }

    /** everyone who can see the player, and the player */
    public static void show(Player p, Moves move) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Play(p.getId(), move.ordinal()));
    }

    private Packets() {}
}

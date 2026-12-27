package com.splinterwood.questing.client;

import com.splinterwood.questing.combat.Moves;
import com.splinterwood.questing.net.Packets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

public final class ClientPackets {
    public static void play(Packets.Play p) {
        Moves move = Moves.byId(p.move());
        var level = Minecraft.getInstance().level;
        if (move != null && level != null && level.getEntity(p.entity()) instanceof AbstractClientPlayer player) FighterAnims.play(player, move);
    }
    private ClientPackets() {}
}

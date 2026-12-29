package com.splinterwood.questing.character;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.net.Packets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** stamina: skills use it up, and it comes back after a short rest. Always full when you join. */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class Stamina {
    public static final float BASH = 30, THROW = 20;
    /** ticks after a skill before it starts coming back */
    private static final int REST = 20;

    private static final class State { float value = -1, sent = -1, sentMax = -1; int rest; }
    private static final Map<Player, State> STATES = new WeakHashMap<>();
    private static State state(ServerPlayer p) {
        State s = STATES.computeIfAbsent(p, k -> new State());
        if (s.value < 0) s.value = StatEffects.maxStamina(CharacterData.of(p));
        return s;
    }

    public static boolean has(ServerPlayer p, float cost) { return state(p).value >= Perks.stamina(CharacterData.of(p), Perks.raging(p), cost); }
    public static void give(ServerPlayer p, float amount) { State s = state(p); s.value = Math.min(s.value + amount, StatEffects.maxStamina(CharacterData.of(p))); }

    /** false (and nothing used) if there isn't enough */
    public static boolean use(ServerPlayer p, float cost) {
        State s = state(p);
        cost = Perks.stamina(CharacterData.of(p), Perks.raging(p), cost);
        if (s.value < cost) return false;
        s.value -= cost;
        s.rest = REST;
        return true;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = state(p);
        CharacterData c = CharacterData.of(p);
        float max = StatEffects.maxStamina(c);
        if (s.rest > 0) s.rest--;
        else s.value += StatEffects.staminaBack(c) / 20 * (p.isUsingItem() ? 0.5F : 1); // slower while blocking
        s.value = Math.min(s.value, max);
        if (s.value == s.sent && max == s.sentMax || p.tickCount % 2 != 0) return;
        s.sent = s.value;
        s.sentMax = max;
        Packets.stamina(p, s.value, max);
    }

    private Stamina() {}
}

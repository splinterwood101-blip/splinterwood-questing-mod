package com.splinterwood.questing.character;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.money.Purse;
import com.splinterwood.questing.net.Packets;
import com.splinterwood.questing.jobs.Jobs;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;

/** picking a class, earning XP, leveling up and spending points, all decided on the server */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class Characters {
    /** the first choice only; switching classes later comes with the other classes */
    public static void choose(ServerPlayer p, PlayerClass c) {
        CharacterData d = CharacterData.of(p);
        if (c == null || d.chosen()) return;
        d.origin = d.current = c;
        d.progress();
        giveGear(p, d);
        refresh(p);
        p.setHealth(p.getMaxHealth());
        p.level().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.35F, 1.3F);
    }

    private static void giveGear(ServerPlayer p, CharacterData d) {
        for (Item item : d.origin.gear()) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            if (d.gear.contains(id)) continue;
            d.gear.add(id);
            ItemStack stack = new ItemStack(item);
            if (item instanceof ShieldItem && p.getOffhandItem().isEmpty()) p.setItemSlot(EquipmentSlot.OFFHAND, stack);
            else if (item instanceof ArmorItem a && p.getItemBySlot(a.getEquipmentSlot()).isEmpty()) p.setItemSlot(a.getEquipmentSlot(), stack);
            else if (!p.getInventory().add(stack)) p.drop(stack, false);
        }
    }

    public static void spend(ServerPlayer p, List<Integer> points) {
        CharacterData d = CharacterData.of(p);
        if (!d.chosen() || points.size() != Stat.values().length) return;
        int total = 0;
        for (Stat s : Stat.values()) {
            int n = points.get(s.ordinal());
            if (n < 0 || n > Stat.MAX || d.origin.start(s) + d.progress().spent.getOrDefault(s, 0) + n > Stat.MAX) return;
            total += n;
        }
        if (total == 0 || total > d.progress().points) return;
        for (Stat s : Stat.values()) if (points.get(s.ordinal()) > 0) d.progress().spent.merge(s, points.get(s.ordinal()), Integer::sum);
        d.progress().points -= total;
        float before = p.getMaxHealth();
        refresh(p);
        if (p.getMaxHealth() > before) p.heal(p.getMaxHealth() - before);
    }

    public static void giveXp(ServerPlayer p, int amount) {
        CharacterData d = CharacterData.of(p);
        if (!d.chosen() || amount <= 0) return;
        CharacterData.Progress g = d.progress();
        if (g.level >= CharacterData.MAX_LEVEL) return;
        g.xp += amount;
        int ups = 0;
        while (g.level < CharacterData.MAX_LEVEL && g.xp >= g.needed()) {
            g.xp -= g.needed();
            g.level++;
            g.points += CharacterData.POINTS_PER_LEVEL;
            g.perks += CharacterData.PERKS_PER_LEVEL;
            ups++;
        }
        if (g.level >= CharacterData.MAX_LEVEL) g.xp = 0;
        Packets.sync(p, d);
        Packets.xp(p, amount);
        if (ups > 0) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 0.8F);
            p.sendSystemMessage(Component.translatable("message.splinterwood_questing.level_up", d.current.label(), g.level, ups * CharacterData.POINTS_PER_LEVEL, ups * CharacterData.PERKS_PER_LEVEL,
                    Component.keybind("key.splinterwood_questing.character")));
        }
    }

    /** a zombie is worth 13; tougher and harder-hitting monsters are worth more */
    static int worth(LivingEntity e) {
        double hit = e.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 2 : e.getAttributeValue(Attributes.ATTACK_DAMAGE);
        return (int) Math.max(1, Math.round(e.getMaxHealth() / 2 + hit));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Enemy) || !(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        CharacterData d = CharacterData.of(p);
        if (d.chosen() && StatEffects.weapon(p, e.getSource()).is(d.current.weapons)) giveXp(p, Math.round(worth(e.getEntity()) * (1 + d.perk(Perk.CROWD_FAVORITE) / 100F)));
    }

    /** put the stats to work and tell the player's own screen */
    static void refresh(ServerPlayer p) {
        StatEffects.apply(p);
        Packets.sync(p, CharacterData.of(p));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        CharacterData d = CharacterData.of(p);
        if (d.chosen()) giveGear(p, d);
        d.classes.values().forEach(CharacterData.Progress::topUp); // characters from before level 1 gave a point
        refresh(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        refresh(p);
        if (!e.isEndConquered()) p.setHealth(p.getMaxHealth());
    }

    /** for testing, with cheats on: /splinterwood xp 500, /splinterwood coins 750 (in copper), /splinterwood perks (gives the points back), /splinterwood jobs (new ones on the board), /splinterwood rank 8 (guild rank points), /splinterwood reset */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("splinterwood").requires(s -> s.hasPermission(2))
                .then(Commands.literal("xp").then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000000)).executes(c -> {
                    giveXp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "amount"));
                    return 1;
                })))
                .then(Commands.literal("perks").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (CharacterData.of(p).chosen()) Perks.giveBack(p);
                    return 1;
                }))
                .then(Commands.literal("coins").then(Commands.argument("copper", LongArgumentType.longArg(1, 1_000_000_000_000L)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Purse.add(p, Currency.of(p.level()), LongArgumentType.getLong(c, "copper"));
                    return 1;
                })))
                .then(Commands.literal("jobs").executes(c -> { Jobs.refresh(c.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("rank").then(Commands.argument("points", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                    Jobs.addPoints(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "points"));
                    return 1;
                })))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    CharacterData.reset(p);
                    refresh(p);
                    return 1;
                })));
    }

    private Characters() {}
}

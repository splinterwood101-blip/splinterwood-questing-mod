package com.splinterwood.questing.jobs;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.Allies;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.character.Characters;
import com.splinterwood.questing.money.Currency;
import com.splinterwood.questing.money.Purse;
import com.splinterwood.questing.net.Packets;
import com.splinterwood.questing.npc.Receptionist;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** taking jobs, doing them, and getting paid, all decided on the server */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class Jobs {
    public enum Choice { TAKE, TURN_IN, GIVE_UP }
    /** close relatives count too */
    private static final Map<String, List<String>> KIN = Map.of("zombie", List.of("husk", "zombie_villager"), "skeleton", List.of("stray", "bogged"), "spider", List.of("cave_spider"));
    /** how close to a village its villager shows up, and how long to look before giving up on an empty one (seconds) */
    private static final int NEAR = 80, PATIENCE = 15;

    /** where each player is talking about jobs: Hilda, or a board */
    private record Place(Receptionist desk, BlockPos board) {
        boolean near(ServerPlayer p) { return desk != null ? desk.isAlive() && desk.level() == p.level() && desk.distanceToSqr(p) < 64 : p.level().getBlockState(board).is(SplinterwoodQuesting.JOB_BOARD) && board.distToCenterSqr(p.position()) < 64; }
    }
    private static final Map<Player, Place> TALKING = new WeakHashMap<>();
    private static final Map<UUID, Integer> EMPTY = new HashMap<>();

    private static GuildRecord of(ServerPlayer p) { return CharacterData.of(p).guild; }
    private static void sync(ServerPlayer p) { Packets.sync(p, CharacterData.of(p)); }

    // ---- at the board and at the desk

    static void openBoard(ServerPlayer p, BlockPos pos) {
        GuildRecord g = of(p);
        long today = p.server.overworld().getDayTime() / 24000;
        if (g.day != today) { // new papers every morning
            g.day = today;
            Offers.renew(p, g, pos);
        }
        TALKING.put(p, new Place(null, pos));
        sync(p);
        PacketDistributor.sendToPlayer(p, new Packets.OpenJobs(false, ""));
    }

    public static void openDesk(ServerPlayer p, Receptionist hilda) {
        GuildRecord g = of(p);
        for (Job j : g.taken) if (j.kind() == Job.Kind.DELIVER && j.done() == 0 && find(p, j) < 0) give(p, j); // lost it? she has another
        boolean ready = g.taken.stream().anyMatch(j -> ready(p, j));
        TALKING.put(p, new Place(hilda, null));
        sync(p);
        hilda.play(ready ? Receptionist.Act.HAPPY : Receptionist.Act.TALK);
        PacketDistributor.sendToPlayer(p, new Packets.OpenJobs(true, ready ? "ready" : g.taken.isEmpty() ? g.points == 0 ? "new" : "" + (1 + p.getRandom().nextInt(4)) : "working"));
    }

    public static void choose(ServerPlayer p, int choice, int id) {
        Place at = TALKING.get(p);
        if (at == null || choice < 0 || choice >= Choice.values().length || !p.isAlive() || p.isSpectator() || !at.near(p)) return;
        GuildRecord g = of(p);
        switch (Choice.values()[choice]) {
            case TAKE -> {
                Job j = byId(g.offers, id);
                if (j == null || at.board == null || g.taken.size() >= GuildRecord.MOST) return;
                g.offers.remove(j);
                g.taken.add(j);
                if (j.kind() == Job.Kind.DELIVER) give(p, j);
                p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1);
            }
            case GIVE_UP -> {
                Job j = byId(g.taken, id);
                if (j == null) return;
                g.taken.remove(j);
                takePackages(p, j);
            }
            case TURN_IN -> {
                Job j = byId(g.taken, id);
                if (j != null && at.desk != null && ready(p, j)) turnIn(p, g, j, at.desk);
            }
        }
        sync(p);
    }

    private static void turnIn(ServerPlayer p, GuildRecord g, Job j, Receptionist hilda) {
        if (j.kind() == Job.Kind.GATHER) {
            int left = j.count();
            for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (!s.is(item(j))) continue;
                int n = Math.min(left, s.getCount());
                s.shrink(n);
                left -= n;
            }
        }
        g.taken.remove(j);
        Rank before = g.rank();
        g.points += j.rank().points;
        Purse.add(p, Currency.of(p.level()), j.pay());
        Characters.giveXp(p, j.rank().xp);
        p.level().playSound(null, hilda.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 0.7F, 1.7F);
        boolean up = g.rank() != before;
        hilda.play(Receptionist.Act.HAND_OVER, up ? Receptionist.Act.HAPPY : Receptionist.Act.NONE);
        say(p, hilda.getDisplayName(), Component.translatable("npc.splinterwood_questing.hilda.paid"));
        if (!up) return;
        say(p, hilda.getDisplayName(), Component.translatable("npc.splinterwood_questing.hilda.rank_up", g.rank().label()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9F, 1.1F);
    }

    private static void say(ServerPlayer p, Component who, Component what) { p.sendSystemMessage(Component.translatable("chat.type.text", who, what)); }
    private static Job byId(List<Job> jobs, int id) { return jobs.stream().filter(j -> j.id() == id).findFirst().orElse(null); }

    /** for testing: new papers on the board, and rank points */
    public static void refresh(ServerPlayer p) { of(p).day = -1; }
    public static void addPoints(ServerPlayer p, int n) { of(p).points += n; of(p).day = -1; sync(p); }

    // ---- how it's going (the screen asks these too)

    public static Item item(Job j) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(j.what())); }

    public static int progress(Player p, Job j) {
        if (j.kind() != Job.Kind.GATHER) return Math.min(j.done(), j.count());
        return Math.min(j.count(), p.getInventory().countItem(item(j)));
    }
    public static boolean ready(Player p, Job j) { return progress(p, j) >= j.count(); }

    private static void set(ServerPlayer p, Job was, Job now) {
        List<Job> taken = of(p).taken;
        taken.set(taken.indexOf(was), now);
        sync(p);
        if (now.done() == was.done() || !ready(p, now)) return;
        p.displayClientMessage(Component.translatable("message.splinterwood_questing.job_done").withStyle(ChatFormatting.GREEN), true);
        p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 0.8F);
    }

    // ---- monsters: yours, and those your friend or pets finish

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent e) {
        Entity by = e.getSource().getEntity();
        ServerPlayer p = by instanceof ServerPlayer s ? s : by instanceof LivingEntity l ? Allies.leader(l) : null;
        if (p == null) return;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
        for (Job j : List.copyOf(of(p).taken)) {
            if (j.kind() != Job.Kind.KILL || j.done() >= j.count()) continue;
            ResourceLocation want = ResourceLocation.parse(j.what());
            if (id.equals(want) || id.getNamespace().equals(want.getNamespace()) && KIN.getOrDefault(want.getPath(), List.of()).contains(id.getPath())) set(p, j, j.withDone(j.done() + 1));
        }
    }

    // ---- packages

    private static void give(ServerPlayer p, Job j) {
        ItemStack s = SplinterwoodQuesting.PACKAGE.toStack();
        CompoundTag tag = new CompoundTag();
        tag.putInt("Job", j.id());
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.splinterwood_questing.package.for", j.who()).withStyle(t -> t.withItalic(false).withColor(ChatFormatting.GRAY)))));
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    private static boolean is(ItemStack s, Job j) { return s.is(SplinterwoodQuesting.PACKAGE) && s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("Job") == j.id(); }
    private static int find(ServerPlayer p, Job j) {
        Inventory in = p.getInventory();
        for (int i = 0; i < in.getContainerSize(); i++) if (is(in.getItem(i), j)) return i;
        return -1;
    }
    private static void takePackages(ServerPlayer p, Job j) { for (int i; (i = find(p, j)) >= 0; ) p.getInventory().setItem(i, ItemStack.EMPTY); }

    /** near the village, pick who it's for and make them glow */
    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity().tickCount % 20 != 0 || !(e.getEntity() instanceof ServerPlayer p)) return;
        for (Job j : List.copyOf(of(p).taken)) {
            if (j.kind() != Job.Kind.DELIVER || j.done() > 0 || j.to().isEmpty() || j.to().get().dimension() != p.level().dimension()) continue;
            BlockPos village = j.to().get().pos();
            double far = Math.hypot(village.getX() - p.getX(), village.getZ() - p.getZ());
            if (far > NEAR) continue;
            ServerLevel level = p.serverLevel();
            if (j.person().isPresent() && level.getEntity(j.person().get()) instanceof Villager v && v.isAlive()) {
                v.addEffect(new MobEffectInstance(MobEffects.GLOWING, 45, 0, false, false));
                continue;
            }
            List<Villager> here = level.getEntitiesOfClass(Villager.class, new AABB(village.getX(), p.getY(), village.getZ(), village.getX(), p.getY(), village.getZ()).inflate(NEAR, 60, NEAR), v -> v.isAlive() && !v.isBaby() && !v.hasCustomName());
            if (!here.isEmpty()) {
                Villager v = here.get(p.getRandom().nextInt(here.size()));
                v.setCustomName(Component.literal(j.who()));
                set(p, j, j.withPerson(v.getUUID()));
                p.displayClientMessage(Component.translatable("message.splinterwood_questing.look_for", j.who()), true);
            } else if (far < 30 && EMPTY.merge(p.getUUID(), 1, Integer::sum) > PATIENCE) { // nobody lives here (any more)
                EMPTY.remove(p.getUUID());
                takePackages(p, j);
                p.sendSystemMessage(Component.translatable("message.splinterwood_questing.empty_village", j.who()));
                set(p, j, j.withDone(1));
            }
        }
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !(e.getTarget() instanceof Villager v)) return;
        for (Job j : List.copyOf(of(p).taken)) {
            if (j.kind() != Job.Kind.DELIVER || j.done() > 0 || j.person().isEmpty() || !j.person().get().equals(v.getUUID())) continue;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (find(p, j) < 0) { say(p, v.getDisplayName(), Component.translatable("npc.splinterwood_questing.villager.no_package")); return; }
            takePackages(p, j);
            v.removeEffect(MobEffects.GLOWING);
            p.serverLevel().broadcastEntityEvent(v, (byte) 14); // happy
            p.level().playSound(null, v.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1, 1);
            say(p, v.getDisplayName(), Component.translatable("npc.splinterwood_questing.villager.thanks"));
            set(p, j, j.withDone(1));
            return;
        }
    }

    private Jobs() {}
}

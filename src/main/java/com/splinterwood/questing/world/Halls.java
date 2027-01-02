package com.splinterwood.questing.world;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.jobs.JobBoardBlock;
import com.splinterwood.questing.net.Packets;
import com.splinterwood.questing.npc.GuildMember;
import com.splinterwood.questing.npc.Seats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

/** guild halls in the world: nobody can break or take anything (only creative players), and there are always 5 to 13 members around */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID)
public final class Halls {
    public static final int FEWEST = 5, MOST = 13;
    /** new people who turn up on a morning when some are missing */
    private static final int A_DAY = 2, NEAR = 24, DAY = 24000;

    // ---- where they are

    /** on your own screen: the halls near you, as the server told it */
    public static List<BoundingBox> shown = List.of();
    private static final Map<ServerPlayer, List<BoundingBox>> TOLD = new WeakHashMap<>();

    public static List<BoundingBox> near(ServerLevel level, BlockPos pos, int far) {
        List<BoundingBox> found = new ArrayList<>();
        ChunkPos c = new ChunkPos(pos);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            if (!level.hasChunk(c.x + x, c.z + z)) continue;
            for (StructureStart s : level.structureManager().startsForStructure(new ChunkPos(c.x + x, c.z + z), t -> t instanceof GuildHall)) {
                BoundingBox b = s.getPieces().isEmpty() ? null : s.getPieces().getFirst().getBoundingBox();
                if (b != null && b.inflatedBy(far).isInside(pos) && !found.contains(b)) found.add(b);
            }
        }
        return found;
    }

    /** part of a guild hall (or right above the ground next to it) */
    public static boolean inside(Level level, BlockPos pos) {
        if (level instanceof ServerLevel s) {
            if (!s.hasChunkAt(pos)) return false;
            for (StructureStart t : s.structureManager().startsForStructure(new ChunkPos(pos), x -> x instanceof GuildHall))
                if (!t.getPieces().isEmpty() && t.getPieces().getFirst().getBoundingBox().isInside(pos)) return true;
            return false;
        }
        if (level.isClientSide) for (BoundingBox b : shown) if (b.isInside(pos)) return true;
        return false;
    }

    @SubscribeEvent
    static void walk(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 1) return;
        List<BoundingBox> near = near(p.serverLevel(), p.blockPosition(), NEAR);
        if (!near.equals(TOLD.getOrDefault(p, List.of()))) {
            TOLD.put(p, near);
            PacketDistributor.sendToPlayer(p, new Packets.HallsNear(near));
        }
        for (BoundingBox b : near) lookAfter(p.serverLevel(), b);
    }

    // ---- who's there

    /** how many people each hall has, and the last day somebody new came */
    private static final class Book extends SavedData {
        private record Page(int people, long day) {}
        private final Map<Long, Page> pages = new HashMap<>();

        static Book of(ServerLevel level) { return level.getDataStorage().computeIfAbsent(new Factory<>(Book::new, Book::load), "splinterwood_guild_halls"); }
        private static Book load(CompoundTag tag, HolderLookup.Provider r) {
            Book b = new Book();
            for (String k : tag.getAllKeys()) b.pages.put(Long.parseLong(k), new Page(tag.getCompound(k).getInt("people"), tag.getCompound(k).getLong("day")));
            return b;
        }
        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider r) {
            pages.forEach((k, p) -> { CompoundTag t = new CompoundTag(); t.putInt("people", p.people); t.putLong("day", p.day); tag.put("" + k, t); });
            return tag;
        }
    }

    private static void lookAfter(ServerLevel level, BoundingBox b) {
        for (int x = b.minX() >> 4; x <= b.maxX() >> 4; x++) for (int z = b.minZ() >> 4; z <= b.maxZ() >> 4; z++) if (!level.isPositionEntityTicking(new BlockPos(x << 4, b.minY(), z << 4))) return;
        Book book = Book.of(level);
        long key = new BlockPos(b.minX(), b.minY(), b.minZ()).asLong(), day = level.getDayTime() / DAY;
        Book.Page page = book.pages.get(key);
        if (page != null && page.day == day) return;
        int people = page == null ? FEWEST + level.random.nextInt(MOST - FEWEST + 1) : page.people;
        book.pages.put(key, new Book.Page(people, day));
        book.setDirty();
        if (page == null) tidy(level, b);
        int missing = people - level.getEntitiesOfClass(GuildMember.class, AABB.of(b).inflate(8), m -> m.isAlive() && m.job() != GuildMember.Job.FOLLOW).size();
        arrive(level, b, page == null ? missing : Math.min(A_DAY, missing));
    }

    /** trees and other things in the world come after the hall, and some reach inside: put back what they changed */
    private static void tidy(ServerLevel level, BoundingBox b) {
        StructureTemplate t = level.getStructureManager().get(GuildHall.TEMPLATE).orElse(null);
        if (t == null) return;
        BlockPos at = new BlockPos(b.minX(), b.minY(), b.minZ());
        Set<ResourceLocation> kinds = new LinkedHashSet<>();
        for (Tag k : t.save(new CompoundTag()).getList("palette", Tag.TAG_COMPOUND)) kinds.add(ResourceLocation.parse(((CompoundTag) k).getString("Name")));
        for (ResourceLocation kind : kinds) for (StructureTemplate.StructureBlockInfo i : t.filterBlocks(at, new StructurePlaceSettings(), BuiltInRegistries.BLOCK.get(kind))) {
            BlockState now = level.getBlockState(i.pos());
            if (now.is(i.state().getBlock()) || i.state().isAir() && (now.isAir() || now.canBeReplaced() && now.getFluidState().isEmpty() || i.pos().getY() < b.minY() + 7 && now.is(BlockTags.FLOWERS))) continue;
            level.setBlock(i.pos(), i.state(), 2 | 16);
            if (i.nbt() != null && level.getBlockEntity(i.pos()) != null) level.getBlockEntity(i.pos()).loadWithComponents(i.nbt(), level.registryAccess());
        }
        // and nothing wet or hot right under the floor
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY() - 5, b.minZ(), b.maxX(), b.minY() - 1, b.maxZ())) if (!level.getFluidState(p).isEmpty()) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2 | 16);
    }

    private static void arrive(ServerLevel level, BoundingBox b, int count) {
        if (count <= 0) return;
        RandomSource random = level.random;
        // next to the chairs downstairs; anywhere on that floor if there are none
        Set<BlockPos> spots = new LinkedHashSet<>();
        List<BlockPos> any = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(b.minX() + 3, b.minY() + 1, b.minZ() + 3, b.maxX() - 3, b.minY() + 1, b.maxZ() - 3)) {
            if (Seats.at(level, p) != null) for (Direction d : Direction.Plane.HORIZONTAL) if (room(level, p.relative(d))) spots.add(p.relative(d).immutable());
            if (room(level, p) && !level.canSeeSky(p)) any.add(p.immutable());
        }
        List<BlockPos> use = new ArrayList<>(spots.isEmpty() ? any : spots);
        if (use.isEmpty()) return;
        Collections.shuffle(use, new Random(random.nextLong()));
        for (int i = 0; i < count; i++) SplinterwoodQuesting.GUILD_MEMBER.get().spawn(level, use.get(i % use.size()), MobSpawnType.STRUCTURE);
    }
    private static boolean room(Level level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
    }

    // ---- hands off

    private static boolean allowed(Entity who) { return who instanceof Player p && p.isCreative(); }
    private static void no(Player p, String why) { p.displayClientMessage(Component.translatable("message.splinterwood_questing.hall." + why), true); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void dig(PlayerEvent.BreakSpeed e) { if (!allowed(e.getEntity()) && e.getPosition().isPresent() && inside(e.getEntity().level(), e.getPosition().get())) e.setCanceled(true); }

    @SubscribeEvent
    static void hit(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && e.getLevel().isClientSide && !allowed(e.getEntity()) && inside(e.getLevel(), e.getPos())) no(e.getEntity(), "break");
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void broken(BlockEvent.BreakEvent e) { if (!allowed(e.getPlayer()) && inside(e.getPlayer().level(), e.getPos())) e.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void placed(BlockEvent.EntityPlaceEvent e) { if (e.getEntity() != null && !allowed(e.getEntity()) && inside(e.getEntity().level(), e.getPos())) e.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void bucket(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getItemStack().getItem() instanceof BucketItem) || allowed(e.getEntity()) || !(e.getEntity().pick(e.getEntity().blockInteractionRange() + 1, 1, true) instanceof BlockHitResult h)) return;
        if (inside(e.getLevel(), h.getBlockPos()) || inside(e.getLevel(), h.getBlockPos().relative(h.getDirection()))) e.setCanceled(true);
    }

    /** doors, chairs and the job board still work. Chests don't, until you can steal. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void use(PlayerInteractEvent.RightClickBlock e) {
        Level level = e.getLevel();
        if (allowed(e.getEntity()) || !inside(level, e.getPos()) && !inside(level, e.getPos().relative(e.getHitVec().getDirection()))) return;
        e.setUseItem(TriState.FALSE);
        if (!inside(level, e.getPos())) return;
        BlockState s = level.getBlockState(e.getPos());
        if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock || s.getBlock() instanceof ButtonBlock || s.getBlock() instanceof LeverBlock
                || s.getBlock() instanceof JobBoardBlock || Seats.at(level, e.getPos()) != null) return;
        e.setUseBlock(TriState.FALSE);
        if (level.isClientSide && level.getBlockEntity(e.getPos()) instanceof Container) no(e.getEntity(), "take");
    }

    private static boolean decoration(Entity e) { return e instanceof ArmorStand || e instanceof BlockAttachedEntity; }

    @SubscribeEvent
    static void touch(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!decoration(e.getTarget()) || allowed(e.getEntity()) || !inside(e.getLevel(), e.getTarget().blockPosition())) return;
        e.setCanceled(true);
        if (e.getLevel().isClientSide) no(e.getEntity(), "take");
    }
    @SubscribeEvent
    static void touch(PlayerInteractEvent.EntityInteract e) { if (decoration(e.getTarget()) && !allowed(e.getEntity()) && inside(e.getLevel(), e.getTarget().blockPosition())) e.setCanceled(true); }
    @SubscribeEvent
    static void attack(AttackEntityEvent e) { if (decoration(e.getTarget()) && !allowed(e.getEntity()) && inside(e.getEntity().level(), e.getTarget().blockPosition())) e.setCanceled(true); }
    @SubscribeEvent
    static void hurt(EntityInvulnerabilityCheckEvent e) { if (decoration(e.getEntity()) && !allowed(e.getSource().getEntity()) && inside(e.getEntity().level(), e.getEntity().blockPosition())) e.setInvulnerable(true); }

    @SubscribeEvent
    static void explode(ExplosionEvent.Detonate e) { e.getAffectedBlocks().removeIf(p -> inside(e.getLevel(), p)); }
    @SubscribeEvent
    static void grief(EntityMobGriefingEvent e) { if (e.getEntity() != null && inside(e.getEntity().level(), e.getEntity().blockPosition())) e.setCanGrief(false); }
    @SubscribeEvent
    static void piston(PistonEvent.Pre e) { if (e.getLevel() instanceof Level l && (inside(l, e.getPos()) || inside(l, e.getFaceOffsetPos()))) e.setCanceled(true); }
    /** lightning is only for show here, and fire (FireBlockMixin) doesn't spread */
    @SubscribeEvent
    static void lightning(EntityJoinLevelEvent e) { if (e.getEntity() instanceof LightningBolt b && inside(e.getLevel(), b.blockPosition().below())) b.setVisualOnly(true); }

    private Halls() {}
}

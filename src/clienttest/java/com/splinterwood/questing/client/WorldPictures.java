package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.npc.GuildMember;
import com.splinterwood.questing.npc.Person;
import com.splinterwood.questing.world.GuildHall;
import com.splinterwood.questing.world.Halls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** GitHub only: looks for guild halls in a normal world, visits them and tries to wreck one */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID, value = Dist.CLIENT)
public final class WorldPictures {
    private static final boolean ON = "world".equals(System.getenv("SPLINTERWOOD_PICTURES"));
    private static boolean creating;
    private static int t;
    private static final List<BlockPos> FOUND = new ArrayList<>();
    private static BlockPos hall;

    private static void server(Consumer<ServerPlayer> what) {
        var sv = Minecraft.getInstance().getSingleplayerServer();
        sv.execute(() -> { try { what.accept(sv.getPlayerList().getPlayers().getFirst()); } catch (Throwable e) { System.out.println("TEST FAILED " + e); e.printStackTrace(); } });
    }
    private static void say(String s) { System.out.println("TEST world " + s); }
    private static void picture(String name) { Screenshot.grab(Minecraft.getInstance().gameDirectory, name + ".png", Minecraft.getInstance().getMainRenderTarget(), c -> {}); }
    private static void look(double x, double y, double z, double tx, double ty, double tz) {
        server(p -> { double dx = tx - x, dy = ty - y, dz = tz - z;
            p.connection.teleport(hall.getX() + x, hall.getY() + y - 1.62, hall.getZ() + z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))); });
    }
    private static AABB box() { return new AABB(hall.getX() - 8, hall.getY() - 8, hall.getZ() - 8, hall.getX() + 48, hall.getY() + 48, hall.getZ() + 48); }
    private static List<GuildMember> members(ServerPlayer p) { return p.serverLevel().getEntitiesOfClass(GuildMember.class, box()); }
    private static void who(ServerPlayer p) {
        say("members " + members(p).size() + " seated " + members(p).stream().filter(GuildMember::isSeated).count() + " " + members(p).stream().map(m -> m.getName().getString() + String.format(" %.0f %.1f %.0f", m.getX() - hall.getX(), m.getY() - hall.getY(), m.getZ() - hall.getZ())).toList());
        var all = new java.util.TreeMap<String, Integer>();
        for (Entity e : p.serverLevel().getEntities(p, box())) all.merge(e.getType().toShortString(), 1, Integer::sum);
        say("everybody " + all);
        for (var i : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box())) say("on the floor " + i.getItem() + " " + i.blockPosition().subtract(hall));
        for (var i : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.BlockAttachedEntity.class, box())) say("painting " + i.position().subtract(hall.getX(), hall.getY(), hall.getZ()) + " hangs in " + i.getPos().subtract(hall));
        for (Person x : p.serverLevel().getEntitiesOfClass(Person.class, box())) say(x.getName().getString() + String.format(" %.1f %.2f %.1f", x.getX() - hall.getX(), x.getY() - hall.getY(), x.getZ() - hall.getZ()) + " seated " + x.isSeated());
    }
    /** how the hall in the world differs from the saved one */
    private static String compare(ServerLevel level) {
        var t = level.getStructureManager().get(GuildHall.TEMPLATE).get();
        var set = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
        int wrong = 0, all = 0; var what = new java.util.TreeMap<String, Integer>();
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) for (var i : t.filterBlocks(hall, set, block)) {
            if (i.state().isAir()) continue;
            all++;
            var now = level.getBlockState(i.pos());
            if (!now.is(i.state().getBlock())) { wrong++; what.merge(i.state().getBlock().getDescriptionId() + ">" + now.getBlock().getDescriptionId(), 1, Integer::sum); }
        }
        return wrong + " of " + all + " blocks different " + what;
    }

    private static void visit(Minecraft mc, int which, int at) {
        switch (at) {
            case 0 -> server(p -> { hall = FOUND.get(which); p.connection.teleport(hall.getX() + 20, hall.getY() + 45, hall.getZ() + 20, 0, 90); });
            case 400 -> server(p -> {
                var near = Halls.near(p.serverLevel(), new BlockPos(hall.getX() + 20, hall.getY() + 3, hall.getZ() + 20), 24);
                say("hall " + which + " box " + near); if (!near.isEmpty()) hall = new BlockPos(near.getFirst().minX(), near.getFirst().minY(), near.getFirst().minZ());
                p.connection.teleport(hall.getX() + 20, hall.getY() + 30, hall.getZ() + 20, 0, 90); });
            case 480 -> look(-22, 26, -22, 20, 6, 20);
            case 560 -> { picture("w" + which + "_a"); look(62, 24, -20, 20, 6, 16); }
            case 620 -> { picture("w" + which + "_b"); look(60, 20, 62, 20, 6, 20); }
            case 680 -> { picture("w" + which + "_c"); look(36, 2.7, 7.5, 24, 2.5, 7.5); }
            case 730 -> { picture("w" + which + "_d"); look(20, 3.5, 12, 13, 1.5, 26); }
            case 770 -> { picture("w" + which + "_e"); server(p -> { who(p); say(compare(p.serverLevel())); }); }
            default -> {}
        }
    }
    private static String at(ServerPlayer p, BlockPos b) { return p.serverLevel().getBlockState(b).getBlock().getDescriptionId(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON) return;
        if (mc.player == null) {
            if (creating || mc.getOverlay() != null || mc.screen == null) return;
            creating = true;
            mc.options.renderDistance().set(6);
            mc.createWorldOpenFlows().createFreshLevel("world", new LevelSettings("world", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(20270101, true, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (t == 0 && !(mc.screen instanceof ClassScreen)) return;
        mc.getToasts().clear();
        ++t;
        if (t >= 100 && t < 900) visit(mc, 0, t - 100);
        if (t >= 1600 && t < 2400) visit(mc, 1, t - 1600);
        if (t >= 2400 && t < 3200) visit(mc, 2, t - 2400);
        switch (t) {
            case 10 -> { for (var c : mc.screen.children()) if (c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().startsWith("Begin")) { b.onPress(); break; } }
            case 20 -> { mc.setScreen(null); mc.options.hideGui = true; for (String c : new String[] {"gamerule sendCommandFeedback false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "time set noon", "gamemode spectator"}) mc.player.connection.sendCommand(c); }
            case 30 -> server(p -> {
                ServerLevel l = p.serverLevel();
                var s = HolderSet.direct(l.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(GuildHall.KEY));
                for (int[] o : new int[][] {{0, 0}, {4000, 0}, {0, 4000}, {-4000, -4000}, {8000, 8000}}) {
                    long ms = System.currentTimeMillis(); BlockPos from = new BlockPos(o[0], 64, o[1]);
                    var f = l.getChunkSource().getGenerator().findNearestMapStructure(l, s, from, 100, false);
                    say("from " + from + ": " + (f == null ? "NONE" : f.getFirst() + " away " + (int) Math.sqrt(f.getFirst().atY(64).distSqr(from))) + " in " + (System.currentTimeMillis() - ms) + " ms");
                    if (f == null || FOUND.contains(f.getFirst())) continue;
                    var chunk = l.getChunk(f.getFirst().getX() >> 4, f.getFirst().getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS);
                    FOUND.add(chunk.getStartForStructure(s.get(0).value()).getBoundingBox().getCenter().offset(-20, -20, -20));
                } });
            // ---- trying to wreck it
            case 900 -> look(28, 10.6, 30, 31.5, 10, 34.5);
            case 930 -> { picture("x_office"); look(20, 11.2, 31, 6, 10.5, 26); }
            case 960 -> { picture("x_stand"); server(p -> {
                ServerLevel l = p.serverLevel(); p.setGameMode(GameType.SURVIVAL); p.setInvulnerable(true); p.connection.teleport(hall.getX() + 22.5, hall.getY() + 1, hall.getZ() + 13.5, 0, 0);
                BlockPos floor = hall.offset(22, 0, 13), desk = hall.offset(30, 9, 33), free = hall.offset(22, 1, 15);
                say("survival breaks " + at(p, floor) + ": " + p.gameMode.destroyBlock(floor) + ", now " + at(p, floor));
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 5));
                p.gameMode.useItemOn(p, l, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(free.below()), Direction.UP, free.below(), false)); say("placed dirt: " + at(p, free));
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
                p.gameMode.useItemOn(p, l, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(free.below()), Direction.UP, free.below(), false)); say("fire: " + at(p, free));
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.gameMode.useItemOn(p, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(desk), Direction.NORTH, desk, false)); say("desk open: " + (p.containerMenu != p.inventoryMenu));
                BlockPos board = hall.offset(20, 2, 3);
                p.connection.teleport(hall.getX() + 20.5, hall.getY() + 1, hall.getZ() + 5.5, 180, 0);
                p.gameMode.useItemOn(p, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(board), Direction.SOUTH, board, false));
                ArmorStand a = l.getEntitiesOfClass(ArmorStand.class, box()).getFirst(); p.attack(a); a.hurt(p.damageSources().playerAttack(p), 50); p.interactOn(a, InteractionHand.MAIN_HAND); say("armor stand alive " + a.isAlive() + " wearing " + a.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST) + " in hand " + p.getMainHandItem());
                String before = compare(l); l.explode(null, hall.getX() + 22, hall.getY() + 2, hall.getZ() + 8, 6, true, Level.ExplosionInteraction.TNT); say("before TNT " + before + " after " + compare(l));
                l.setBlockAndUpdate(hall.offset(22, 1, 12), Blocks.FIRE.defaultBlockState());
            }); }
            case 978 -> say("screen after the board " + mc.screen);
            case 980 -> { mc.setScreen(null); mc.options.hideGui = false; say("halls on my screen " + Halls.shown); var b = hall.offset(20, 0, 5); say("dig speed here " + mc.level.getBlockState(b).getDestroyProgress(mc.player, mc.level, b)); mc.gameMode.startDestroyBlock(b, Direction.UP); }
            case 984 -> { picture("x_dig"); mc.gameMode.stopDestroyBlock(); mc.options.hideGui = true; }
            case 1050 -> server(p -> { /* as if something had grown in */ var l = p.serverLevel(); for (int i = 0; i < 4; i++) { l.setBlockAndUpdate(hall.offset(21 + i, 2, 13), Blocks.OAK_LEAVES.defaultBlockState()); l.setBlockAndUpdate(hall.offset(21 + i, 0, 13), Blocks.STONE.defaultBlockState()); }
                try { var m = Halls.class.getDeclaredMethod("tidy", ServerLevel.class, net.minecraft.world.level.levelgen.structure.BoundingBox.class); m.setAccessible(true); long ms = System.nanoTime(); m.invoke(null, l, Halls.shown.getFirst()); say("tidied in " + (System.nanoTime() - ms) / 1000000 + " ms: " + at(p, hall.offset(22, 2, 13)) + " " + at(p, hall.offset(22, 0, 13))); } catch (Exception x) { say("FAILED " + x); } });
            case 1060 -> server(p -> { say("fire now: " + at(p, hall.offset(22, 1, 12)) + " " + compare(p.serverLevel()));
                var ms = members(p); int n = ms.size(); ms.stream().limit(3).forEach(Entity::discard); say("three people gone: " + n + " to " + (n - 3)); p.serverLevel().setDayTime(30000); });
            case 1100 -> server(p -> { say("next day " + members(p).size()); p.serverLevel().setDayTime(54000); });
            case 1140 -> server(p -> { say("day after " + members(p).size()); p.serverLevel().setDayTime(66000); });
            case 1200 -> server(p -> { say("third day " + members(p).size()); p.serverLevel().setDayTime(18000); p.setGameMode(GameType.SPECTATOR); });
            case 1230 -> look(-22, 20, 20, 20, 6, 20);
            case 1290 -> { picture("x_night"); server(p -> { who(p); p.serverLevel().setDayTime(6000); }); }
            case 3200 -> { System.out.println("PICTURES_DONE"); mc.stop(); }
            default -> {}
        }
    }

    private WorldPictures() {}
}

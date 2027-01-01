package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.character.CharacterData;
import com.splinterwood.questing.jobs.GuildRecord;
import com.splinterwood.questing.jobs.Job;
import com.splinterwood.questing.jobs.Jobs;
import com.splinterwood.questing.npc.Receptionist;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.function.Consumer;

/** GitHub only: does one job of each kind and takes pictures */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID, value = Dist.CLIENT)
public final class JobPictures {
    private static final boolean ON = "jobs".equals(System.getenv("SPLINTERWOOD_PICTURES"));
    private static boolean creating;
    private static int t;
    private static BlockPos hall, board;
    private static Receptionist hilda;

    private static void server(Consumer<ServerPlayer> what) {
        var sv = Minecraft.getInstance().getSingleplayerServer();
        sv.execute(() -> { try { what.accept(sv.getPlayerList().getPlayers().getFirst()); } catch (Throwable e) { System.out.println("TEST FAILED " + e); e.printStackTrace(); } });
    }
    private static void say(String s) { System.out.println("TEST jobs " + s); }
    private static void picture(String name) { Screenshot.grab(Minecraft.getInstance().gameDirectory, name + ".png", Minecraft.getInstance().getMainRenderTarget(), c -> {}); }
    private static GuildRecord guild(ServerPlayer p) { return CharacterData.of(p).guild; }
    private static Job taken(ServerPlayer p, Job.Kind k) { return guild(p).taken.stream().filter(j -> j.kind() == k).findFirst().orElse(null); }
    private static void stand(ServerPlayer p, Vec3 at, Vec3 look) {
        Vec3 d = look.subtract(at.add(0, 1.62, 0));
        p.connection.teleport(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }
    private static void atDesk(ServerPlayer p) { stand(p, hilda.position().add(0, 0.2, -3.2), hilda.getEyePosition()); }
    private static void click(ServerPlayer p) { p.level().getBlockState(board).useWithoutItem(p.level(), p, new BlockHitResult(Vec3.atCenterOf(board), Direction.SOUTH, board, false)); }
    private static void press(String text) {
        var screen = Minecraft.getInstance().screen;
        if (screen != null) for (var c : screen.children()) if (c instanceof Button b && b.active && b.getMessage().getString().startsWith(text)) { b.onPress(); say("pressed " + text); return; }
        say("COULD NOT PRESS " + text + " on " + screen);
    }
    private static String money(ServerPlayer p) { return CharacterData.of(p).money + " points " + guild(p).points + " " + guild(p).rank() + " taken " + guild(p).taken.size() + " xp " + CharacterData.of(p).progress().level + ":" + CharacterData.of(p).progress().xp; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON) return;
        if (mc.player == null) {
            if (creating || mc.getOverlay() != null || mc.screen == null) return;
            creating = true;
            mc.createWorldOpenFlows().createFreshLevel("jobs", new LevelSettings("jobs", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, true, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (t == 0 && !(mc.screen instanceof ClassScreen)) return;
        mc.getToasts().clear();
        switch (++t) {
            case 10 -> press("Begin");
            case 20 -> { mc.setScreen(null); for (String c : new String[] {"gamerule sendCommandFeedback false", "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set noon"}) mc.player.connection.sendCommand(c); }
            case 30 -> server(p -> {
                hall = p.blockPosition().offset(-20, -1, -20);
                p.serverLevel().getStructureManager().get(SplinterwoodQuesting.id("guild_hall_test")).get().placeInWorld(p.serverLevel(), hall, hall, new StructurePlaceSettings(), p.getRandom(), 2);
                int z = 0;
                while (z < 15 && !(p.level().getBlockState(hall.offset(19, 2, z)).isSolid() && p.level().getBlockState(hall.offset(19, 2, z + 1)).isAir() && p.level().getBlockState(hall.offset(19, 2, z + 2)).isAir())) z++;
                board = hall.offset(19, 2, z + 1);
                for (int i = 0; i < 2; i++) p.level().setBlockAndUpdate(board.east(i), SplinterwoodQuesting.JOB_BOARD.get().defaultBlockState().setValue(com.splinterwood.questing.jobs.JobBoardBlock.FACING, Direction.SOUTH));
                hilda = SplinterwoodQuesting.RECEPTIONIST.get().create(p.serverLevel());
                hilda.moveTo(hall.getX() + 11.5, hall.getY() + 1, hall.getZ() + 34.5, 180, 0);
                hilda.finalizeSpawn(p.serverLevel(), p.serverLevel().getCurrentDifficultyAt(hilda.blockPosition()), MobSpawnType.COMMAND, null);
                p.serverLevel().addFreshEntity(hilda);
                p.setGameMode(GameType.SURVIVAL);
                stand(p, Vec3.atBottomCenterOf(board).add(0.5, -1, 2.6), Vec3.atCenterOf(board).add(0.5, 0, 0));
            });
            case 70 -> picture("j_0_board");
            case 72 -> server(p -> { long at = System.nanoTime(); click(p); say("opened in " + (System.nanoTime() - at) / 1000000 + " ms"); guild(p).offers.forEach(j -> say("offer " + j)); });
            case 84 -> { picture("j_1_offers"); press("Take job"); }
            case 90 -> server(p -> { say("took " + guild(p).taken); for (Job.Kind k : Job.Kind.values()) if (taken(p, k) == null) guild(p).offers.stream().filter(j -> j.kind() == k).findFirst().ifPresent(j -> Jobs.choose(p, 0, j.id()));
                say("taken " + guild(p).taken.size() + " packages " + p.getInventory().countItem(SplinterwoodQuesting.PACKAGE.get())); guild(p).offers.stream().findFirst().ifPresent(j -> Jobs.choose(p, 0, j.id())); say("a fourth one: taken " + guild(p).taken.size()); });
            case 100 -> { picture("j_2_taken"); mc.setScreen(null); server(p -> atDesk(p)); }
            case 110 -> server(p -> { Job k = taken(p, Job.Kind.KILL); // the turn in must not work yet
                p.interactOn(hilda, InteractionHand.MAIN_HAND); Jobs.choose(p, 1, k.id()); say("turned in too early: taken " + guild(p).taken.size()); });
            case 120 -> { picture("j_3_desk_working"); mc.setScreen(null); server(p -> {
                Job k = taken(p, Job.Kind.KILL), g = taken(p, Job.Kind.GATHER);
                var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(k.what()));
                for (int i = 0; i < k.count() - 1; i++) { LivingEntity m = (LivingEntity) type.create(p.serverLevel()); m.moveTo(p.getX() + 2, p.getY(), p.getZ() - 2); p.serverLevel().addFreshEntity(m); m.hurt(p.damageSources().playerAttack(p), 1000); }
                say("hunt " + taken(p, Job.Kind.KILL).done() + " of " + k.count());
                p.getInventory().add(new ItemStack(Jobs.item(g), g.count() + 3)); }); }
            case 130 -> { picture("j_4_tracker"); server(p -> { Job k = taken(p, Job.Kind.KILL); LivingEntity m = (LivingEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(k.what())).create(p.serverLevel());
                m.moveTo(p.getX() + 2, p.getY(), p.getZ() - 2); p.serverLevel().addFreshEntity(m); m.hurt(p.damageSources().playerAttack(p), 1000); atDesk(p); }); }
            case 140 -> server(p -> { say("before pay " + money(p)); p.interactOn(hilda, InteractionHand.MAIN_HAND); });
            case 150 -> { picture("j_5_desk_ready"); press("Turn in"); }
            case 156 -> press("Turn in");
            case 162 -> server(p -> say("after pay " + money(p) + " leftover " + p.getInventory().items.stream().filter(s -> !s.isEmpty()).map(Object::toString).toList()));
            case 164 -> mc.setScreen(null);
            case 166 -> picture("j_6_paid");
            case 180 -> server(p -> { Job d = taken(p, Job.Kind.DELIVER); if (d == null) { say("NO DELIVERY"); return; } BlockPos v = d.to().get().pos(); say("village " + v); stand(p, new Vec3(v.getX() + 50, p.getY() + 1, v.getZ()), new Vec3(v.getX(), p.getY() + 2, v.getZ())); });
            case 190 -> picture("j_7_way");
            case 260 -> server(p -> { Job d = taken(p, Job.Kind.DELIVER); say("person " + d.person()); if (d.person().isEmpty()) return;
                Villager v = (Villager) p.serverLevel().getEntity(d.person().get()); say("villager " + v.getName().getString() + " glowing " + v.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)); Vec3 f = v.position().add(4, 0.5, 1); stand(p, f, v.getEyePosition()); });
            case 275 -> picture("j_8_villager");
            case 276 -> server(p -> { Job d = taken(p, Job.Kind.DELIVER); Villager v = (Villager) p.serverLevel().getEntity(d.person().get()); p.interactOn(v, InteractionHand.MAIN_HAND);
                say("delivered " + taken(p, Job.Kind.DELIVER).done() + " packages left " + p.getInventory().countItem(SplinterwoodQuesting.PACKAGE.get()) + " screen shut " + (p.containerMenu == p.inventoryMenu)); });
            case 284 -> picture("j_9_delivered");
            case 290 -> server(p -> { Jobs.addPoints(p, 5); p.connection.teleport(hall.getX() + 11.5, hall.getY() + 1, hall.getZ() + 31, 0, 0); });
            case 350 -> server(p -> { hilda = p.serverLevel().getEntitiesOfClass(Receptionist.class, p.getBoundingBox().inflate(20)).getFirst(); atDesk(p); p.interactOn(hilda, InteractionHand.MAIN_HAND); });
            case 360 -> press("Turn in");
            case 366 -> mc.setScreen(null);
            case 376 -> { picture("j_A_rank_up"); server(p -> say("rank up " + money(p))); }
            case 390 -> server(p -> { // every rank's board
                stand(p, Vec3.atBottomCenterOf(board).add(0.5, -1, 2.6), Vec3.atCenterOf(board));
                for (int i = 0; i < 9; i++) {
                    if (i == 3) Jobs.addPoints(p, 24 - guild(p).points); else if (i == 6) Jobs.addPoints(p, 60 - guild(p).points); else Jobs.refresh(p);
                    long at = System.nanoTime(); click(p);
                    for (Job j : guild(p).offers) { ResourceLocation id = j.what().isEmpty() ? null : ResourceLocation.parse(j.what());
                        if (id != null && !(j.kind() == Job.Kind.KILL ? BuiltInRegistries.ENTITY_TYPE.containsKey(id) : BuiltInRegistries.ITEM.containsKey(id))) say("UNKNOWN " + id); if (j.rank().ordinal() > guild(p).rank().ordinal()) say("TOO HARD " + j); }
                    say("rank " + guild(p).rank() + " in " + (System.nanoTime() - at) / 1000000 + " ms: " + guild(p).offers.stream().map(j -> j.kind() + " " + j.what().replace("minecraft:", "") + "x" + j.count() + " " + j.rank() + " " + j.pay() + j.to().map(v -> " far " + (int) Math.sqrt(v.pos().distSqr(board))).orElse("")).toList());
                }
                var saved = CharacterData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, CharacterData.of(p)).getOrThrow();
                say("saved and loaded the same: " + CharacterData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow().guild.offers.equals(guild(p).offers));
                guild(p).offers.stream().filter(j -> j.kind() == Job.Kind.DELIVER).findFirst().ifPresent(j -> { Jobs.choose(p, 0, j.id()); int had = p.getInventory().countItem(SplinterwoodQuesting.PACKAGE.get()); Jobs.choose(p, 2, j.id()); say("gave up: packages " + had + " to " + p.getInventory().countItem(SplinterwoodQuesting.PACKAGE.get()) + ", taken " + guild(p).taken.size()); });
            });
            case 420 -> picture("j_B_amber");
            case 426 -> { System.out.println("PICTURES_DONE"); mc.stop(); }
            default -> {}
        }
    }

    private JobPictures() {}
}

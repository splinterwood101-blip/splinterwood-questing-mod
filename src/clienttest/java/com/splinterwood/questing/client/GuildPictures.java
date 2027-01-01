package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.npc.GuildMember;
import com.splinterwood.questing.npc.Receptionist;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.List;
import java.util.function.Consumer;

/** GitHub only: fills the guild hall with its people and takes pictures */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID, value = Dist.CLIENT)
public final class GuildPictures {
    private static final boolean ON = "guild".equals(System.getenv("SPLINTERWOOD_PICTURES"));
    private static boolean creating;
    private static int t;
    private static BlockPos hall;
    private static Receptionist hilda;
    private static GuildMember one;
    private static Mob husk;

    private static void server(Consumer<ServerPlayer> what) {
        var sv = Minecraft.getInstance().getSingleplayerServer();
        sv.execute(() -> { try { what.accept(sv.getPlayerList().getPlayers().getFirst()); } catch (Throwable e) { System.out.println("TEST FAILED " + e); e.printStackTrace(); } });
    }
    private static void say(String s) { System.out.println("TEST guild " + s); }
    private static void picture(String name) { Screenshot.grab(Minecraft.getInstance().gameDirectory, name + ".png", Minecraft.getInstance().getMainRenderTarget(), c -> {}); }
    private static List<GuildMember> members(ServerPlayer p) { return p.serverLevel().getEntitiesOfClass(GuildMember.class, p.getBoundingBox().inflate(100)); }
    /** stand in the hall (its own coordinates) and look at a spot */
    private static void look(double x, double y, double z, double tx, double ty, double tz) {
        server(p -> { double dx = tx - x, dy = ty - y, dz = tz - z;
            p.connection.teleport(hall.getX() + x, hall.getY() + y - 1.62, hall.getZ() + z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))); });
    }
    private static <T extends Mob> T spawn(ServerPlayer p, EntityType<T> type, double x, double z, float yaw) {
        T m = type.create(p.serverLevel());
        m.moveTo(hall.getX() + x, hall.getY() + 1, hall.getZ() + z, yaw, 0);
        m.finalizeSpawn(p.serverLevel(), p.serverLevel().getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.COMMAND, null);
        m.setYRot(yaw); m.yBodyRot = m.yHeadRot = yaw;
        p.serverLevel().addFreshEntity(m);
        return m;
    }
    private static String about(GuildMember m) {
        return m.getName().getString() + " " + (m.isFemale() ? "f" : "m") + " " + m.hair() + " seated " + m.isSeated() + " " + m.doing() + " at " + String.format("%.1f %.2f %.1f", m.getX() - hall.getX(), m.getY() - hall.getY(), m.getZ() - hall.getZ())
                + " on " + p(m) + " hand " + m.getMainHandItem() + " head " + m.getItemBySlot(EquipmentSlot.HEAD) + " bag " + m.bag.getItems().stream().filter(i -> !i.isEmpty()).toList();
    }
    private static String p(GuildMember m) { return m.level().getBlockState(BlockPos.containing(m.getX(), m.getY() + 0.65, m.getZ())).getBlock().toString(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON) return;
        if (mc.player == null) {
            if (creating || mc.getOverlay() != null || mc.screen == null) return;
            creating = true;
            mc.createWorldOpenFlows().createFreshLevel("guild", new LevelSettings("guild", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (t == 0 && !(mc.screen instanceof ClassScreen)) return;
        mc.getToasts().clear();
        switch (++t) {
            case 10 -> { for (var c : mc.screen.children()) if (c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().startsWith("Begin")) { b.onPress(); break; } }
            case 20 -> { mc.setScreen(null); for (String c : new String[] {"gamerule sendCommandFeedback false", "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set noon", "gamemode spectator"}) mc.player.connection.sendCommand(c); }
            case 30 -> server(p -> {
                hall = p.blockPosition().offset(-20, -1, -20);
                var made = p.serverLevel().getStructureManager().get(SplinterwoodQuesting.id("guild_hall_test"));
                say("hall found " + made.isPresent());
                made.get().placeInWorld(p.serverLevel(), hall, hall, new StructurePlaceSettings(), p.getRandom(), 2);
                int[] n = new int[2];
                for (BlockPos b : BlockPos.betweenClosed(hall, hall.offset(39, 39, 39))) { String id = p.serverLevel().getBlockState(b).getBlock().toString(); if (id.contains("handcrafted")) n[0]++; if (id.contains("brewery")) n[1]++; }
                say("handcrafted blocks " + n[0] + " brewery blocks " + n[1]);
            });
            case 60 -> look(20, 3.5, 12, 13, 1.5, 26);
            case 100 -> server(p -> { hilda = spawn(p, SplinterwoodQuesting.RECEPTIONIST.get(), 11.5, 34.5, 180);
                for (int i = 0; i < 12; i++) spawn(p, SplinterwoodQuesting.GUILD_MEMBER.get(), 8 + i * 1.5, i % 2 == 0 ? 23 : 30.5, 0);
                members(p).forEach(m -> say("new " + about(m))); });
            case 112 -> picture("g_0_arrive");
            case 500 -> server(p -> { members(p).forEach(m -> say("later " + about(m))); say("seated " + members(p).stream().filter(GuildMember::isSeated).count() + " of " + members(p).size()); });
            case 501 -> { mc.options.hideGui = true; look(20, 3.5, 12, 13, 1.5, 26); }
            case 520 -> { picture("g_1_tables"); look(7.5, 2.6, 23.5, 13, 1.5, 27); }
            case 525 -> mc.level.getEntitiesOfClass(GuildMember.class, mc.player.getBoundingBox().inflate(60), GuildMember::isSeated).forEach(m ->
                    say(String.format("arms of %s: swing %.4f to %.4f", m.getName().getString(), m.walkAnimation.speed(0), m.walkAnimation.speed(1))));
            case 530 -> server(p -> say("before the fight, on furniture " + members(p).stream().filter(m -> !m.isSeated() && m.getY() > hall.getY() + 1.4).count()));
            case 540 -> { picture("g_2_close"); look(22, 3, 23, 31, 1.6, 26); }
            case 560 -> { picture("g_3_bar"); look(11.5, 2.5, 28.9, 11.5, 2, 34); }
            case 580, 760, 820, 880, 940 -> { int i = List.of(580, 760, 820, 880, 940).indexOf(t); if (i > 0) server(p -> hilda.play(Receptionist.Act.values()[i])); else picture("g_4_hilda"); }
            case 770, 774, 830, 836, 890, 896, 950, 956 -> picture("h_" + t);
            case 600, 660, 700, 720 -> { int i = List.of(600, 660, 700, 720).indexOf(t); server(p -> { var m = members(p).stream().filter(GuildMember::isSeated).skip(i < 2 ? 0 : i).findFirst().get(); if (i != 1) m.have(i != 2); say("close up " + about(m));
                var f = m.position().add(net.minecraft.world.phys.Vec3.directionFromRotation(0, m.getYRot() + (i == 3 ? 20 : 35)).scale(1.9)); var to = m.position().add(0, 1.2, 0).subtract(f.add(0, 1.8, 0));
                p.connection.teleport(f.x, f.y + 1.8 - 1.62, f.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)))); }); }
            case 616, 622, 672, 674, 676, 678, 680, 714, 736 -> picture("m_" + t);
            case 745 -> look(11.5, 2.5, 31, 11.5, 2, 34.5);
            case 990 -> server(p -> { // leave and come back
                one = members(p).stream().filter(GuildMember::isSeated).findFirst().get(); say("before saving " + about(one));
                CompoundTag tag = new CompoundTag(); one.save(tag); one.discard();
                one = (GuildMember) EntityType.loadEntityRecursive(tag, p.serverLevel(), x -> x); p.serverLevel().addFreshEntity(one); });
            case 1000 -> server(p -> { say("after loading " + about(one)); husk = spawn(p, EntityType.HUSK, one.getX() - hall.getX() + 3, one.getZ() - hall.getZ() + 3, 0); one.hurt(p.damageSources().mobAttack(husk), 2); });
            case 1008 -> server(p -> { say("attacked " + about(one)); say("helping " + members(p).stream().filter(m -> m.getTarget() != null).count());
                p.connection.teleport(one.getX() + 4, one.getY() + 2, one.getZ() - 4, 45, 30); });
            case 1018 -> picture("g_5_fight");
            case 1100 -> server(p -> { say("husk alive " + husk.isAlive()); husk.discard(); });
            case 1500 -> server(p -> { members(p).forEach(m -> say("calm " + about(m))); say("calm: seated " + members(p).stream().filter(GuildMember::isSeated).count() + ", still armed " + members(p).stream().filter(m -> m.bag.getItem(1).isEmpty()).count() + ", on furniture " + members(p).stream().filter(m -> !m.isSeated() && m.getY() > hall.getY() + 1.4).count());
                p.setGameMode(GameType.CREATIVE); p.interactOn(one, InteractionHand.MAIN_HAND); p.interactOn(hilda, InteractionHand.MAIN_HAND); say("Hilda does " + hilda.act()); float h = hilda.getHealth(); hilda.hurt(p.damageSources().mobAttack(one), 5); say("Hilda hurt by a mob: " + (h - hilda.getHealth())); });
            case 1502 -> mc.options.hideGui = false;
            case 1506 -> { picture("g_6_chat"); mc.options.hideGui = true; server(p -> p.setGameMode(GameType.SPECTATOR)); look(62, 26, -14, 18, 9, 20); }
            case 1540 -> { picture("g_7_outside"); look(33, 11, 20, 31, 9.5, 33); }
            case 1560 -> { picture("g_8_office"); look(21, 11, 15, 6, 9.5, 6); }
            case 1580 -> picture("g_9_vault");
            case 1584 -> { System.out.println("PICTURES_DONE"); mc.stop(); }
            default -> {}
        }
    }

    private GuildPictures() {}
}

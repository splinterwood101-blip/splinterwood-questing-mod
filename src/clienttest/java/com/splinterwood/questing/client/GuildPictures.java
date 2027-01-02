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
    private static com.splinterwood.questing.npc.Person barty, golly, boss;
    private static <T extends Mob> T put(ServerPlayer p, EntityType<T> type, double x, double y, double z, float yaw) {
        T m = spawn(p, type, x, z, yaw);
        m.moveTo(hall.getX() + x, hall.getY() + y, hall.getZ() + z, yaw, 0); m.yBodyRot = m.yHeadRot = yaw;
        return m;
    }
    private static String purse(ServerPlayer p) { return com.splinterwood.questing.character.CharacterData.of(p).money + ""; }
    private static String has(ServerPlayer p) { var l = new java.util.ArrayList<String>(); for (int i = 0; i < 36; i++) if (!p.getInventory().getItem(i).isEmpty()) l.add(p.getInventory().getItem(i).toString()); return l.toString(); }
    private static GuildMember one;
    private static GuildMember two, three;
    private static Mob husk;
    private static void stand(ServerPlayer p, GuildMember m) { var f = m.position().add(net.minecraft.world.phys.Vec3.directionFromRotation(0, m.getYRot()).scale(2)); p.connection.teleport(f.x, f.y + 0.6, f.z, m.getYRot() + 180, 10); }
    private static void choose(ServerPlayer p, GuildMember m, String what) { com.splinterwood.questing.npc.Hiring.choose(p, m.getId(), com.splinterwood.questing.npc.Hiring.Choice.valueOf(what).ordinal()); }
    private static String hired(ServerPlayer p, GuildMember m) { return m.job() + " boss " + (m.boss() == p); }
    private static void press(String text) {
        var screen = Minecraft.getInstance().screen;
        if (screen != null) for (var c : screen.children()) if (c instanceof net.minecraft.client.gui.components.Button b && b.active && b.getMessage().getString().startsWith(text)) { b.onPress(); say("pressed " + text); return; }
        say("COULD NOT PRESS " + text + " on " + screen);
    }

    /** on the shop's i-th thing */
    private static void click(Minecraft mc, int i) {
        if (!(mc.screen instanceof PersonScreen s)) { say("NO SHOP SCREEN " + mc.screen); return; }
        int x = (s.width - 306) / 2 + 82, y = (s.height - 172) / 2 + 46;
        s.mouseClicked(x + i % 5 * 20 + 10, y + i / 5 * 20 + 10, 0);
    }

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
            case 1505 -> mc.options.hideGui = false;
            // ---- hiring
            case 1510 -> { mc.setScreen(null); server(p -> { p.setGameMode(GameType.SURVIVAL); one = members(p).stream().filter(GuildMember::isSeated).findFirst().get(); two = members(p).stream().filter(m -> m != one && m.isSeated()).findFirst().get();
                stand(p, one); say("price " + com.splinterwood.questing.npc.Hiring.price(p)); choose(p, one, "HIRE"); say("no money: " + hired(p, one)); p.interactOn(one, InteractionHand.MAIN_HAND); }); }
            case 1520 -> { picture("i_0_poor"); mc.setScreen(null); mc.player.connection.sendCommand("splinterwood coins 5000"); }
            case 1524 -> server(p -> p.interactOn(one, InteractionHand.MAIN_HAND));
            case 1534 -> { picture("i_1_hire"); press("Come with me"); }
            case 1540 -> server(p -> { say("hired " + hired(p, one) + " purse " + com.splinterwood.questing.character.CharacterData.of(p).money); p.interactOn(two, InteractionHand.MAIN_HAND);
                float h = one.getHealth(); one.hurt(p.damageSources().playerAttack(p), 5); say("you hit your friend: lost " + (h - one.getHealth()) + ", ally " + (com.splinterwood.questing.character.Allies.leader(one) == p)); stand(p, two); p.interactOn(two, InteractionHand.MAIN_HAND); });
            case 1550 -> { picture("i_2_swap"); mc.setScreen(null); server(p -> p.connection.teleport(hall.getX() + 31, hall.getY() + 1, hall.getZ() + 5, 180, 0)); } // outside the front door
            case 1560, 1600, 1640 -> server(p -> say("following: away " + String.format("%.1f", one.distanceTo(p)) + " " + about(one)));
            case 1642 -> server(p -> { p.connection.teleport(one.getX(), one.getY(), one.getZ() - 3, 0, 10); });
            case 1650 -> picture("i_3_outside");
            case 1652 -> server(p -> { husk = spawn(p, EntityType.HUSK, 34, 8, 0); husk.setHealth(20); husk.setTarget(p); });
            case 1664 -> { picture("i_4_fight"); server(p -> say("fighting: target " + one.getTarget() + " hand " + one.getMainHandItem())); }
            case 1760 -> server(p -> { say("husk alive " + husk.isAlive() + " friend health " + one.getHealth()); husk.discard(); one.setHealth(12); });
            case 1900 -> server(p -> { say("after a rest: health " + one.getHealth() + " hand " + one.getMainHandItem()); stand(p, one); p.interactOn(one, InteractionHand.MAIN_HAND); });
            case 1910 -> { picture("i_5_orders"); press("Wait here"); }
            case 1914 -> server(p -> p.connection.teleport(p.getX() + 12, p.getY(), p.getZ() - 4, 90, 0));
            case 1960 -> server(p -> { say("waiting: " + one.job() + " away " + String.format("%.1f", one.distanceTo(p))); stand(p, one); choose(p, one, "FOLLOW");
                CompoundTag tag = new CompoundTag(); one.save(tag); one.discard(); one = (GuildMember) EntityType.loadEntityRecursive(tag, p.serverLevel(), x -> x); p.serverLevel().addFreshEntity(one); });
            case 1970 -> server(p -> { say("after loading: " + hired(p, one)); p.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(p.server.getLevel(net.minecraft.world.level.Level.END), new net.minecraft.world.phys.Vec3(100.5, 50, 0.5), net.minecraft.world.phys.Vec3.ZERO, 0, 0, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
                for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) p.serverLevel().setBlockAndUpdate(new BlockPos(100 + dx, 49, dz), net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()); });
            case 2010 -> server(p -> { var m = (GuildMember) p.serverLevel().getEntity(one.getUUID()); say("in the End together: " + (m != null)); if (m != null) { one = m; stand(p, m); choose(p, m, "GO_HOME"); say("sent home " + m.job() + " companion " + com.splinterwood.questing.character.CharacterData.of(p).companion); } });
            case 2200 -> server(p -> p.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(p.server.overworld(), new net.minecraft.world.phys.Vec3(hall.getX() + 20.5, hall.getY() + 1, hall.getZ() + 12.5), net.minecraft.world.phys.Vec3.ZERO, 0, 0, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING)));
            case 2400 -> server(p -> { var m = (GuildMember) p.serverLevel().getEntity(one.getUUID()); say("back at the guild: " + (m == null ? "MISSING" : m.job() + " " + about(m)));
                two = members(p).stream().filter(x -> !x.getUUID().equals(one.getUUID()) && x.isSeated()).findFirst().get(); stand(p, two); choose(p, two, "HIRE"); say("second hired " + hired(p, two));
                three = members(p).stream().filter(x -> x != two && x.isSeated()).findFirst().get(); stand(p, three); choose(p, three, "HIRE"); say("third hired " + hired(p, three)); });
            case 2430 -> server(p -> say("second let go: " + two.job()));
            case 2480 -> server(p -> { say("second is home: " + two.job() + " " + about(two)); three.hurt(p.damageSources().genericKill(), 1000); say("third died, companion " + com.splinterwood.questing.character.CharacterData.of(p).companion); });
            case 2490 -> picture("i_6_died");
            // ---- the bar keeper, Golly and the guild master
            case 2500 -> server(p -> { p.setGameMode(GameType.SPECTATOR);
                barty = put(p, SplinterwoodQuesting.BARKEEP.get(), 33.6, 1, 25.5, 90); golly = put(p, SplinterwoodQuesting.GOLLY.get(), 16.5, 9.1, 29.5, 180); boss = put(p, SplinterwoodQuesting.GUILD_MASTER.get(), 31.5, 9.6, 34.5, 180);
                for (var shop : com.splinterwood.questing.npc.Shop.values()) say(shop + " sells " + shop.wares().size() + ": " + shop.wares().stream().map(w -> w.item() + "=" + w.price()).toList()); });
            case 2502 -> { mc.setScreen(null); mc.options.hideGui = true; look(33.5, 2.9, 22.9, 33.6, 2, 25.5); }
            case 2560 -> { picture("p_barty_1"); server(p -> barty.play(com.splinterwood.questing.npc.Barkeep.Act.CHEERS)); }
            case 2575 -> { picture("p_barty_2"); server(p -> barty.play(com.splinterwood.questing.npc.Barkeep.Act.LAUGH)); }
            case 2590 -> { picture("p_barty_3"); look(15.6, 10.6, 27.6, 16.5, 10, 29.5); }
            case 2604 -> picture("p_golly_1"); // waving
            case 2650 -> { picture("p_golly_2"); server(p -> golly.play(com.splinterwood.questing.npc.Golly.Act.TALK)); }
            case 2661 -> { picture("p_golly_3"); look(17.9, 10.5, 31.2, 16.5, 9.9, 29.5); }
            case 2680 -> { picture("p_golly_4"); look(32.6, 11, 32.4, 31.5, 10.1, 34.5); }
            case 2700 -> { picture("p_boss_1"); server(p -> { say("guild master seated " + boss.isSeated() + " at " + boss.position().subtract(hall.getX(), hall.getY(), hall.getZ()) + " facing " + boss.getYRot() + " does " + boss.act()); boss.play(com.splinterwood.questing.npc.GuildMaster.Act.HAND_OVER); }); }
            case 2712 -> { picture("p_boss_2"); mc.options.hideGui = false; server(p -> { p.setGameMode(GameType.SURVIVAL); p.getInventory().clearContent(); com.splinterwood.questing.money.Purse.add(p, com.splinterwood.questing.money.Currency.EARTHEN_PLAINS, 10000); p.connection.teleport(hall.getX() + 16.5, hall.getY() + 9.1, hall.getZ() + 26.5, 0, 0); p.interactOn(golly, InteractionHand.MAIN_HAND); }); }
            case 2722 -> { picture("p_shop_golly"); say("screen " + mc.screen); click(mc, 7); server(p -> { com.splinterwood.questing.npc.Shop.ask(p, golly.getId(), 7, 1); say("not for copper rank: " + has(p)); }); }
            case 2726 -> { picture("p_shop_golly_2"); server(p -> say("before buying " + purse(p))); press("Buy"); click(mc, 6); press("Buy"); }
            case 2732 -> { server(p -> say("bought a spear: " + has(p) + " " + purse(p) + " golly " + golly.act())); press("Any advice"); }
            case 2740 -> { picture("p_shop_golly_3"); mc.setScreen(null); server(p -> { p.connection.teleport(hall.getX() + 30.5, hall.getY() + 1, hall.getZ() + 23.5, -60, 0); p.interactOn(barty, InteractionHand.MAIN_HAND); }); }
            case 2750 -> { picture("p_shop_barty"); click(mc, 12); }
            case 2754 -> { picture("p_shop_barty_2"); press("Buy 5"); }
            case 2760 -> { server(p -> { say("bought five: " + has(p) + " " + purse(p) + " barty " + barty.act()); com.splinterwood.questing.npc.Shop.ask(p, golly.getId(), 4, 1); say("from too far away: " + has(p)); com.splinterwood.questing.npc.Shop.ask(p, barty.getId(), 999, 1); com.splinterwood.questing.npc.Shop.ask(p, barty.getId(), 0, 1000); say("nonsense: " + has(p) + " " + purse(p)); }); press("Heard"); }
            case 2768 -> { picture("p_shop_barty_3"); mc.setScreen(null); server(p -> { p.connection.teleport(hall.getX() + 31.5, hall.getY() + 9.1, hall.getZ() + 29.6, 0, 0); p.interactOn(boss, InteractionHand.MAIN_HAND); }); }
            case 2778 -> { picture("p_boss_talk"); mc.setScreen(null); server(p -> { com.splinterwood.questing.jobs.Jobs.addPoints(p, 9); p.interactOn(boss, InteractionHand.MAIN_HAND); }); }
            case 2788 -> { picture("p_boss_gift"); press("Take it"); }
            case 2796 -> { picture("p_boss_given"); server(p -> { say("after the gift " + purse(p)); ((com.splinterwood.questing.npc.GuildMaster) boss).asked(p, 0); say("asked again " + purse(p));
                CompoundTag tag = new CompoundTag(); boss.save(tag); boss.discard(); boss = (com.splinterwood.questing.npc.Person) EntityType.loadEntityRecursive(tag, p.serverLevel(), x -> x); p.serverLevel().addFreshEntity(boss); }); press("What should"); }
            case 2830 -> server(p -> say("guild master after loading: seated " + boss.isSeated() + " at " + boss.position().subtract(hall.getX(), hall.getY(), hall.getZ()) + "; barty at " + barty.position().subtract(hall.getX(), hall.getY(), hall.getZ()) + "; golly at " + golly.position().subtract(hall.getX(), hall.getY(), hall.getZ())));
            case 2834 -> { System.out.println("PICTURES_DONE"); mc.stop(); }
            default -> {}
        }
    }

    private GuildPictures() {}
}

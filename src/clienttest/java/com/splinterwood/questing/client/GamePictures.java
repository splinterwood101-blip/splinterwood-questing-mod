package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import com.splinterwood.questing.combat.Moves;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.ArrayList;
import java.util.List;

/** GitHub only: opens a flat world, plays every move slowly in each view, and saves pictures (3 a tick: 60 a second) */
@EventBusSubscriber(modid = SplinterwoodQuesting.ID, value = Dist.CLIENT)
public final class GamePictures {
    private static final boolean ON = System.getenv("SPLINTERWOOD_PICTURES") != null;
    private record Shot(CameraType view, Moves move) {}
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static int ticks, shot = -1, age;
    private static boolean creating;
    private static int part = 3;
    private static String name;

    static {
        for (CameraType c : CameraType.values()) for (Moves m : Moves.values()) SHOTS.add(new Shot(c, m));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON) return;
        if (mc.player == null) {
            if (creating || mc.getOverlay() != null || mc.screen == null) return;
            creating = true;
            mc.createWorldOpenFlows().createFreshLevel("pictures",
                    new LevelSettings("pictures", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        ticks++;
        if (ticks == 20) {
            mc.player.connection.sendCommand("gamerule sendCommandFeedback false");
            mc.player.connection.sendCommand("time set noon");
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                p.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_SWORD.getDefaultInstance());
                p.setItemInHand(InteractionHand.OFF_HAND, SplinterwoodQuesting.SHORT_SHIELD.get().getDefaultInstance());
            });
        }
        if (ticks == 40) { mc.options.hideGui = false; mc.gui.getChat().clearMessages(true); mc.player.connection.sendCommand("tick rate 2"); }
        if (ticks < 60) return;
        if (shot < 0 || age > 13) {
            shot++;
            age = -2;
            if (shot >= SHOTS.size()) {
                System.out.println("PICTURES_DONE");
                mc.stop();
                return;
            }
            mc.options.setCameraType(SHOTS.get(shot).view);
            // the shield moves happen while blocking
            mc.options.keyUse.setDown(!SHOTS.get(shot).move.sword());
        }
        age++;
        Shot s = SHOTS.get(shot);
        if (age == 0) FighterAnims.play(mc.player, s.move);
        name = String.format("%d_%s_%02d", s.view.ordinal(), s.move.animation(), age);
        part = age >= 0 ? 0 : 3;
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || part > 2 || mc.player == null || e.getPartialTick().getGameTimeDeltaPartialTick(false) < part / 3F) return;
        Screenshot.grab(mc.gameDirectory, name + "_" + part++ + ".png", mc.getMainRenderTarget(), c -> {});
    }
    private GamePictures() {}
}

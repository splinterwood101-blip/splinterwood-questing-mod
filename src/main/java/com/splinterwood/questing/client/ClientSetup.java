package com.splinterwood.questing.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = SplinterwoodQuesting.ID, dist = Dist.CLIENT)
public final class ClientSetup {
    static final KeyMapping CHARACTER_KEY = new KeyMapping("key.splinterwood_questing.character", InputConstants.KEY_K, "key.categories.splinterwood_questing");

    static final KeyMapping PERKS_KEY = new KeyMapping("key.splinterwood_questing.perks", InputConstants.KEY_J, "key.categories.splinterwood_questing");

    static final KeyMapping PURSE_KEY = new KeyMapping("key.splinterwood_questing.purse", InputConstants.KEY_B, "key.categories.splinterwood_questing");

    public ClientSetup(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(SplinterwoodQuesting.THROWN_TRIDENT.get(), ThrownWeaponRenderer::new);
            e.registerEntityRenderer(SplinterwoodQuesting.GUILD_MEMBER.get(), GuildMemberRenderer::new);
            e.registerEntityRenderer(SplinterwoodQuesting.RECEPTIONIST.get(), c -> new PersonRenderer<>(c, "hilda", true));
            e.registerEntityRenderer(SplinterwoodQuesting.BARKEEP.get(), c -> new PersonRenderer<>(c, "barkeep", true));
            e.registerEntityRenderer(SplinterwoodQuesting.GOLLY.get(), c -> new PersonRenderer<>(c, "golly", false));
            e.registerEntityRenderer(SplinterwoodQuesting.GUILD_MASTER.get(), c -> new PersonRenderer<>(c, "guild_master", false));
        });
        bus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(ArmorModels.WORN, SplinterwoodQuesting.ROOKIE_HELMET.get(), SplinterwoodQuesting.ROOKIE_CHESTPLATE.get(),
                SplinterwoodQuesting.ROOKIE_LEGGINGS.get(), SplinterwoodQuesting.ROOKIE_BOOTS.get()));
        bus.addListener((RegisterKeyMappingsEvent e) -> { e.register(CHARACTER_KEY); e.register(PERKS_KEY); e.register(PURSE_KEY); Skills.KEYS.values().forEach(e::register); });
        bus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(VanillaGuiLayers.AIR_LEVEL, SplinterwoodQuesting.id("stamina"), Hud::render));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> { ClientCharacter.forget(); com.splinterwood.questing.world.Halls.shown = java.util.List.of(); });
        FighterAnims.init();
        bus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener((ResourceManagerReloadListener) m -> { FirstPerson.load(m); SwordWrist.load(m); ArmorModels.load(m); }));
        bus.addListener((EntityRenderersEvent.AddLayers e) -> e.getSkins().forEach(skin -> {
            if (e.getSkin(skin) instanceof PlayerRenderer r) r.addLayer(new SwordTrail.Layer(r));
        }));
        NeoForge.EVENT_BUS.addListener(FirstPerson::render);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> FighterInput.beforeTick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> { if (!Minecraft.getInstance().isPaused()) MoveTime.tick(); FighterAnims.tick(); FirstPerson.tick(); ClientCharacter.tick(); });
        NeoForge.EVENT_BUS.addListener(FighterInput::attack);
        NeoForge.EVENT_BUS.addListener(Roll::before);
        NeoForge.EVENT_BUS.addListener(Roll::after);
        NeoForge.EVENT_BUS.addListener(Roll::camera);
    }
}

package com.splinterwood.questing.client;

import com.splinterwood.questing.SplinterwoodQuesting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = SplinterwoodQuesting.ID, dist = Dist.CLIENT)
public final class ClientSetup {
    public ClientSetup(IEventBus bus) {
        FighterAnims.init();
        bus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener((ResourceManagerReloadListener) m -> { FirstPerson.load(m); SwordWrist.load(m); }));
        bus.addListener((EntityRenderersEvent.AddLayers e) -> e.getSkins().forEach(skin -> {
            if (e.getSkin(skin) instanceof PlayerRenderer r) r.addLayer(new SwordTrail.Layer(r));
        }));
        NeoForge.EVENT_BUS.addListener(FirstPerson::render);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> FighterInput.beforeTick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> { if (!Minecraft.getInstance().isPaused()) MoveTime.tick(); FighterAnims.tick(); FirstPerson.tick(); });
        NeoForge.EVENT_BUS.addListener(FighterInput::attack);
    }
}

package io.github.connerkward.pikeshotkit.client;

import io.github.connerkward.pikeshotkit.PikeshotKit;
import io.github.connerkward.pikeshotkit.ordnance.Ordnance;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Renderers for the ordnance entities: the thrown item itself (the flare full-bright and larger), no body for smoke. */
@EventBusSubscriber(modid = PikeshotKit.MODID, value = Dist.CLIENT)
public final class OrdnanceClient {
    private OrdnanceClient() {
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Ordnance.GRENADE_ENTITY.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.8f, false));
        e.registerEntityRenderer(Ordnance.FIRE_POT_ENTITY.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.9f, false));
        e.registerEntityRenderer(Ordnance.SMOKE_POT_ENTITY.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.9f, false));
        e.registerEntityRenderer(Ordnance.FLARE.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.4f, true));
        e.registerEntityRenderer(Ordnance.SMOKE_CURTAIN.get(), NoopRenderer::new);
    }
}

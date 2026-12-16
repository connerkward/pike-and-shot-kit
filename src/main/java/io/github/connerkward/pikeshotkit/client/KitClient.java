package io.github.connerkward.pikeshotkit.client;

import io.github.connerkward.pikeshotkit.KitItem;
import io.github.connerkward.pikeshotkit.KitPiece;
import io.github.connerkward.pikeshotkit.PikeshotKit;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

import java.util.EnumMap;
import java.util.Map;

@EventBusSubscriber(modid = PikeshotKit.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class KitClient {
    private KitClient() {
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        for (KitPiece p : KitPiece.values()) e.registerLayerDefinition(KitModels.layer(p), () -> KitModels.create(p));
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        // One renderer per piece; the 16 sashes share one (tinted per item).
        Map<KitPiece, KitCurioRenderer> renderers = new EnumMap<>(KitPiece.class);
        e.enqueueWork(() -> PikeshotKit.ITEMS.getEntries().forEach(h -> {
            Item item = h.get();
            if (item instanceof KitItem k) {
                KitCurioRenderer r = renderers.computeIfAbsent(k.piece, KitCurioRenderer::new);
                CuriosRendererRegistry.register(item, () -> r);
            }
        }));
    }
}

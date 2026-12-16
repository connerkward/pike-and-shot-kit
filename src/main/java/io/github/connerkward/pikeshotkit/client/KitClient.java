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

import io.github.connerkward.pikeshotkit.KitSync;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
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

    /** Curios draws curios only on players; armour stands get our own layer fed by KitSync. */
    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addLayers(EntityRenderersEvent.AddLayers e) {
        if (e.getRenderer(EntityType.ARMOR_STAND) instanceof LivingEntityRenderer r && r.getModel() instanceof HumanoidModel) {
            r.addLayer(new StandKitLayer(r));
        }
    }

    private static final class StandKitLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<LivingEntity, HumanoidModel<LivingEntity>> {
        private final RenderLayerParent<LivingEntity, HumanoidModel<LivingEntity>> parentRef;

        StandKitLayer(RenderLayerParent<LivingEntity, HumanoidModel<LivingEntity>> parent) {
            super(parent);
            this.parentRef = parent;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing,
                float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            var worn = KitSync.CLIENT.get(entity.getId());
            if (worn == null) return;
            for (KitSync.Worn w : worn) {
                ItemStack st = w.stack();
                CuriosRendererRegistry.getRenderer(st.getItem()).ifPresent(r -> r.render(st,
                        new SlotContext(w.slot(), entity, w.index(), false, true), pose, this.parentRef, buffers, light, limbSwing,
                        limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch));
            }
        }
    }
}

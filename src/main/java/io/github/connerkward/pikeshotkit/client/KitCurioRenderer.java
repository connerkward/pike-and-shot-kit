package io.github.connerkward.pikeshotkit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.connerkward.pikeshotkit.KitItem;
import io.github.connerkward.pikeshotkit.KitPiece;
import io.github.connerkward.pikeshotkit.PikeshotKit;
import io.github.connerkward.pikeshotkit.SashItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Draws one kit piece on any humanoid wearer, following the body part (walk sway, crouch). */
public final class KitCurioRenderer implements ICurioRenderer {
    private final KitPiece piece;
    private final ResourceLocation texture;
    private ModelPart root;

    public KitCurioRenderer(KitPiece piece) {
        this.piece = piece;
        this.texture = ResourceLocation.fromNamespaceAndPath(PikeshotKit.MODID, "textures/entity/" + piece.id + ".png");
    }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext slot, PoseStack pose,
            RenderLayerParent<T, M> parent, MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount,
            float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(parent.getModel() instanceof HumanoidModel<?> humanoid) || !(stack.getItem() instanceof KitItem)) return;
        if (this.root == null) this.root = Minecraft.getInstance().getEntityModels().bakeLayer(KitModels.layer(this.piece)).getChild("root");
        this.root.copyFrom(humanoid.body);
        int color = 0xFFFFFFFF;
        if (this.piece == KitPiece.SASH) {
            // Body slot: over the right shoulder to the left hip. Belt slot: round the waist. The knot is shared.
            boolean shoulder = "body".equals(slot.identifier());
            this.root.getChild("shoulder").visible = shoulder;
            this.root.getChild("waist").visible = !shoulder;
            if (stack.getItem() instanceof SashItem sash) color = 0xFF000000 | sash.color.getTextureDiffuseColor();
        }
        this.root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(this.texture)), light, OverlayTexture.NO_OVERLAY, color);
    }
}

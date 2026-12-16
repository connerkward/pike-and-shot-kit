package io.github.connerkward.pikeshotkit.client;

import io.github.connerkward.pikeshotkit.KitPiece;
import io.github.connerkward.pikeshotkit.PikeshotKit;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * On-body models, in the humanoid body part's space (pixels; body box x -4..4, y 0..12 from the neck down, z -2..2,
 * front = -z, the wearer's left = +x). Everything sits just outside a chestplate layer (inflation 1.0, so x ±5, z ±3; the Epic Knights doublets puff further, about z ±3.5, so front pieces sit at z -3.5 to -4.3),
 * which is where the Epic Knights doublets are drawn. Box UVs are laid out by tools/gen_assets.py, which paints the
 * matching textures/entity/&lt;piece&gt;.png; keep the two in step.
 */
public final class KitModels {
    private KitModels() {
    }

    public static ModelLayerLocation layer(KitPiece p) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(PikeshotKit.MODID, p.id), "main");
    }

    static CubeDeformation g(float x, float y, float z) {
        return new CubeDeformation(x, y, z);
    }

    static CubeDeformation g(float a) {
        return new CubeDeformation(a);
    }

    public static LayerDefinition create(KitPiece p) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root", CubeListBuilder.create(), PartPose.ZERO);
        int tw = 64, th = 32;
        switch (p) {
            case LEATHER_BELT -> belt(root);
            case SWORD_BELT -> {
                belt(root);
                // Empty scabbard (Conner, M25: no sword modelled on it), hung from a frog on the left hip, mouth
                // forward and tip back: body, iron chape, leather frog, iron throat locket round the open mouth.
                root.addOrReplaceChild("scabbard", CubeListBuilder.create()
                                .texOffs(0, 12).addBox(-0.5f, 0, -1, 1, 9, 2)
                                .texOffs(8, 12).addBox(-0.5f, 8, -1, 1, 1, 2, g(0.18f))
                                .texOffs(16, 12).addBox(-0.5f, 0.5f, -1, 1, 2, 2, g(0.3f))
                                .texOffs(24, 12).addBox(-0.5f, 0, -1, 1, 1, 2, g(0.12f)),
                        PartPose.offsetAndRotation(6.0f, 11.2f, -0.6f, 0.5f, 0, -0.14f));
            }
            case POWDER_FLASK -> {
                tw = 32;
                // Cow-horn flask on a cord at the right hip: brass spout up, the horn's dark tip down.
                root.addOrReplaceChild("flask", CubeListBuilder.create()
                                .texOffs(0, 0).addBox(-0.5f, -1.6f, -0.5f, 1, 2, 1, g(-0.3f, 0, -0.3f))
                                .texOffs(0, 4).addBox(-0.5f, 0, -0.5f, 1, 1, 1, g(0.05f))
                                .texOffs(0, 8).addBox(-1, 1, -1, 2, 4, 2, g(0.2f))
                                .texOffs(10, 0).addBox(-0.5f, 5, -0.5f, 1, 2, 1, g(0.1f)),
                        PartPose.offsetAndRotation(-5.9f, 10.8f, -1.2f, -0.12f, 0, 0.28f));
            }
            case BANDOLIER -> {
                // Twelve apostles: a strap over the left shoulder to the right hip, six wooden charges hung in front,
                // six behind, the bullet bag at the bottom end. Bottles counter-rotate so they hang plumb.
                float a = 0.62f;
                PartDefinition strap = strapOverShoulder(root, 3.2f, -0.2f, a, 2);
                float[] ts = {2.6f, 4.5f, 6.4f, 8.3f, 10.2f, 12.1f};
                for (int i = 0; i < ts.length; i++) {
                    strap.addOrReplaceChild("front_" + i, CubeListBuilder.create().texOffs(0, 20).addBox(-0.5f, 0, -1, 1, 2, 1, g(0.12f)),
                            PartPose.offsetAndRotation(0, ts[i], -strapZ(ts[i]), 0, 0, -a));
                    strap.addOrReplaceChild("back_" + i, CubeListBuilder.create().texOffs(0, 20).addBox(-0.5f, 0, 0, 1, 2, 1, g(0.12f)),
                            PartPose.offsetAndRotation(0, ts[i], strapZ(ts[i]), 0, 0, -a));
                }
                strap.addOrReplaceChild("bag", CubeListBuilder.create().texOffs(8, 20).addBox(-1.5f, 0, -2, 3, 3, 2, g(0.05f)),
                        PartPose.offsetAndRotation(0, 13.6f, -2.2f, 0, 0, -a));
            }
            case SHOT_POUCH -> {
                tw = 32;
                root.addOrReplaceChild("pouch", CubeListBuilder.create()
                                .texOffs(0, 0).addBox(-1.5f, 0, -1.2f, 3, 3, 1, g(0.15f))
                                .texOffs(10, 0).addBox(-0.5f, -1, -0.6f, 1, 1, 1, g(-0.1f)),
                        PartPose.offset(2.6f, 11.0f, -3.55f));
            }
            case PURSE -> {
                tw = 32;
                root.addOrReplaceChild("purse", CubeListBuilder.create()
                                .texOffs(0, 0).addBox(-0.5f, 0, -1, 1, 1, 1)
                                .texOffs(0, 4).addBox(-1, 1, -1.5f, 2, 2, 2, g(0.1f, 0.1f, -0.2f))
                                .texOffs(10, 0).addBox(-1, 0.5f, -1.4f, 2, 2, 1, g(-0.35f, 0, -0.45f)),
                        PartPose.offset(-2.4f, 11.0f, -3.55f));
            }
            case SASH -> {
                float a = -0.62f;
                strapOverShoulder(root, -3.2f, -0.4f, a, 3);
                root.addOrReplaceChild("waist", CubeListBuilder.create()
                                .texOffs(0, 20).addBox(-4, 9, -2, 8, 3, 4, g(1.6f, 0, 1.6f)),
                        PartPose.ZERO);
                PartDefinition knot = root.addOrReplaceChild("knot", CubeListBuilder.create()
                                .texOffs(40, 0).addBox(-1, -1, -0.8f, 2, 2, 1, g(0.2f)),
                        PartPose.offset(4.0f, 11.0f, -3.85f));
                knot.addOrReplaceChild("tail_a", CubeListBuilder.create().texOffs(40, 4).addBox(-0.5f, 0, -0.5f, 1, 5, 1, g(0.15f, 0, -0.3f)),
                        PartPose.offsetAndRotation(-0.4f, 0.8f, -0.2f, -0.08f, 0, 0.14f));
                knot.addOrReplaceChild("tail_b", CubeListBuilder.create().texOffs(40, 4).addBox(-0.5f, 0, -0.5f, 1, 6, 1, g(0.15f, 0, -0.3f)),
                        PartPose.offsetAndRotation(0.6f, 0.8f, -0.1f, -0.05f, 0, -0.1f));
            }
        }
        return LayerDefinition.create(mesh, tw, th);
    }

    /** Top of a cross-body strap, out from the chest by {@link #strapZ}: the Epic Knights Addon doublets puff the shoulder
     *  and upper chest to about z ±4.6, so the strap leans out to z ±4.9 at the shoulder and back in to about ±3.8 at the
     *  hip (a tilt of TILT rad), and the piece over the shoulder sits at y -2.2. Height 16 from y -2.2. */
    static final float TOP = 4.9f, TILT = 0.072f, Y0 = -2.2f;

    static float strapZ(float t) {
        return TOP - (t - Y0) * TILT;
    }

    static PartDefinition strapOverShoulder(PartDefinition root, float x, float y, float a, int w) {
        String name = w == 2 ? "strap" : "shoulder";
        PartDefinition strap = root.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(16, 0).addBox(-w / 2f, Y0 - 0.25f, -4.5f, w, 1, 9, g(w == 2 ? -0.2f : 0, -0.25f, 0.4f)),
                PartPose.offsetAndRotation(x, y, 0, 0, 0, a));
        float sx = w == 2 ? -0.2f : 0;
        strap.addOrReplaceChild("front", CubeListBuilder.create().texOffs(0, 0).addBox(-w / 2f, 0, -0.5f, w, 16, 1, g(sx, 0, -0.25f)),
                PartPose.offsetAndRotation(0, Y0, -TOP, TILT, 0, 0));
        strap.addOrReplaceChild("back", CubeListBuilder.create().texOffs(8, 0).addBox(-w / 2f, 0, -0.5f, w, 16, 1, g(sx, 0, -0.25f)),
                PartPose.offsetAndRotation(0, Y0, TOP, -TILT, 0, 0));
        return strap;
    }

    static void belt(PartDefinition root) {
        root.addOrReplaceChild("belt", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, 10, -2, 8, 1, 4, g(1.55f, 0.3f, 1.55f))
                        .texOffs(0, 8).addBox(-1, 9.5f, -4.0f, 2, 2, 1, g(0, 0, -0.2f)),
                PartPose.ZERO);
    }
}

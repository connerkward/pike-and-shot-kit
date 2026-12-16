package io.github.connerkward.pikeshotkit;

/** Each wearable piece: its on-body model (client/KitModels) and model texture (textures/entity/&lt;id&gt;.png). */
public enum KitPiece {
    LEATHER_BELT("leather_belt"),
    SWORD_BELT("sword_belt"),
    POWDER_FLASK("powder_flask"),
    BANDOLIER("bandolier"),
    SHOT_POUCH("shot_pouch"),
    PURSE("purse"),
    /** Over the right shoulder in the body slot, round the waist in the belt slot; tinted by the sash's dye colour. */
    SASH("sash");

    public final String id;

    KitPiece(String id) {
        this.id = id;
    }
}

package io.github.connerkward.pikeshotkit;

import net.minecraft.world.item.DyeColor;

/** The officer's sash, one item per dye colour (as Epic Knights does its doublets). */
public class SashItem extends KitItem {
    public final DyeColor color;

    public SashItem(DyeColor color, Properties props) {
        super(KitPiece.SASH, props);
        this.color = color;
    }
}

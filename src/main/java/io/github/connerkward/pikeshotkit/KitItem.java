package io.github.connerkward.pikeshotkit;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/** A worn piece of the kit. Cosmetic: no attributes. Which Curios slots take it is decided by the curios:* item tags. */
public class KitItem extends Item implements ICurioItem {
    public final KitPiece piece;

    public KitItem(KitPiece piece, Properties props) {
        super(props.stacksTo(1));
        this.piece = piece;
    }

    @Override
    public ICurio.SoundInfo getEquipSound(SlotContext ctx, ItemStack stack) {
        return new ICurio.SoundInfo(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.0f, 1.0f);
    }

    @Override
    public boolean canEquipFromUse(SlotContext ctx, ItemStack stack) {
        return true;
    }
}

package io.github.connerkward.pikeshotkit;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import io.github.connerkward.pikeshotkit.ordnance.Ordnance;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

/**
 * Pike &amp; Shot Kit: the Landsknecht belt kit Epic Knights + Addon lack (docs/experiments/2026-12-06-pike-and-shot-clothing.md
 * "Gaps"). Slots (data/tradewind_pike_and_shot/curios): belt = leather belt, sword belt, waist sash; hip (ours, 3) = powder flask,
 * shot pouch, purse; back = bandolier; body = shoulder sash.
 */
@Mod(PikeshotKit.MODID)
public final class PikeshotKit {
    public static final String MODID = "tradewind_pike_and_shot";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredItem<KitItem> LEATHER_BELT = ITEMS.register("leather_belt", () -> new KitItem(KitPiece.LEATHER_BELT, new Item.Properties()));
    public static final DeferredItem<KitItem> SWORD_BELT = ITEMS.register("sword_belt", () -> new KitItem(KitPiece.SWORD_BELT, new Item.Properties()));
    public static final DeferredItem<KitItem> POWDER_FLASK = ITEMS.register("powder_flask", () -> new KitItem(KitPiece.POWDER_FLASK, new Item.Properties()));
    public static final DeferredItem<KitItem> BANDOLIER = ITEMS.register("bandolier", () -> new KitItem(KitPiece.BANDOLIER, new Item.Properties()));
    public static final DeferredItem<PouchItem> SHOT_POUCH = ITEMS.register("shot_pouch", () -> new PouchItem(KitPiece.SHOT_POUCH, 2, true, new Item.Properties()));
    public static final DeferredItem<PouchItem> PURSE = ITEMS.register("purse", () -> new PouchItem(KitPiece.PURSE, 1, false, new Item.Properties()));
    public static final Map<DyeColor, DeferredItem<SashItem>> SASHES = new EnumMap<>(DyeColor.class);

    static {
        for (DyeColor c : DyeColor.values()) {
            SASHES.put(c, ITEMS.register(c.getName() + "_sash", () -> new SashItem(c, new Item.Properties())));
        }
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("kit", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.pikeshot_kit"))
            .icon(() -> new ItemStack(BANDOLIER.get()))
            .displayItems((params, out) -> ITEMS.getEntries().forEach(e -> out.accept(e.get())))
            .build());

    public PikeshotKit(IEventBus modBus, ModContainer container) {
        Ordnance.init(modBus, container); // registers the ordnance items into ITEMS before ITEMS is bound
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}

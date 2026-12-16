package io.github.connerkward.pikeshotkit;

import io.github.connerkward.pikeshotkit.core.PouchMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import top.theillusivec4.curios.api.SlotContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Shot pouch (2 stacks) and purse (1 stack). Filled and emptied like a vanilla bundle: right-click a stack onto the
 * pouch to put it in, right-click the pouch with an empty cursor (or onto an empty slot) to take the last stack out.
 * Contents live in the vanilla {@code minecraft:container} component, so they survive being worn in a Curios slot.
 * The shot pouch also tops up: worn, with a firearm in hand and none of its ammo left in the inventory, it moves its
 * first stack of that ammo into the inventory (DECISIONS 2026-12-06 pikeshot kit).
 */
public class PouchItem extends KitItem {
    public static final TagKey<Item> FIREARMS = ItemTags.create(ResourceLocation.fromNamespaceAndPath(PikeshotKit.MODID, "firearms"));
    public static final TagKey<Item> SHOT = ItemTags.create(ResourceLocation.fromNamespaceAndPath(PikeshotKit.MODID, "shot"));

    static final PouchMath.Stacks<ItemStack> STACKS = new PouchMath.Stacks<>() {
        public boolean isEmpty(ItemStack s) { return s.isEmpty(); }
        public boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameComponents(a, b); }
        public int count(ItemStack s) { return s.getCount(); }
        public int max(ItemStack s) { return s.getMaxStackSize(); }
        public ItemStack withCount(ItemStack s, int c) { return s.copyWithCount(c); }
    };

    public final int capacity;
    public final boolean refills;

    public PouchItem(KitPiece piece, int capacity, boolean refills, Properties props) {
        super(piece, props);
        this.capacity = capacity;
        this.refills = refills;
    }

    static boolean accepts(ItemStack s) {
        return s.getItem().canFitInsideContainerItems() && !(s.getItem() instanceof PouchItem);
    }

    public static List<ItemStack> contents(ItemStack pouch) {
        List<ItemStack> out = new ArrayList<>();
        pouch.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems().forEach(s -> out.add(s.copy()));
        return out;
    }

    static void store(ItemStack pouch, List<ItemStack> slots) {
        pouch.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
    }

    /** Puts as much of {@code in} into the pouch as fits; shrinks {@code in}. Returns the number taken. */
    int insert(ItemStack pouch, ItemStack in) {
        List<ItemStack> slots = contents(pouch);
        int n = PouchMath.insert(slots, in, this.capacity, STACKS, PouchItem::accepts);
        if (n > 0) {
            store(pouch, slots);
            in.shrink(n);
        }
        return n;
    }

    ItemStack takeLast(ItemStack pouch) {
        List<ItemStack> slots = contents(pouch);
        int i = PouchMath.takeIndex(slots);
        if (i < 0) return ItemStack.EMPTY;
        ItemStack out = slots.remove(i);
        store(pouch, slots);
        return out;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack pouch, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY) return false;
        ItemStack target = slot.getItem();
        if (target.isEmpty()) {
            ItemStack out = this.takeLast(pouch);
            if (!out.isEmpty()) {
                ItemStack rest = slot.safeInsert(out);
                if (!rest.isEmpty()) this.insert(pouch, rest);
                player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 0.8f + player.level().getRandom().nextFloat() * 0.4f);
            }
        } else if (slot.allowModification(player)) {
            ItemStack moving = slot.getItem().copy();
            int n = this.insert(pouch, moving);
            if (n > 0) {
                slot.getItem().shrink(n);
                slot.setChanged();
                player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 0.8f + player.level().getRandom().nextFloat() * 0.4f);
            }
        }
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack pouch, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        if (other.isEmpty()) {
            ItemStack out = this.takeLast(pouch);
            if (!out.isEmpty()) {
                access.set(out);
                player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 0.8f + player.level().getRandom().nextFloat() * 0.4f);
            }
        } else if (this.insert(pouch, other) > 0) {
            player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 0.8f + player.level().getRandom().nextFloat() * 0.4f);
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack pouch, Item.TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        List<ItemStack> slots = contents(pouch);
        for (ItemStack s : slots) lines.add(Component.literal(s.getCount() + " × ").append(s.getHoverName()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.tradewind_pike_and_shot.pouch", slots.size(), this.capacity).withStyle(ChatFormatting.DARK_GRAY));
        if (this.refills) lines.add(Component.translatable("tooltip.tradewind_pike_and_shot.refill").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void curioTick(SlotContext ctx, ItemStack pouch) {
        if (!this.refills || !(ctx.entity() instanceof Player player) || player.level().isClientSide || player.tickCount % 20 != 0) return;
        ItemStack gun = player.getMainHandItem().is(FIREARMS) ? player.getMainHandItem()
                : player.getOffhandItem().is(FIREARMS) ? player.getOffhandItem() : ItemStack.EMPTY;
        if (gun.isEmpty()) return;
        // Every small arm loads the one cartridge since the ammo unification (DECISIONS 2026-12-08 10:40), so the shot tag is
        // the ammo for all of them. Before 0.1.2 crossbow-type guns used their own projectile rule, which for the Thirty
        // Years War guns meant arrows (arms handling, DECISIONS 2026-12-08 12:45).
        Predicate<ItemStack> ammo = s -> s.is(SHOT);
        boolean carried = player.getInventory().items.stream().anyMatch(ammo) || ammo.test(player.getOffhandItem());
        List<ItemStack> slots = contents(pouch);
        int i = PouchMath.refillIndex(true, carried, slots, ammo::test);
        if (i < 0) return;
        ItemStack moving = slots.remove(i);
        player.getInventory().add(moving);
        if (!moving.isEmpty()) slots.add(i, moving);
        store(pouch, slots);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.PLAYERS, 0.6f, 1.0f);
    }
}

package io.github.connerkward.pikeshotkit.ordnance;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Hand-thrown charge, snowball style: one click throws it (lit as it leaves the hand). */
public class ThrownOrdnanceItem extends Item {
    public enum Kind { GRENADE, FIRE_POT, SMOKE_POT }

    public final Kind kind;

    public ThrownOrdnanceItem(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS,
                0.6f, 0.35f / (level.getRandom().nextFloat() * 0.4f + 0.8f));
        if (!level.isClientSide) {
            Projectile p = switch (this.kind) {
                case GRENADE -> new GrenadeEntity(level, player);
                case FIRE_POT -> new FirePotEntity(level, player);
                case SMOKE_POT -> new SmokePotEntity(level, player);
            };
            // a heavy iron ball or a clay pot: slower than a snowball (1.5), a little more scatter
            p.shootFromRotation(player, player.getXRot(), player.getYRot(), -5.0f, 1.05f, 1.5f);
            level.addFreshEntity(p);
        }
        player.getCooldowns().addCooldown(this, this.kind == Kind.GRENADE ? 20 : 15);
        player.awardStat(Stats.ITEM_USED.get(this));
        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.pikeshot_kit." + this.kind.name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
    }
}

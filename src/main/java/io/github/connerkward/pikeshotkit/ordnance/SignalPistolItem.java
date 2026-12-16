package io.github.connerkward.pikeshotkit.ordnance;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Signal pistol: a short, wide-bored wheellock that throws a burning signal star high into the air (MM-209). Each shot
 * uses one signal star from the off hand or the inventory (none needed in creative). Not a weapon: the star does no
 * damage to what it passes.
 */
public class SignalPistolItem extends Item {
    public SignalPistolItem(Properties props) {
        super(props);
    }

    static ItemStack findStar(Player p) {
        if (p.getOffhandItem().is(Ordnance.SIGNAL_STAR.get())) return p.getOffhandItem();
        for (ItemStack s : p.getInventory().items) if (s.is(Ordnance.SIGNAL_STAR.get())) return s;
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack gun = player.getItemInHand(hand);
        ItemStack star = findStar(player);
        boolean free = player.getAbilities().instabuild;
        if (star.isEmpty() && !free) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.4f);
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.tradewind_pike_and_shot.no_star"), true);
            return InteractionResultHolder.fail(gun);
        }
        if (level instanceof ServerLevel sl) {
            FlareEntity flare = new FlareEntity(level, player);
            flare.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 2.0f, 0.6f);
            level.addFreshEntity(flare);
            Vec3 look = player.getLookAngle();
            Vec3 muzzle = player.getEyePosition().add(look.scale(0.8));
            sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 6, 0.05, 0.05, 0.05, 0.02);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, 0.1, 0.1, 0.1, 0.02);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 3.0f, 0.7f);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5f, 1.7f);
            if (!free) star.shrink(1);
            gun.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
        player.getCooldowns().addCooldown(this, 30);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(gun, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.tradewind_pike_and_shot.signal_pistol").withStyle(ChatFormatting.GRAY));
    }
}

package io.github.connerkward.pikeshotkit;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * /tradewind_pike_and_shot dress &lt;targets&gt; &lt;slot&gt; &lt;item&gt;: put a kit piece into a Curios slot (belt, hip, back, body) on any entity
 * that has Curios slots (players, plus the armour stands listed in data/tradewind_pike_and_shot/curios/entities). For test worlds
 * and showcase shots. Hip takes three pieces; the piece goes in the first free hip place. Op level 2.
 */
@EventBusSubscriber(modid = PikeshotKit.MODID)
public final class DressCommand {
    private DressCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("tradewind_pike_and_shot").requires(s -> s.hasPermission(2))
                .then(Commands.literal("dress").then(Commands.argument("targets", EntityArgument.entities())
                        .then(Commands.argument("slot", StringArgumentType.word())
                                .then(Commands.argument("item", ItemArgument.item(e.getBuildContext())).executes(DressCommand::dress))))));
    }

    private static int dress(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Collection<? extends Entity> targets = EntityArgument.getEntities(c, "targets");
        String slot = StringArgumentType.getString(c, "slot");
        ItemStack stack = ItemArgument.getItem(c, "item").createItemStack(1, false);
        if (!(stack.getItem() instanceof KitItem) && !KitSync.SLOTS.contains(slot)) {
            c.getSource().sendFailure(Component.literal("not a kit piece or slot"));
            return 0;
        }
        int n = 0;
        for (Entity t : targets) {
            if (!(t instanceof LivingEntity le)) continue;
            var inv = CuriosApi.getCuriosInventory(le);
            if (inv.isEmpty()) continue;
            var handler = inv.get().getStacksHandler(slot);
            if (handler.isEmpty()) continue;
            var stacks = handler.get().getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                if (stacks.getStackInSlot(i).isEmpty() || i == stacks.getSlots() - 1) {
                    stacks.setStackInSlot(i, stack.copy());
                    break;
                }
            }
            if (!(le instanceof net.minecraft.world.entity.player.Player)) KitSync.broadcast(le);
            n++;
        }
        int done = n;
        c.getSource().sendSuccess(() -> Component.literal("dressed " + done + " entities (" + slot + ")"), true);
        return n;
    }
}

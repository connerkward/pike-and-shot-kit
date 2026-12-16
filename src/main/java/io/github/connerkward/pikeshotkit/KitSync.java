package io.github.connerkward.pikeshotkit;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Curios only syncs and draws curios for players, so kit pieces put on armour stands (/tradewind_pike_and_shot dress)
 * stay server-side. This sends a non-player entity's kit pieces to the players tracking it; KitClient draws them
 * from {@link #CLIENT}.
 */
public final class KitSync {
    private KitSync() {}

    public static final List<String> SLOTS = List.of("belt", "hip", "back", "body");

    /** One worn piece: Curios slot id, index within the slot, and the stack. */
    public record Worn(String slot, int index, ItemStack stack) {
        static final StreamCodec<RegistryFriendlyByteBuf, Worn> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Worn::slot, ByteBufCodecs.VAR_INT, Worn::index,
                ItemStack.OPTIONAL_STREAM_CODEC, Worn::stack, Worn::new);
    }

    /** Client-side: entity id -> worn pieces. Plain data, safe to load on a dedicated server. */
    public static final Map<Integer, List<Worn>> CLIENT = new ConcurrentHashMap<>();

    public record Payload(int entityId, List<Worn> worn) implements CustomPacketPayload {
        public static final Type<Payload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(PikeshotKit.MODID, "worn"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Payload::entityId, Worn.CODEC.apply(ByteBufCodecs.list()), Payload::worn, Payload::new);

        @Override
        public Type<Payload> type() {
            return TYPE;
        }
    }

    static Payload of(LivingEntity e) {
        List<Worn> out = new ArrayList<>();
        CuriosApi.getCuriosInventory(e).ifPresent(inv -> {
            for (String slot : SLOTS) {
                inv.getStacksHandler(slot).ifPresent(h -> {
                    for (int i = 0; i < h.getStacks().getSlots(); i++) {
                        ItemStack s = h.getStacks().getStackInSlot(i);
                        if (!s.isEmpty()) out.add(new Worn(slot, i, s.copy()));
                    }
                });
            }
        });
        return new Payload(e.getId(), out);
    }

    /** After a server-side change (the dress command). */
    public static void broadcast(LivingEntity e) {
        PacketDistributor.sendToPlayersTrackingEntity(e, of(e));
    }

    @EventBusSubscriber(modid = PikeshotKit.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent e) {
            e.registrar("1").optional().playToClient(Payload.TYPE, Payload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
                if (p.worn().isEmpty()) CLIENT.remove(p.entityId());
                else CLIENT.put(p.entityId(), p.worn());
            }));
        }
    }

    @EventBusSubscriber(modid = PikeshotKit.MODID)
    public static final class GameEvents {
        @SubscribeEvent
        public static void startTracking(PlayerEvent.StartTracking e) {
            if (e.getTarget() instanceof LivingEntity le && !(le instanceof Player) && e.getEntity() instanceof ServerPlayer sp) {
                Payload p = of(le);
                if (!p.worn().isEmpty()) PacketDistributor.sendToPlayer(sp, p);
            }
        }
    }
}

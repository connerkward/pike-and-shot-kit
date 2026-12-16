package io.github.connerkward.pikeshotkit.ordnance;

import io.github.connerkward.pikeshotkit.PikeshotKit;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Pike-and-shot ordnance (MM-209..212): hand grenade, fire pot, smoke pot, signal pistol + signal star. Items live in
 * {@link PikeshotKit#ITEMS} so they appear in the kit's creative tab.
 */
public final class Ordnance {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, PikeshotKit.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<GrenadeEntity>> GRENADE_ENTITY = ENTITIES.register("grenade",
            () -> EntityType.Builder.<GrenadeEntity>of(GrenadeEntity::new, MobCategory.MISC).sized(0.3f, 0.3f)
                    .clientTrackingRange(8).updateInterval(2).build("grenade"));
    public static final DeferredHolder<EntityType<?>, EntityType<FirePotEntity>> FIRE_POT_ENTITY = ENTITIES.register("fire_pot",
            () -> EntityType.Builder.<FirePotEntity>of(FirePotEntity::new, MobCategory.MISC).sized(0.3f, 0.3f)
                    .clientTrackingRange(8).updateInterval(5).build("fire_pot"));
    public static final DeferredHolder<EntityType<?>, EntityType<SmokePotEntity>> SMOKE_POT_ENTITY = ENTITIES.register("smoke_pot",
            () -> EntityType.Builder.<SmokePotEntity>of(SmokePotEntity::new, MobCategory.MISC).sized(0.3f, 0.3f)
                    .clientTrackingRange(8).updateInterval(5).build("smoke_pot"));
    public static final DeferredHolder<EntityType<?>, EntityType<SmokeCurtainEntity>> SMOKE_CURTAIN = ENTITIES.register("smoke_curtain",
            () -> EntityType.Builder.<SmokeCurtainEntity>of(SmokeCurtainEntity::new, MobCategory.MISC).sized(1.0f, 1.0f)
                    .clientTrackingRange(10).updateInterval(20).fireImmune().build("smoke_curtain"));
    public static final DeferredHolder<EntityType<?>, EntityType<FlareEntity>> FLARE = ENTITIES.register("flare",
            () -> EntityType.Builder.<FlareEntity>of(FlareEntity::new, MobCategory.MISC).sized(0.25f, 0.25f)
                    .clientTrackingRange(16).updateInterval(2).fireImmune().build("flare"));

    public static final DeferredItem<ThrownOrdnanceItem> GRENADE = PikeshotKit.ITEMS.register("grenade",
            () -> new ThrownOrdnanceItem(ThrownOrdnanceItem.Kind.GRENADE, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<ThrownOrdnanceItem> FIRE_POT = PikeshotKit.ITEMS.register("fire_pot",
            () -> new ThrownOrdnanceItem(ThrownOrdnanceItem.Kind.FIRE_POT, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<ThrownOrdnanceItem> SMOKE_POT = PikeshotKit.ITEMS.register("smoke_pot",
            () -> new ThrownOrdnanceItem(ThrownOrdnanceItem.Kind.SMOKE_POT, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<SignalPistolItem> SIGNAL_PISTOL = PikeshotKit.ITEMS.register("signal_pistol",
            () -> new SignalPistolItem(new Item.Properties().durability(250)));
    public static final DeferredItem<Item> SIGNAL_STAR = PikeshotKit.ITEMS.register("signal_star",
            () -> new Item(new Item.Properties().stacksTo(16)));

    /** Every thrown charge (grenade, fire pot, smoke pot); data tag {@code tradewind_pike_and_shot:ordnance}. */
    public static final TagKey<Item> ORDNANCE_TAG = ItemTags.create(ResourceLocation.fromNamespaceAndPath(PikeshotKit.MODID, "ordnance"));

    private Ordnance() {
    }

    public static void init(IEventBus modBus, ModContainer container) {
        ENTITIES.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, OrdnanceConfig.SPEC);
        NeoForge.EVENT_BUS.register(SmokeSight.class);
        NeoForge.EVENT_BUS.register(FlareLights.Events.class);
    }
}

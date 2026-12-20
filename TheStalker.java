package com.thestalker;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(TheStalker.MODID)
public class TheStalker {
    public static final String MODID = "thestalker";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);

    public static final RegistryObject<EntityType<StalkerEntity>> STALKER = ENTITIES.register("stalker",
            () -> EntityType.Builder.of(StalkerEntity::new, MobCategory.MONSTER)
                    .sized(0.8F, 2.4F)
                    .clientTrackingRange(10)
                    .build("stalker"));

    public static final RegistryObject<Item> STALKER_EGG = ITEMS.register("stalker_spawn_egg",
            () -> new ForgeSpawnEggItem(STALKER, 0x0D0806, 0x6B5040, new Item.Properties()));

    public static final RegistryObject<EntityType<LurkerEntity>> LURKER = ENTITIES.register("lurker",
            () -> EntityType.Builder.of(LurkerEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 3.0F)
                    .clientTrackingRange(10)
                    .build("lurker"));

    public static final RegistryObject<Item> LURKER_EGG = ITEMS.register("lurker_spawn_egg",
            () -> new ForgeSpawnEggItem(LURKER, 0x050505, 0xC9C7B5, new Item.Properties()));

    public static final RegistryObject<EntityType<VisitorEntity>> VISITOR = ENTITIES.register("visitor",
            () -> EntityType.Builder.of(VisitorEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 3.0F)
                    .clientTrackingRange(10)
                    .build("visitor"));

    public static final RegistryObject<EntityType<IntruderEntity>> INTRUDER = ENTITIES.register("intruder",
            () -> EntityType.Builder.of(IntruderEntity::new, MobCategory.MONSTER)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(8)
                    .build("intruder"));

    public static final RegistryObject<EntityType<PeekerEntity>> PEEKER = ENTITIES.register("peeker",
            () -> EntityType.Builder.of(PeekerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 0.6F)
                    .clientTrackingRange(8)
                    .build("peeker"));

    public static final RegistryObject<EntityType<ReacherEntity>> REACHER = ENTITIES.register("reacher",
            () -> EntityType.Builder.of(ReacherEntity::new, MobCategory.MONSTER)
                    .sized(0.5F, 2.0F)
                    .clientTrackingRange(8)
                    .build("reacher"));

    public static final RegistryObject<Item> PEEKER_EGG = ITEMS.register("peeker_spawn_egg",
            () -> new ForgeSpawnEggItem(PEEKER, 0x000000, 0xE8E8E8, new Item.Properties()));

    public static final RegistryObject<Item> VISITOR_EGG = ITEMS.register("visitor_spawn_egg",
            () -> new ForgeSpawnEggItem(VISITOR, 0x000000, 0x2A3140, new Item.Properties()));

    public static final RegistryObject<SoundEvent> CANCION = SOUNDS.register("cancion",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "cancion")));

    public static final RegistryObject<SoundEvent> SUSURROS = SOUNDS.register("susurros",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "susurros")));

    public static final RegistryObject<SoundEvent> RETO = SOUNDS.register("reto",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "reto")));

    public static final RegistryObject<SoundEvent> ERROR = SOUNDS.register("error",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "error")));

    public static final RegistryObject<SoundEvent> BRAZO = SOUNDS.register("brazo",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, "brazo")));

    public TheStalker() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::creativeTab);
        Network.register();
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(STALKER.get(), StalkerEntity.createAttributes().build());
        event.put(LURKER.get(), LurkerEntity.createAttributes().build());
        event.put(VISITOR.get(), VisitorEntity.createAttributes().build());
        event.put(INTRUDER.get(), IntruderEntity.createAttributes().build());
        event.put(PEEKER.get(), PeekerEntity.createAttributes().build());
        event.put(REACHER.get(), ReacherEntity.createAttributes().build());
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(STALKER_EGG);
            event.accept(LURKER_EGG);
            event.accept(VISITOR_EGG);
            event.accept(PEEKER_EGG);
        }
    }
}

package com.daldon.northernbiomes;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.level.block.grower.AbstractMegaTreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.util.RandomSource;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import java.util.function.Supplier;
import terrablender.api.Regions;

@Mod(NorthernBiomes.ID)
public final class NorthernBiomes {
    public static final String ID = "northern_biomes";
    public static ResourceLocation id(String path) { return new ResourceLocation(ID, path); }
    public static final ResourceKey<Biome> NORDIC_TAIGA = ResourceKey.create(Registries.BIOME, id("nordic_taiga"));
    public static final ResourceKey<Biome> GRAND_NORDIC_TAIGA = ResourceKey.create(Registries.BIOME, id("grand_nordic_taiga"));
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final BlockSetType SET = BlockSetType.register(new BlockSetType(ID + ":nordic_spruce"));
    public static final WoodType WOOD_TYPE = WoodType.register(new WoodType(ID + ":nordic_spruce", SET));

    private static BlockBehaviour.Properties props(Block block) { return BlockBehaviour.Properties.copy(block); }
    private static <T extends Block> RegistryObject<T> block(String name, Supplier<T> factory) {
        RegistryObject<T> block = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public static final RegistryObject<Block> NORDIC_LOAM = block("nordic_loam", () -> new Block(props(Blocks.COARSE_DIRT)));
    public static final RegistryObject<Block> NEEDLE_SOIL = block("needle_soil", () -> new Block(props(Blocks.COARSE_DIRT)));
    public static final DeferredRegister<com.mojang.serialization.Codec<? extends net.minecraftforge.common.world.BiomeModifier>> BIOME_MODIFIERS =
        DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, ID);
    public static final RegistryObject<com.mojang.serialization.Codec<? extends net.minecraftforge.common.world.BiomeModifier>> ALPINE_SPAWNS =
        BIOME_MODIFIERS.register("alpine_spawns", () -> com.mojang.serialization.Codec.unit(AlpineSpawns.INSTANCE));
    public static final RegistryObject<RotatedPillarBlock> STRIPPED_LOG = block("stripped_nordic_spruce_log", () -> new RotatedPillarBlock(props(Blocks.STRIPPED_SPRUCE_LOG)));
    public static final RegistryObject<RotatedPillarBlock> STRIPPED_WOOD = block("stripped_nordic_spruce_wood", () -> new RotatedPillarBlock(props(Blocks.STRIPPED_SPRUCE_WOOD)));
    private static class NordicLog extends RotatedPillarBlock {
        private final Supplier<? extends Block> stripped;
        NordicLog(Block base, Supplier<? extends Block> stripped) { super(props(base)); this.stripped = stripped; }
        @Override public BlockState getToolModifiedState(BlockState state, UseOnContext context, net.minecraftforge.common.ToolAction action, boolean simulate) {
            if (action == ToolActions.AXE_STRIP && context.getItemInHand().canPerformAction(action))
                return stripped.get().defaultBlockState().setValue(AXIS, state.getValue(AXIS));
            return super.getToolModifiedState(state, context, action, simulate);
        }
    }
    public static final RegistryObject<RotatedPillarBlock> LOG = block("nordic_spruce_log", () -> new NordicLog(Blocks.SPRUCE_LOG, STRIPPED_LOG));
    public static final RegistryObject<RotatedPillarBlock> WOOD = block("nordic_spruce_wood", () -> new NordicLog(Blocks.SPRUCE_WOOD, STRIPPED_WOOD));
    public static final RegistryObject<Block> PLANKS = block("nordic_spruce_planks", () -> new Block(props(Blocks.SPRUCE_PLANKS)));
    public static final RegistryObject<Block> STAIRS = block("nordic_spruce_stairs", () -> new StairBlock(() -> PLANKS.get().defaultBlockState(), props(Blocks.SPRUCE_STAIRS)));
    public static final RegistryObject<Block> SLAB = block("nordic_spruce_slab", () -> new SlabBlock(props(Blocks.SPRUCE_SLAB)));
    public static final RegistryObject<Block> FENCE = block("nordic_spruce_fence", () -> new FenceBlock(props(Blocks.SPRUCE_FENCE)));
    public static final RegistryObject<Block> FENCE_GATE = block("nordic_spruce_fence_gate", () -> new FenceGateBlock(props(Blocks.SPRUCE_FENCE_GATE), WOOD_TYPE));
    public static final RegistryObject<Block> DOOR = block("nordic_spruce_door", () -> new DoorBlock(props(Blocks.SPRUCE_DOOR), SET));
    public static final RegistryObject<Block> TRAPDOOR = block("nordic_spruce_trapdoor", () -> new TrapDoorBlock(props(Blocks.SPRUCE_TRAPDOOR), SET));
    public static final RegistryObject<Block> BUTTON = block("nordic_spruce_button", () -> new ButtonBlock(props(Blocks.SPRUCE_BUTTON), SET, 30, true));
    public static final RegistryObject<Block> PRESSURE_PLATE = block("nordic_spruce_pressure_plate", () -> new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING, props(Blocks.SPRUCE_PRESSURE_PLATE), SET));
    public static final RegistryObject<NordicGroundPlant> SHRUB = block("nordic_shrub", () -> new NordicGroundPlant(props(Blocks.FERN), true));
    public static final RegistryObject<NordicGroundPlant> GRASS = block("nordic_grass", () -> new NordicGroundPlant(props(Blocks.GRASS), false));
    public static final RegistryObject<LeavesBlock> LEAVES = block("nordic_spruce_leaves", () -> new LeavesBlock(props(Blocks.SPRUCE_LEAVES)));
    public static final RegistryObject<SaplingBlock> SAPLING = block("nordic_spruce_sapling", () -> new SaplingBlock(new AbstractMegaTreeGrower() {
        @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) { return treeKey("nordic_spruce_small"); }
        @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredMegaFeature(RandomSource random) { return treeKey("nordic_spruce_tree"); }
    }, props(Blocks.SPRUCE_SAPLING)));
    public static final RegistryObject<Block> SIGN = BLOCKS.register("nordic_spruce_sign", () -> new StandingSignBlock(props(Blocks.SPRUCE_SIGN), WOOD_TYPE));
    public static final RegistryObject<Block> WALL_SIGN = BLOCKS.register("nordic_spruce_wall_sign", () -> new WallSignBlock(props(Blocks.SPRUCE_WALL_SIGN), WOOD_TYPE));
    public static final RegistryObject<Block> HANGING_SIGN = BLOCKS.register("nordic_spruce_hanging_sign", () -> new CeilingHangingSignBlock(props(Blocks.SPRUCE_HANGING_SIGN), WOOD_TYPE));
    public static final RegistryObject<Block> WALL_HANGING_SIGN = BLOCKS.register("nordic_spruce_wall_hanging_sign", () -> new WallHangingSignBlock(props(Blocks.SPRUCE_WALL_HANGING_SIGN), WOOD_TYPE));
    public static final RegistryObject<Item> SIGN_ITEM = ITEMS.register("nordic_spruce_sign", () -> new SignItem(new Item.Properties().stacksTo(16), SIGN.get(), WALL_SIGN.get()));
    public static final RegistryObject<Item> HANGING_SIGN_ITEM = ITEMS.register("nordic_spruce_hanging_sign", () -> new HangingSignItem(HANGING_SIGN.get(), WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));
    public static final RegistryObject<EntityType<NordicBoat>> BOAT_ENTITY = ENTITIES.register("nordic_spruce_boat", () -> EntityType.Builder.<NordicBoat>of(NordicBoat::new, MobCategory.MISC).sized(1.375F, 0.5625F).clientTrackingRange(10).build(id("nordic_spruce_boat").toString()));
    public static final RegistryObject<EntityType<NordicBoat.WithChest>> CHEST_BOAT_ENTITY = ENTITIES.register("nordic_spruce_chest_boat", () -> EntityType.Builder.<NordicBoat.WithChest>of(NordicBoat.WithChest::new, MobCategory.MISC).sized(1.375F, 0.5625F).clientTrackingRange(10).build(id("nordic_spruce_chest_boat").toString()));
    public static final RegistryObject<Item> BOAT = ITEMS.register("nordic_spruce_boat", () -> new NordicBoat.Placer(false));
    public static final RegistryObject<Item> CHEST_BOAT = ITEMS.register("nordic_spruce_chest_boat", () -> new NordicBoat.Placer(true));
    public static final RegistryObject<EntityType<ReindeerEntity>> REINDEER = ENTITIES.register("reindeer", () -> EntityType.Builder.<ReindeerEntity>of(ReindeerEntity::new, MobCategory.CREATURE).sized(1.05F, 1.85F).clientTrackingRange(10).build(id("reindeer").toString()));
    public static final RegistryObject<Item> REINDEER_EGG = ITEMS.register("reindeer_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(REINDEER, 0x695447, 0xc3b794, new Item.Properties()) {
        @Override public EntityType<?> getType(net.minecraft.nbt.CompoundTag tag){ return tag!=null && tag.contains("EntityTag",10) && tag.getCompound("EntityTag").contains("id",8) ? super.getType(tag) : AlpineSpawns.preferredType(); }
    });
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> REINDEER_AMBIENT = sound("reindeer_ambient");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> REINDEER_HURT = sound("reindeer_hurt");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> REINDEER_DEATH = sound("reindeer_death");
    private static RegistryObject<net.minecraft.sounds.SoundEvent> sound(String name){return SOUNDS.register(name, () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id(name)));}
    public static final RegistryObject<Feature<?>> REINDEER_HERD = FEATURES.register("nordic_reindeer_herd", NordicReindeerHerdFeature::new);
    public static final RegistryObject<Feature<?>> UNDERGROWTH = FEATURES.register("nordic_undergrowth", NordicUndergrowthFeature::new);
    public static final RegistryObject<Feature<?>> TREE = FEATURES.register("nordic_spruce_tree", () -> new NordicTreeFeature(true));
    public static final RegistryObject<Feature<?>> SMALL_TREE = FEATURES.register("nordic_spruce_small", () -> new NordicTreeFeature(false));
    public static final RegistryObject<Feature<?>> FOREST_FLOOR = FEATURES.register("nordic_forest_floor", NordicForestFloorFeature::new);
    public static final RegistryObject<Block> SLED_LIGHT = BLOCKS.register("sled_light", () -> new SledLightBlock(BlockBehaviour.Properties.of().noCollission().noOcclusion().replaceable().noLootTable().lightLevel(state->13)));
    public static final RegistryObject<NordicCrop> POTATO_CROP = BLOCKS.register("nordic_potatoes", () -> new NordicCrop(props(Blocks.POTATOES), () -> NorthernBiomes.POTATO_SEEDS.get()));
    public static final RegistryObject<NordicCrop> CARROT_CROP = BLOCKS.register("nordic_carrots", () -> new NordicCrop(props(Blocks.CARROTS), () -> NorthernBiomes.CARROT_SEEDS.get()));
    public static final RegistryObject<NordicCrop> ONION_CROP = BLOCKS.register("nordic_onions", () -> new NordicCrop(props(Blocks.CARROTS), () -> NorthernBiomes.ONION_SEEDS.get()));
    public static final RegistryObject<Item> POTATO_SEEDS = ITEMS.register("nordic_potato_seeds", () -> new ItemNameBlockItem(POTATO_CROP.get(), new Item.Properties()));
    public static final RegistryObject<Item> CARROT_SEEDS = ITEMS.register("nordic_carrot_seeds", () -> new ItemNameBlockItem(CARROT_CROP.get(), new Item.Properties()));
    public static final RegistryObject<Item> ONION_SEEDS = ITEMS.register("nordic_onion_seeds", () -> new ItemNameBlockItem(ONION_CROP.get(), new Item.Properties()));
    private static RegistryObject<Item> food(String name,int nutrition,float saturation){
        return ITEMS.register(name,() -> new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(nutrition).saturationMod(saturation).build())));
    }
    public static final RegistryObject<Item> POTATO = food("nordic_potato",3,.45F), CARROT = food("nordic_carrot",4,.65F), ONION = food("nordic_onion",3,.55F);
    public static final RegistryObject<Item> BAKED_POTATO = food("baked_nordic_potato",7,.8F), ROASTED_CARROT=food("roasted_nordic_carrot",6,.8F), ROASTED_ONION=food("roasted_nordic_onion",6,.75F);
    public static final RegistryObject<Feature<?>> WILD_CROPS=FEATURES.register("nordic_wild_crops", NordicCropPatchFeature::new);
    public static final RegistryObject<EntityType<NordicSled>> SLED_ENTITY = ENTITIES.register("nordic_sled", () -> EntityType.Builder.<NordicSled>of(NordicSled::new,MobCategory.MISC).sized(1.85F,1.15F).clientTrackingRange(10).updateInterval(1).build(id("nordic_sled").toString()));
    public static final RegistryObject<EntityType<NordicSled>> CART_ENTITY = ENTITIES.register("nordic_wheeled_sled", () -> EntityType.Builder.<NordicSled>of(NordicSled::new,MobCategory.MISC).sized(1.85F,1.15F).clientTrackingRange(10).updateInterval(1).build(id("nordic_wheeled_sled").toString()));
    public static final RegistryObject<Item> SLED = ITEMS.register("nordic_sled", () -> new NordicSledItem(false));
    public static final RegistryObject<Item> CART = ITEMS.register("nordic_wheeled_sled", () -> new NordicSledItem(true));
    private static ResourceKey<ConfiguredFeature<?, ?>> treeKey(String name) { return ResourceKey.create(Registries.CONFIGURED_FEATURE, id(name)); }

    static final RegistryObject<CreativeModeTab> TAB = TABS.register("northern_biomes", () -> CreativeModeTab.builder()
        .title(net.minecraft.network.chat.Component.translatable("itemGroup.northern_biomes"))
        .icon(() -> new ItemStack(LOG.get())).displayItems((parameters, output) -> {
            for (var item : ITEMS.getEntries()) output.accept(item.get());
        }).build());

    public NorthernBiomes() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus); BIOME_MODIFIERS.register(bus); ITEMS.register(bus); FEATURES.register(bus); ENTITIES.register(bus); SOUNDS.register(bus); TABS.register(bus);
        bus.addListener(this::setup);
        bus.addListener(this::attributes);
        bus.addListener(this::spawns);
    }
    private void attributes(net.minecraftforge.event.entity.EntityAttributeCreationEvent event){event.put(REINDEER.get(),ReindeerEntity.attributes().build());}
    private void spawns(net.minecraftforge.event.entity.SpawnPlacementRegisterEvent event){
        event.register(REINDEER.get(), SpawnPlacements.Type.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ReindeerEntity::checkReindeerSpawn, net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            Regions.register(new NordicRegion());
            // Preserve all vanilla and previously registered modded sign blocks.
            var signs = new java.util.HashSet<>(BlockEntityType.SIGN.validBlocks);
            signs.add(SIGN.get()); signs.add(WALL_SIGN.get()); BlockEntityType.SIGN.validBlocks = java.util.Set.copyOf(signs);
            var hanging = new java.util.HashSet<>(BlockEntityType.HANGING_SIGN.validBlocks);
            hanging.add(HANGING_SIGN.get()); hanging.add(WALL_HANGING_SIGN.get()); BlockEntityType.HANGING_SIGN.validBlocks = java.util.Set.copyOf(hanging);
            for (RegistryObject<? extends Block> b : BLOCKS.getEntries()) {
                int encouragement = b == LEAVES ? 30 : b == LOG || b == WOOD || b == STRIPPED_LOG || b == STRIPPED_WOOD ? 5 : 5;
                int flammability = b == LEAVES ? 60 : b == LOG || b == WOOD || b == STRIPPED_LOG || b == STRIPPED_WOOD ? 5 : 20;
                if (b != SAPLING && b != GRASS && b != SHRUB && b != NORDIC_LOAM && b != NEEDLE_SOIL && b != POTATO_CROP && b != CARROT_CROP && b != ONION_CROP && b != SLED_LIGHT) ((FireBlock) Blocks.FIRE).setFlammable(b.get(), encouragement, flammability);
            }
        });
    }
}

package com.daldon.northernbiomes;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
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
    public static final ResourceKey<Biome> FROSTED_NORDIC_TAIGA = ResourceKey.create(Registries.BIOME, id("frosted_nordic_taiga"));
    public static final ResourceKey<Biome> GRAND_FROSTED_NORDIC_TAIGA = ResourceKey.create(Registries.BIOME, id("grand_frosted_nordic_taiga"));
    public static final ResourceKey<Biome> NORDIC_LAKE = ResourceKey.create(Registries.BIOME, id("nordic_lake"));
    public static final ResourceKey<Biome> FROSTED_NORDIC_MEADOW = ResourceKey.create(Registries.BIOME, id("frosted_nordic_meadow"));
    public static final ResourceKey<Biome> NORDIC_MEADOW = ResourceKey.create(Registries.BIOME, id("nordic_meadow"));
    public static final ResourceKey<Biome> NORDIC_TUNDRA = ResourceKey.create(Registries.BIOME, id("nordic_tundra"));
    public static final ResourceKey<Biome> FROZEN_NORDIC_TUNDRA = ResourceKey.create(Registries.BIOME, id("frozen_nordic_tundra"));
    public static final ResourceKey<Biome> GLACIAL_LAKES = ResourceKey.create(Registries.BIOME, id("glacial_lakes"));
    public static final ResourceKey<Biome> DEEP_FROZEN_TAIGA = ResourceKey.create(Registries.BIOME, id("deep_frozen_taiga"));
    public static final ResourceKey<Biome> NORDIC_MOUNTAINS = ResourceKey.create(Registries.BIOME, id("nordic_mountains"));
    public static boolean openLand(net.minecraft.core.Holder<Biome> biome) {
        return biome.is(NORDIC_MEADOW) || biome.is(FROSTED_NORDIC_MEADOW) || biome.is(NORDIC_TUNDRA) || biome.is(FROZEN_NORDIC_TUNDRA);
    }
    public static boolean barren(net.minecraft.core.Holder<Biome> biome) {
        return biome.is(DEEP_FROZEN_TAIGA);
    }
    public static boolean frosted(net.minecraft.core.Holder<Biome> biome) {
        return biome.is(FROSTED_NORDIC_TAIGA) || biome.is(GRAND_FROSTED_NORDIC_TAIGA) || biome.is(FROZEN_NORDIC_TUNDRA)
            || biome.is(GLACIAL_LAKES) || biome.is(FROSTED_NORDIC_MEADOW) || biome.is(DEEP_FROZEN_TAIGA) || biome.is(NORDIC_MOUNTAINS);
    }
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final BlockSetType SET = BlockSetType.register(new BlockSetType(ID + ":nordic_spruce"));
    public static final WoodType WOOD_TYPE = WoodType.register(new WoodType(ID + ":nordic_spruce", SET));

    static BlockBehaviour.Properties props(Block block) { return BlockBehaviour.Properties.copy(block); }
    static <T extends Block> RegistryObject<T> block(String name, Supplier<T> factory) {
        RegistryObject<T> block = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public static final RegistryObject<Block> NORDIC_LOAM = block("nordic_loam", () -> new Block(props(Blocks.COARSE_DIRT)));
    public static final RegistryObject<RotatedPillarBlock> TRACKED_SNOW = block("tracked_snow", () -> new RotatedPillarBlock(props(Blocks.SNOW_BLOCK)));
    public static final RegistryObject<Block> SNOW_SLAB = block("snow_slab", () -> new SlabBlock(props(Blocks.SNOW_BLOCK)));
    public static final RegistryObject<Block> SNOW_STAIRS = block("snow_stairs", () -> new StairBlock(Blocks.SNOW_BLOCK::defaultBlockState,props(Blocks.SNOW_BLOCK)));
    public static final RegistryObject<Block> TRACKED_SNOW_SLAB = block("tracked_snow_slab", () -> new SlabBlock(props(Blocks.SNOW_BLOCK)));
    public static final RegistryObject<Block> TRACKED_SNOW_STAIRS = block("tracked_snow_stairs", () -> new StairBlock(() -> TRACKED_SNOW.get().defaultBlockState(),props(Blocks.SNOW_BLOCK)));
    public static final RegistryObject<RotatedPillarBlock> HOLLOW_LOG = block("hollow_nordic_spruce_log", () ->
            new RotatedPillarBlock(props(Blocks.SPRUCE_LOG).noOcclusion()) {
                private final net.minecraft.world.phys.shapes.VoxelShape[] shells={
                    shell(box(0,3,3,16,13,13)),shell(box(3,0,3,13,16,13)),shell(box(3,3,0,13,13,16))};
                private net.minecraft.world.phys.shapes.VoxelShape shell(net.minecraft.world.phys.shapes.VoxelShape hole){
                    return net.minecraft.world.phys.shapes.Shapes.join(net.minecraft.world.phys.shapes.Shapes.block(),hole,net.minecraft.world.phys.shapes.BooleanOp.ONLY_FIRST);
                }
                @Override public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
                        net.minecraft.world.level.BlockGetter level,net.minecraft.core.BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext ctx){
                    return shells[state.getValue(AXIS).ordinal()];
                }
            });
    public static final RegistryObject<Block> NEEDLE_SOIL = block("needle_soil", () -> new Block(props(Blocks.COARSE_DIRT)));
    public static final RegistryObject<RotatedPillarBlock> STRIPPED_LOG = block("stripped_nordic_spruce_log", () -> new RotatedPillarBlock(props(Blocks.STRIPPED_SPRUCE_LOG)));
    public static final RegistryObject<RotatedPillarBlock> STRIPPED_WOOD = block("stripped_nordic_spruce_wood", () -> new RotatedPillarBlock(props(Blocks.STRIPPED_SPRUCE_WOOD)));
    static class NordicLog extends RotatedPillarBlock {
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
    public static final RegistryObject<Block> SKELETAL_REMAINS = block("skeletal_remains", () ->
            new Block(props(Blocks.BONE_BLOCK).noOcclusion().noCollission().strength(.4F)) {
                @Override public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
                        net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos,
                        net.minecraft.world.phys.shapes.CollisionContext ctx){return Block.box(1,0,0,15,4,16);}
            });
    public static final RegistryObject<AlpineIcicleBlock> ICE_ICICLE = block("ice_icicle", () -> new AlpineIcicleBlock(props(Blocks.PACKED_ICE).noOcclusion().strength(.65F).sound(SoundType.GLASS).requiresCorrectToolForDrops()));
    // Retired frozen tree IDs are compatibility aliases only; no new frozen species.
    public static final RegistryObject<LeavesBlock> FROZEN_LEAVES = block("frozen_nordic_spruce_leaves", () -> new LeavesBlock(props(Blocks.SPRUCE_LEAVES)));
    public static final RegistryObject<SaplingBlock> FROZEN_SAPLING = block("frozen_nordic_spruce_sapling", () -> new SaplingBlock(new net.minecraft.world.level.block.grower.AbstractTreeGrower() {
        @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) { return treeKey("nordic_spruce_small"); }
    }, props(Blocks.SPRUCE_SAPLING)) {
        @Override protected boolean mayPlaceOn(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) { return state.is(Blocks.SNOW_BLOCK)||super.mayPlaceOn(state,level,pos); }
    });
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
    public static final RegistryObject<Feature<?>> FROZEN_TREE = FEATURES.register("frozen_nordic_spruce", () -> new NordicTreeFeature(0));
    public static final RegistryObject<Feature<?>> MEDIUM_TREE = FEATURES.register("nordic_spruce_medium", () -> new NordicTreeFeature(1));
    public static final RegistryObject<Feature<?>> LANDFORM_CLEANUP = FEATURES.register("landform_cleanup", LandformCleanupFeature::new);
    public static final RegistryObject<Feature<?>> MOUNTAIN_FOREST = FEATURES.register("mountain_forest", MountainForestFeature::new);
    public static final RegistryObject<Feature<?>> CHESTNUT_TREE = FEATURES.register("chestnut_tree", ChestnutTreeFeature::new);
    public static final RegistryObject<Feature<?>> MIXED_SMALL = FEATURES.register("mixed_nordic_small", () -> new MixedNordicTreeFeature(false));
    public static final RegistryObject<Feature<?>> MIXED_GIANT = FEATURES.register("mixed_nordic_giant", () -> new MixedNordicTreeFeature(true));
    public static final RegistryObject<Feature<?>> UNDERGROWTH = FEATURES.register("nordic_undergrowth", NordicUndergrowthFeature::new);
    public static final RegistryObject<Feature<?>> TREE = FEATURES.register("nordic_spruce_tree", () -> new NordicTreeFeature(true));
    public static final RegistryObject<Feature<?>> SMALL_TREE = FEATURES.register("nordic_spruce_small", () -> new NordicTreeFeature(false));
    public static final RegistryObject<Feature<?>> FOREST_FLOOR = FEATURES.register("nordic_forest_floor", NordicForestFloorFeature::new);
    public static final RegistryObject<Feature<?>> FROSTED_FLOOR = FEATURES.register("frosted_forest_floor", () -> new FrostedLandscapeFeature(false));
    public static final RegistryObject<Feature<?>> SNOW_DRIFTS = FEATURES.register("frosted_snow_drifts", () -> new FrostedLandscapeFeature(true));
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
    public static final RegistryObject<Feature<?>> BARE_TREE = FEATURES.register("bare_nordic_spruce", BareNordicTreeFeature::new);
    public static final RegistryObject<Feature<?>> OPEN_LAND = FEATURES.register("nordic_open_land", NordicOpenLandFeature::new);
    public static final RegistryObject<Feature<?>> GLACIAL_LAKE = FEATURES.register("glacial_lake", GlacialLakeFeature::new);
    public static final RegistryObject<Feature<?>> LARGE_LANDFORMS = FEATURES.register("large_landforms", LargeLandformFeature::new);
    public static final RegistryObject<Feature<?>> WILD_CROPS=FEATURES.register("nordic_wild_crops", NordicCropPatchFeature::new);
    static ResourceKey<ConfiguredFeature<?, ?>> treeKey(String name) { return ResourceKey.create(Registries.CONFIGURED_FEATURE, id(name)); }

    static final RegistryObject<CreativeModeTab> TAB = TABS.register("northern_biomes", () -> CreativeModeTab.builder()
        .title(net.minecraft.network.chat.Component.translatable("itemGroup.northern_biomes"))
        .icon(() -> new ItemStack(LOG.get())).displayItems((parameters, output) -> {
            for (var item : ITEMS.getEntries()) {
                // Keep old registry IDs loadable but remove the retired species
                // from the creative inventory and all new feature generation.
                if(item.getId().getPath().startsWith("frozen_nordic_spruce_"))continue;
                output.accept(item.get());
            }
        }).build());

    public NorthernBiomes() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ChestnutWood.init();
        BLOCKS.register(bus); ITEMS.register(bus); FEATURES.register(bus); ENTITIES.register(bus); TABS.register(bus);
        bus.addListener(this::setup);
        bus.addListener(this::spawns);
    }
    private void spawns(SpawnPlacementRegisterEvent event){
        allowFrostedSpawn(event,EntityType.COW);
        allowFrostedSpawn(event,EntityType.PIG);
        allowFrostedSpawn(event,EntityType.SHEEP);
        allowFrostedSpawn(event,EntityType.CHICKEN);
        allowFrostedSpawn(event,EntityType.WOLF);
        allowFrostedSpawn(event,EntityType.FOX);
        allowFrostedSpawn(event,EntityType.RABBIT);
        allowFrostedSpawn(event,EntityType.POLAR_BEAR);
        // Preserve vanilla spawns outside our biomes, but deny normal wild
        // spawns in custom biomes even if another mod adds the animal to a table.
        event.register(EntityType.HORSE,(type,level,reason,pos,random)->{
            var b=level.getBiome(pos);
            return !wildSpawn(reason)||!isNorthern(b)||b.is(NORDIC_MEADOW);
        },SpawnPlacementRegisterEvent.Operation.AND);
        event.register(EntityType.LLAMA,(type,level,reason,pos,random)->
            !wildSpawn(reason)||!isNorthern(level.getBiome(pos)),SpawnPlacementRegisterEvent.Operation.AND);
        allowFrostedSpawn(event,EntityType.DONKEY);
        allowFrostedSpawn(event,EntityType.GOAT);
        event.register(EntityType.SALMON,(type,level,reason,pos,random)->(level.getBiome(pos).is(GLACIAL_LAKES)||level.getBiome(pos).is(NORDIC_LAKE)||level.getBiome(pos).is(NORDIC_MOUNTAINS))
            &&level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)
            &&level.getFluidState(pos.below()).is(net.minecraft.tags.FluidTags.WATER)
            &&level.getFluidState(pos.above()).is(net.minecraft.tags.FluidTags.WATER),SpawnPlacementRegisterEvent.Operation.OR);
    }
    private static boolean wildSpawn(net.minecraft.world.entity.MobSpawnType reason){
        return reason==net.minecraft.world.entity.MobSpawnType.NATURAL||reason==net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION;
    }
    private static boolean isNorthern(net.minecraft.core.Holder<Biome> biome){
        return biome.unwrapKey().map(k->k.location().getNamespace().equals(ID)).orElse(false);
    }
    private static <T extends Animal> void allowFrostedSpawn(SpawnPlacementRegisterEvent event,EntityType<T> type){
        // Include all Northern Biomes, not just taigas; retain the vanilla
        // predicates and let the normal biome spawn lists/caps control population.
        event.register(type,(entity,level,reason,pos,random)->{
            var biome=level.getBiome(pos);
            if(!biome.unwrapKey().map(k->k.location().getNamespace().equals(ID)).orElse(false))return false;
            var ground=level.getBlockState(pos.below());
            boolean soil=ground.is(net.minecraft.tags.BlockTags.DIRT)||ground.is(Blocks.SNOW_BLOCK)
                ||ground.is(Blocks.SNOW)&&level.getBlockState(pos.below(2)).is(Blocks.SNOW_BLOCK);
            boolean rock=(type.equals(EntityType.WOLF)||type.equals(EntityType.GOAT))&&
                (ground.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)||ground.is(Blocks.GRAVEL));
            boolean ice=type.equals(EntityType.POLAR_BEAR)&&(ground.is(Blocks.ICE)||ground.is(Blocks.PACKED_ICE)||ground.is(Blocks.BLUE_ICE));
            return (soil||rock||ice)&&level.getFluidState(pos).isEmpty()&&level.getRawBrightness(pos,0)>8;
        },SpawnPlacementRegisterEvent.Operation.OR);
    }
    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            Regions.register(new NordicRegion(false));
            Regions.register(new NordicRegion(true));
            // Preserve all vanilla and previously registered modded sign blocks.
            var signs = new java.util.HashSet<>(BlockEntityType.SIGN.validBlocks);
            signs.add(SIGN.get()); signs.add(WALL_SIGN.get()); BlockEntityType.SIGN.validBlocks = java.util.Set.copyOf(signs);
            var hanging = new java.util.HashSet<>(BlockEntityType.HANGING_SIGN.validBlocks);
            hanging.add(HANGING_SIGN.get()); hanging.add(WALL_HANGING_SIGN.get()); BlockEntityType.HANGING_SIGN.validBlocks = java.util.Set.copyOf(hanging);
            ChestnutWood.setup();
            for (RegistryObject<? extends Block> b : BLOCKS.getEntries()) {
                if(b.getId().getPath().contains("chestnut")||b.getId().getPath().contains("snow")||b==SKELETAL_REMAINS||b==ICE_ICICLE)continue;
                int encouragement = (b == LEAVES || b == FROZEN_LEAVES) ? 30 : b == LOG || b == WOOD || b == STRIPPED_LOG || b == STRIPPED_WOOD ? 5 : 5;
                int flammability = (b == LEAVES || b == FROZEN_LEAVES) ? 60 : b == LOG || b == WOOD || b == STRIPPED_LOG || b == STRIPPED_WOOD ? 5 : 20;
                if (b != SAPLING && b != FROZEN_SAPLING && b != GRASS && b != SHRUB && b != NORDIC_LOAM && b != TRACKED_SNOW && b != NEEDLE_SOIL && b != POTATO_CROP && b != CARROT_CROP && b != ONION_CROP) ((FireBlock) Blocks.FIRE).setFlammable(b.get(), encouragement, flammability);
            }
        });
    }
}

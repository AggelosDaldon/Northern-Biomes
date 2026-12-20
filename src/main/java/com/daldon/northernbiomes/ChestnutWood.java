package com.daldon.northernbiomes;

import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraftforge.registries.RegistryObject;

import static com.daldon.northernbiomes.NorthernBiomes.*;

public final class ChestnutWood {
    private static BlockBehaviour.Properties p(Block b){return props(b);}
    public static final BlockSetType SET=BlockSetType.register(new BlockSetType(ID+":chestnut"));
    public static final WoodType TYPE=WoodType.register(new WoodType(ID+":chestnut",SET));
    public static final RegistryObject<RotatedPillarBlock> STRIP_LOG=block("stripped_chestnut_log",()->new RotatedPillarBlock(p(Blocks.STRIPPED_OAK_LOG)));
    public static final RegistryObject<RotatedPillarBlock> STRIP_WOOD=block("stripped_chestnut_wood",()->new RotatedPillarBlock(p(Blocks.STRIPPED_OAK_WOOD)));
    public static final RegistryObject<RotatedPillarBlock> LOG=block("chestnut_log",()->new NordicLog(Blocks.OAK_LOG,STRIP_LOG));
    public static final RegistryObject<RotatedPillarBlock> WOOD=block("chestnut_wood",()->new NordicLog(Blocks.OAK_WOOD,STRIP_WOOD));
    public static final RegistryObject<Block> PLANKS=block("chestnut_planks",()->new Block(p(Blocks.OAK_PLANKS)));
    public static final RegistryObject<Block> STAIRS=block("chestnut_stairs",()->new StairBlock(()->PLANKS.get().defaultBlockState(),p(Blocks.OAK_STAIRS)));
    public static final RegistryObject<Block> SLAB=block("chestnut_slab",()->new SlabBlock(p(Blocks.OAK_SLAB)));
    public static final RegistryObject<Block> FENCE=block("chestnut_fence",()->new FenceBlock(p(Blocks.OAK_FENCE)));
    public static final RegistryObject<Block> GATE=block("chestnut_fence_gate",()->new FenceGateBlock(p(Blocks.OAK_FENCE_GATE),TYPE));
    public static final RegistryObject<Block> DOOR=block("chestnut_door",()->new DoorBlock(p(Blocks.OAK_DOOR),SET));
    public static final RegistryObject<Block> TRAPDOOR=block("chestnut_trapdoor",()->new TrapDoorBlock(p(Blocks.OAK_TRAPDOOR),SET));
    public static final RegistryObject<Block> BUTTON=block("chestnut_button",()->new ButtonBlock(p(Blocks.OAK_BUTTON),SET,30,true));
    public static final RegistryObject<Block> PLATE=block("chestnut_pressure_plate",()->new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING,p(Blocks.OAK_PRESSURE_PLATE),SET));
    public static final RegistryObject<LeavesBlock> LEAVES=block("chestnut_leaves",()->new LeavesBlock(p(Blocks.OAK_LEAVES)));
    public static final RegistryObject<SaplingBlock> SAPLING=block("chestnut_sapling",()->new SaplingBlock(new AbstractTreeGrower(){
        @Override protected ResourceKey<ConfiguredFeature<?,?>> getConfiguredFeature(RandomSource random,boolean flowers){return treeKey("chestnut_tree");}
    },p(Blocks.OAK_SAPLING)){
        @Override protected boolean mayPlaceOn(net.minecraft.world.level.block.state.BlockState state,net.minecraft.world.level.BlockGetter level,net.minecraft.core.BlockPos pos){return state.is(Blocks.SNOW_BLOCK)||super.mayPlaceOn(state,level,pos);}
    });
    public static final RegistryObject<Block> SIGN=BLOCKS.register("chestnut_sign",()->new StandingSignBlock(p(Blocks.OAK_SIGN),TYPE));
    public static final RegistryObject<Block> WALL_SIGN=BLOCKS.register("chestnut_wall_sign",()->new WallSignBlock(p(Blocks.OAK_WALL_SIGN),TYPE));
    public static final RegistryObject<Block> HANGING=BLOCKS.register("chestnut_hanging_sign",()->new CeilingHangingSignBlock(p(Blocks.OAK_HANGING_SIGN),TYPE));
    public static final RegistryObject<Block> WALL_HANGING=BLOCKS.register("chestnut_wall_hanging_sign",()->new WallHangingSignBlock(p(Blocks.OAK_WALL_HANGING_SIGN),TYPE));
    public static final RegistryObject<Item> SIGN_ITEM=ITEMS.register("chestnut_sign",()->new SignItem(new Item.Properties().stacksTo(16),SIGN.get(),WALL_SIGN.get()));
    public static final RegistryObject<Item> HANGING_ITEM=ITEMS.register("chestnut_hanging_sign",()->new HangingSignItem(HANGING.get(),WALL_HANGING.get(),new Item.Properties().stacksTo(16)));
    public static final RegistryObject<EntityType<NordicBoat>> BOAT_ENTITY=ENTITIES.register("chestnut_boat",()->EntityType.Builder.<NordicBoat>of(NordicBoat::new,MobCategory.MISC).sized(1.375F,.5625F).clientTrackingRange(10).build(id("chestnut_boat").toString()));
    public static final RegistryObject<EntityType<NordicBoat.WithChest>> CHEST_BOAT_ENTITY=ENTITIES.register("chestnut_chest_boat",()->EntityType.Builder.<NordicBoat.WithChest>of(NordicBoat.WithChest::new,MobCategory.MISC).sized(1.375F,.5625F).clientTrackingRange(10).build(id("chestnut_chest_boat").toString()));
    public static final RegistryObject<Item> BOAT=ITEMS.register("chestnut_boat",()->new NordicBoat.Placer(false,true));
    public static final RegistryObject<Item> CHEST_BOAT=ITEMS.register("chestnut_chest_boat",()->new NordicBoat.Placer(true,true));
    static void init(){}
    static void setup(){
        var signs=new java.util.HashSet<>(BlockEntityType.SIGN.validBlocks);signs.add(SIGN.get());signs.add(WALL_SIGN.get());BlockEntityType.SIGN.validBlocks=java.util.Set.copyOf(signs);
        var hanging=new java.util.HashSet<>(BlockEntityType.HANGING_SIGN.validBlocks);hanging.add(HANGING.get());hanging.add(WALL_HANGING.get());BlockEntityType.HANGING_SIGN.validBlocks=java.util.Set.copyOf(hanging);
        FireBlock fire=(FireBlock)Blocks.FIRE;
        for(RegistryObject<? extends Block> b:BLOCKS.getEntries()){
            if(!b.getId().getPath().contains("chestnut")||b==SAPLING)continue;
            boolean log=b==LOG||b==WOOD||b==STRIP_LOG||b==STRIP_WOOD;
            fire.setFlammable(b.get(),b==LEAVES?30:5,b==LEAVES?60:log?5:20);
        }
    }
}

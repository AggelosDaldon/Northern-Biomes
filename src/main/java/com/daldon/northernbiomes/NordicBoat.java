package com.daldon.northernbiomes;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.stats.Stats;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraftforge.network.NetworkHooks;

public final class NordicBoat extends Boat {
    public NordicBoat(EntityType<? extends Boat> type, Level level) { super(type, level); setVariant(Type.SPRUCE); }
    @Override public Item getDropItem() { return getType()==ChestnutWood.BOAT_ENTITY.get()?ChestnutWood.BOAT.get():NorthernBiomes.BOAT.get(); }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public ItemEntity spawnAtLocation(ItemLike item) { return super.spawnAtLocation(item == Blocks.SPRUCE_PLANKS ? (getType()==ChestnutWood.BOAT_ENTITY.get()||getType()==ChestnutWood.CHEST_BOAT_ENTITY.get()?ChestnutWood.PLANKS.get():NorthernBiomes.PLANKS.get()) : item); }
    public static final class WithChest extends ChestBoat {
        public WithChest(EntityType<? extends Boat> type, Level level) { super(type, level); setVariant(Type.SPRUCE); }
        @Override public Item getDropItem() { return getType()==ChestnutWood.CHEST_BOAT_ENTITY.get()?ChestnutWood.CHEST_BOAT.get():NorthernBiomes.CHEST_BOAT.get(); }
        @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
        @Override public ItemEntity spawnAtLocation(ItemLike item) { return super.spawnAtLocation(item == Blocks.SPRUCE_PLANKS ? (getType()==ChestnutWood.BOAT_ENTITY.get()||getType()==ChestnutWood.CHEST_BOAT_ENTITY.get()?ChestnutWood.PLANKS.get():NorthernBiomes.PLANKS.get()) : item); }
    }
    public static final class Placer extends Item {
        private final boolean chest,chestnut;
        public Placer(boolean chest) { this(chest,false); }
        public Placer(boolean chest,boolean chestnut) { super(new Item.Properties().stacksTo(1)); this.chest = chest; this.chestnut=chestnut; }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            HitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
            if (!(hit instanceof BlockHitResult) || hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
            Vec3 look = player.getViewVector(1F);
            for (Entity e : level.getEntities(player, player.getBoundingBox().expandTowards(look.scale(5)).inflate(1), Entity::isPickable)) {
                if (e.getBoundingBox().inflate(e.getPickRadius()).contains(player.getEyePosition())) return InteractionResultHolder.pass(stack);
            }
            Boat boat = chestnut?(chest?ChestnutWood.CHEST_BOAT_ENTITY.get().create(level):ChestnutWood.BOAT_ENTITY.get().create(level)):(chest ? NorthernBiomes.CHEST_BOAT_ENTITY.get().create(level) : NorthernBiomes.BOAT_ENTITY.get().create(level));
            if (boat == null) return InteractionResultHolder.fail(stack);
            Vec3 p = hit.getLocation(); boat.setPos(p.x, p.y, p.z); boat.setYRot(player.getYRot());
            if (!level.noCollision(boat, boat.getBoundingBox())) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide) {
                if (!level.addFreshEntity(boat)) return InteractionResultHolder.fail(stack);
                level.gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.ENTITY_PLACE, p);
                if (!player.getAbilities().instabuild) stack.shrink(1);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }
}

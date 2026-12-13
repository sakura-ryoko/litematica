package fi.dy.masa.litematica.materials;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import com.google.common.collect.ImmutableList;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

import fi.dy.masa.malilib.util.data.DataBlockUtils;
import fi.dy.masa.malilib.util.game.BlockUtils;
import fi.dy.masa.malilib.util.nbt.NbtView;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.CachedTagManager;
import fi.dy.masa.litematica.util.ItemUtils;
import fi.dy.masa.litematica.world.SchematicWorldHandler;

public class MaterialCache
{
    private static final MaterialCache INSTANCE = new MaterialCache();

    protected final IdentityHashMap<BlockState, ItemStack> buildItemsForStates = new IdentityHashMap<>();
    protected final IdentityHashMap<BlockState, ItemStack> displayItemsForStates = new IdentityHashMap<>();
    protected final HashMap<MaterialListBlockEntityInfo, ItemStack> buildItemsForBlockEntities = new HashMap<>();
    protected final HashMap<MaterialListBlockEntityInfo, ItemStack> displayItemsForBlockEntities = new HashMap<>();
    protected final HashMap<MaterialListEntityInfo, ItemStack> buildItemsForEntities = new HashMap<>();
    protected final HashMap<MaterialListEntityInfo, ItemStack> displayItemsForEntities = new HashMap<>();

    private MaterialCache() {}

    public static MaterialCache getInstance()
    {
        return INSTANCE;
    }

    public void clearCache()
    {
        this.buildItemsForStates.clear();
        this.displayItemsForStates.clear();
        this.buildItemsForBlockEntities.clear();
        this.displayItemsForBlockEntities.clear();
        this.buildItemsForEntities.clear();
        this.displayItemsForEntities.clear();
    }

    public ItemStack getRequiredBuildItemForState(BlockState state)
    {
        ItemStack stack = this.buildItemsForStates.get(state);

        if (stack == null || ItemUtils.isStale(stack))
        {
            stack = this.getItemForStateFromWorld(state, true);
        }

        return stack;
    }

    public ItemStack getRequiredBuildItemForState(BlockState state, @Nullable Level world, BlockPos pos)
    {
        ItemStack stack = this.buildItemsForStates.get(state);

        if (stack == null || ItemUtils.isStale(stack))
        {
            stack = this.getItemForStateFromWorld(state, world, pos, true);
        }

        return stack;
    }

    public ItemStack getItemForDisplayNameForState(BlockState state)
    {
        ItemStack stack = this.displayItemsForStates.get(state);

        if (stack == null || ItemUtils.isStale(stack))
        {
            stack = this.getItemForStateFromWorld(state, false);
        }

        return stack;
    }

    public ItemStack getRequiredBuildItemForBlockEntity(MaterialListBlockEntityInfo info)
    {
        return this.getRequiredBuildItemForBlockEntity(info, null);
    }

    public ItemStack getRequiredBuildItemForBlockEntity(MaterialListBlockEntityInfo info, @Nullable Level world)
    {
        ItemStack stack = this.buildItemsForBlockEntities.get(info);

        if (stack == null)
        {
            stack = this.getItemForBlockEntityFromWorld(info, world, true);
        }

        return stack;
    }

    public ItemStack getItemForDisplayNameForBlockEntity(MaterialListBlockEntityInfo info)
    {
        ItemStack stack = this.displayItemsForBlockEntities.get(info);

        if (stack == null)
        {
            stack = this.getItemForBlockEntityFromWorld(info, false);
        }

        return stack;
    }

    public ItemStack getRequiredBuildItemForEntity(MaterialListEntityInfo info)
    {
        return this.getRequiredBuildItemForEntity(info, null);
    }

    public ItemStack getRequiredBuildItemForEntity(MaterialListEntityInfo info, @Nullable Level world)
    {
        ItemStack stack = this.buildItemsForEntities.get(info);

        if (stack == null)
        {
            stack = this.getItemForEntityFromWorld(info, world, true);
        }

        return stack;
    }

    public ItemStack getItemForDisplayNameForEntity(MaterialListEntityInfo info)
    {
        ItemStack stack = this.displayItemsForEntities.get(info);

        if (stack == null)
        {
            stack = this.getItemForEntityFromWorld(info, false);
        }

        return stack;
    }

    protected ItemStack getItemForStateFromWorld(BlockState state, boolean isBuildItem)
    {
        return getItemForStateFromWorld(state, null, BlockPos.ZERO, isBuildItem);
    }

    protected ItemStack getItemForStateFromWorld(BlockState state, @Nullable Level world, BlockPos pos, boolean isBuildItem)
    {
        ItemStack stack = isBuildItem ? this.getStateToItemOverride(state) : null;

        if (stack == null)
        {
            if (world == null)
            {
                stack = state.getBlock().asItem().getDefaultInstance();
            }
            else
            {
//                stack = ((IMixinAbstractBlock) state.getBlock()).litematica_getPickStack(world, pos, state, true);
                stack = state.getCloneItemStack(world, pos, true);
            }
        }

        if (stack == null || stack.isEmpty())
        {
            stack = ItemStack.EMPTY;
        }
        else
        {
            this.overrideStackSize(state, stack);
        }

        if (isBuildItem)
        {
            this.buildItemsForStates.put(state, stack);
        }
        else
        {
            this.displayItemsForStates.put(state, stack);
        }

        return stack;
    }

    protected ItemStack getItemForBlockEntityFromWorld(MaterialListBlockEntityInfo info, boolean isBuildItem)
    {
        return this.getItemForBlockEntityFromWorld(info, null, isBuildItem);
    }

    protected ItemStack getItemForBlockEntityFromWorld(MaterialListBlockEntityInfo info, @Nullable Level world, boolean isBuildItem)
    {
        ItemStack stack = null;

        if (stack == null)
        {
            stack = info.pickStack().copy();
        }

        if (info.state().hasBlockEntity())
        {
            // This seems ... wrong
            BlockEntityType<?> type = DataBlockUtils.getBlockEntityType(info.data());

            if (type != null)
            {
                RegistryAccess registry = SchematicWorldHandler.INSTANCE.getRegistryManager();

                if (registry != null)
                {
                    BlockEntity te = type.create(info.pos(), info.state());

                    if (te != null)
                    {
                        NbtView view = NbtView.getReader(info.data(), registry);
                        te.loadWithComponents(view.getReader());

                        if (world != null)
                        {
                            stack = info.state().getCloneItemStack(world, info.pos(), true);
                        }

                        if (!Configs.Generic.MATERIAL_LIST_IGNORE_ENTITY_DATA.getBooleanValue() ||
                            CachedTagManager.isOnEntityDataWhitelist(stack.typeHolder()))
                        {
                            BlockUtils.setStackNbt(stack, te, registry);
                        }

                        if (stack.getComponentsPatch().size() > 1 && stack.has(DataComponents.BLOCK_ENTITY_DATA))
                        {
                            stack.remove(DataComponents.BLOCK_ENTITY_DATA);
                        }

                        info = new MaterialListBlockEntityInfo(info.pos(), info.state(), info.data().copy(), stack.copy(), info.hasData());
                    }
                }
            }
        }

        if (stack == null || stack.isEmpty())
        {
            stack = ItemStack.EMPTY;
        }

        if (isBuildItem)
        {
            this.buildItemsForBlockEntities.put(info, stack);
        }
        else
        {
            this.displayItemsForBlockEntities.put(info, stack);
        }

        return stack;
    }

    protected ItemStack getItemForEntityFromWorld(MaterialListEntityInfo info, boolean isBuildItem)
    {
        return this.getItemForEntityFromWorld(info, null, isBuildItem);
    }

    protected ItemStack getItemForEntityFromWorld(MaterialListEntityInfo info, @Nullable Level world, boolean isBuildItem)
    {
        ItemStack stack = null;

        if (world == null)
        {
            stack = info.pickStack().copy();
        }
        else
        {
            // This seems ... wrong
            NbtView view = NbtView.getReader(info.data(), world.registryAccess());
            Optional<Entity> opt = EntityType.create(view.getReader(), world, new EntitySpawnRequest(EntitySpawnReason.LOAD, true));

            if (opt.isPresent())
            {
                Entity entity = opt.get();
                stack = entity.getPickResult();

                if (stack != null && !stack.isEmpty())
                {
                    info = new MaterialListEntityInfo(info.pos(), info.data(), stack.copy(), info.hasData());
                }
            }
        }

        if (stack == null || stack.isEmpty())
        {
            stack = ItemStack.EMPTY;
        }

        if (isBuildItem)
        {
            this.buildItemsForEntities.put(info, stack);
        }
        else
        {
            this.displayItemsForEntities.put(info, stack);
        }

        return stack;
    }

    public BlockState getReverseState(ItemStack stack)
    {
        for (Map.Entry<BlockState, ItemStack> entry : this.buildItemsForStates.entrySet())
        {
            if (ItemStack.isSameItemSameComponents(entry.getValue(),  stack))
            {
                return entry.getKey();
            }
        }

        return null;
    }

    public MaterialListBlockEntityInfo getReverseBlockEntityInfo(ItemStack stack)
    {
        for (Map.Entry<MaterialListBlockEntityInfo, ItemStack> entry : this.buildItemsForBlockEntities.entrySet())
        {
            if (ItemStack.isSameItemSameComponents(entry.getValue(),  stack))
            {
                return entry.getKey();
            }
        }

        return null;
    }

    public MaterialListEntityInfo getReverseEntityInfo(ItemStack stack)
    {
        for (Map.Entry<MaterialListEntityInfo, ItemStack> entry : this.buildItemsForEntities.entrySet())
        {
            if (ItemStack.isSameItemSameComponents(entry.getValue(),  stack))
            {
                return entry.getKey();
            }
        }

        return null;
    }

    public boolean requiresMultipleItems(BlockState state)
    {
        Block block = state.getBlock();
        if (block instanceof FlowerPotBlock && block != Blocks.FLOWER_POT)
        {
            return true;
        }
        // Block Entity Stuff?
//        else if (block instanceof LecternBlock && state.get(LecternBlock.HAS_BOOK))
//        {
//            return true;
//        }
//        else if (block instanceof ChiseledBookshelfBlock)
//        {
//            for (BooleanProperty prop : ChiseledBookshelfBlock.SLOT_OCCUPIED_PROPERTIES)
//            {
//                if (state.get(prop))
//                {
//                    return true;
//                }
//            }
//
//            return false;
//        }
        else
        {
            return block instanceof AbstractCauldronBlock && block != Blocks.CAULDRON;
        }
    }

//    public ImmutableList<ItemStack> getItems(BlockState state)
//    {
//        return this.getItems(state, this.checkPos);
//    }

    public ImmutableList<ItemStack> getItems(BlockState state)
    {
        Block block = state.getBlock();

        if (block instanceof FlowerPotBlock && block != Blocks.FLOWER_POT)
        {
            Block pottedBlock = ((FlowerPotBlock) block).getPotted();

            return ImmutableList.of(new ItemStack(Blocks.FLOWER_POT),
                                    pottedBlock.equals(Blocks.AIR)
                                    ? ItemStack.EMPTY
                                    : pottedBlock.asItem().getDefaultInstance()
            );

//            return ImmutableList.of(new ItemStack(Blocks.FLOWER_POT), ((IMixinAbstractBlock) block).litematica_getPickStack(world, pos, state, false));
        }
        else if (block instanceof AbstractCauldronBlock && block != Blocks.CAULDRON)
        {
            if (block instanceof LavaCauldronBlock)
            {
                return ImmutableList.of(new ItemStack(Blocks.CAULDRON), new ItemStack(Items.LAVA_BUCKET));
            }
            else if (block == Blocks.POWDER_SNOW_CAULDRON)
            {
                return ImmutableList.of(new ItemStack(Blocks.CAULDRON), new ItemStack(Items.POWDER_SNOW_BUCKET));
            }
            else if (block == Blocks.WATER_CAULDRON)
            {
                final int level = state.getValue(LayeredCauldronBlock.LEVEL);

                return switch (level)
                {
                    case 1 ->
                            ImmutableList.of(new ItemStack(Blocks.CAULDRON), PotionContents.createItemStack(Items.POTION, Potions.WATER));
                    case 2 ->
                            ImmutableList.of(new ItemStack(Blocks.CAULDRON), PotionContents.createItemStack(Items.POTION, Potions.WATER), PotionContents.createItemStack(Items.POTION, Potions.WATER));
                    case 3 ->
                            ImmutableList.of(new ItemStack(Blocks.CAULDRON), new ItemStack(Items.WATER_BUCKET));
                    default ->
                            ImmutableList.of(new ItemStack(Blocks.CAULDRON));
                };
            }
        }

        return ImmutableList.of(this.getRequiredBuildItemForState(state));
    }

    @Nullable
    protected ItemStack getStateToItemOverride(BlockState state)
    {
        Block block = state.getBlock();

        if (block == Blocks.PISTON_HEAD ||
            block == Blocks.MOVING_PISTON ||
            block == Blocks.NETHER_PORTAL ||
            block == Blocks.END_PORTAL ||
            block == Blocks.END_GATEWAY)
        {
            return ItemStack.EMPTY;
        }
        else if (block == Blocks.FARMLAND)
        {
            return new ItemStack(Blocks.DIRT);
        }
        else if (block == Blocks.BROWN_MUSHROOM_BLOCK)
        {
            return new ItemStack(Blocks.BROWN_MUSHROOM_BLOCK);
        }
        else if (block == Blocks.RED_MUSHROOM_BLOCK)
        {
            return new ItemStack(Blocks.RED_MUSHROOM_BLOCK);
        }
        else if (block == Blocks.LAVA)
        {
            if (state.getValue(LiquidBlock.LEVEL) == 0)
            {
                return new ItemStack(Items.LAVA_BUCKET);
            }
            else
            {
                return ItemStack.EMPTY;
            }
        }
        else if (block == Blocks.WATER)
        {
            if (state.getValue(LiquidBlock.LEVEL) == 0)
            {
                return new ItemStack(Items.WATER_BUCKET);
            }
            else
            {
                return ItemStack.EMPTY;
            }
        }
        else if (block instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER)
        {
            return ItemStack.EMPTY;
        }
        else if (block instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD)
        {
            return ItemStack.EMPTY;
        }
        else if (block instanceof DoublePlantBlock && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER)
        {
            return ItemStack.EMPTY;
        }

        return null;
    }

    protected void overrideStackSize(BlockState state, ItemStack stack)
    {
        Block block = state.getBlock();

        if (block instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE)
        {
            stack.setCount(2);
        }
        else if (block == Blocks.SNOW)
        {
            stack.setCount(state.getValue(SnowLayerBlock.LAYERS));
        }
        else if (block instanceof TurtleEggBlock)
        {
            stack.setCount(state.getValue(TurtleEggBlock.EGGS));
        }
        else if (block instanceof SeaPickleBlock)
        {
            stack.setCount(state.getValue(SeaPickleBlock.PICKLES));
        }
        else if (block instanceof CandleBlock)
        {
            stack.setCount(state.getValue(CandleBlock.CANDLES));
        }
        else if (block instanceof MultifaceSpreadeableBlock)
        {
            stack.setCount(MultifaceSpreadeableBlock.availableFaces(state).size());
        }
    }
}

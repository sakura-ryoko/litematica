package fi.dy.masa.litematica.materials;

import javax.annotation.Nullable;
import org.apache.commons.lang3.tuple.Pair;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import fi.dy.masa.malilib.util.data.DataBlockUtils;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import fi.dy.masa.malilib.util.data.tag.converter.DataConverterNbt;
import fi.dy.masa.malilib.util.game.BlockUtils;
import fi.dy.masa.malilib.util.nbt.NbtView;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.CachedTagManager;
import fi.dy.masa.litematica.data.EntityDataManager;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import fi.dy.masa.litematica.world.WorldSchematic;

public record MaterialListBlockEntityInfo(BlockPos pos, BlockState state, CompoundData data, ItemStack pickStack,
                                          boolean hasData)
{
    @Nullable
    public static MaterialListBlockEntityInfo create(Level level, BlockPos pos, BlockState state)
    {
        if (state.isAir()) { return null; }
        if (level instanceof WorldSchematic ws)
        {
            return createFromSchematic(ws, pos, state);
        }

        BlockEntity te = level.getChunkAt(pos).getBlockEntity(pos);

        if (te != null)
        {
            ItemStack pickStack = state.getCloneItemStack(level, pos, true);

            if (!pickStack.isEmpty())
            {
                Pair<BlockEntity, CompoundData> pair = EntityDataManager.getInstance().requestBlockEntity(level, pos);
                CompoundData data;

                if (pair != null)
                {
                    data = pair.getRight();

                    BlockEntityType<?> type = DataBlockUtils.getBlockEntityType(data);

                    if (type != null && !data.isEmpty())
                    {
                        te = type.create(pos, state);
                        NbtView view = NbtView.getReader(data, level.registryAccess());
                        te.loadWithComponents(view.getReader());

                        if (!Configs.Generic.MATERIAL_LIST_IGNORE_ENTITY_DATA.getBooleanValue() ||
                            CachedTagManager.isOnEntityDataWhitelist(pickStack.typeHolder()))
                        {
                            BlockUtils.setStackNbt(pickStack, te, level.registryAccess());
                        }

                        if (pickStack.getComponentsPatch().size() > 1 && pickStack.has(DataComponents.BLOCK_ENTITY_DATA))
                        {
                            pickStack.remove(DataComponents.BLOCK_ENTITY_DATA);
                        }

                        return new MaterialListBlockEntityInfo(pos, state, data.copy(), pickStack.copy(), true);
                    }
                }
                else
                {
                    data = DataConverterNbt.fromVanillaCompound(te.saveWithFullMetadata(level.registryAccess()));

                    if (!Configs.Generic.MATERIAL_LIST_IGNORE_ENTITY_DATA.getBooleanValue() ||
                        CachedTagManager.isOnEntityDataWhitelist(pickStack.typeHolder()))
                    {
                        BlockUtils.setStackNbt(pickStack, te, level.registryAccess());
                    }

                    if (pickStack.getComponentsPatch().size() > 1 && pickStack.has(DataComponents.BLOCK_ENTITY_DATA))
                    {
                        pickStack.remove(DataComponents.BLOCK_ENTITY_DATA);
                    }

                    return new MaterialListBlockEntityInfo(pos, state, data.copy(), pickStack.copy(), false);
                }
            }
        }

        return null;
    }

    @Nullable
    public static MaterialListBlockEntityInfo createFromSchematic(WorldSchematic level, BlockPos pos, BlockState state)
    {
        if (state.isAir()) { return null; }
        BlockEntity te = level.getChunkAt(pos).getBlockEntity(pos);

        if (te != null)
        {
            ItemStack pickStack = state.getCloneItemStack(level, pos, true);
            CompoundData data = DataConverterNbt.fromVanillaCompound(te.saveWithFullMetadata(level.registryAccess()));

            if (!Configs.Generic.MATERIAL_LIST_IGNORE_ENTITY_DATA.getBooleanValue() ||
                CachedTagManager.isOnEntityDataWhitelist(pickStack.typeHolder()))
            {
                BlockUtils.setStackNbt(pickStack, te, level.registryAccess());
            }

            if (pickStack.getComponentsPatch().size() > 1 && pickStack.has(DataComponents.BLOCK_ENTITY_DATA))
            {
                pickStack.remove(DataComponents.BLOCK_ENTITY_DATA);
            }

            return new MaterialListBlockEntityInfo(pos, state, data.copy(), pickStack.copy(), true);
        }

        return null;
    }

    public MaterialListInfoResult compare(MaterialListBlockEntityInfo o)
    {
        if (this.pos().equals(o.pos()))
        {
            if (this.state().equals(o.state()))
            {
                BlockEntityType<?> type = DataBlockUtils.getBlockEntityType(this.data());
                BlockEntityType<?> oType = DataBlockUtils.getBlockEntityType(o.data());

                if ((type != null && oType != null) && type.equals(oType))
                {
                    if (this.hasData() && o.hasData())
                    {
                        return this.compareData(type, oType, o.data());
                    }
                    else if (this.hasData() != o.hasData())
                    {
                        return MaterialListInfoResult.MISMATCH_DATA;
                    }

                    return MaterialListInfoResult.MATCHED_NO_DATA;
                }

                return MaterialListInfoResult.WRONG_TYPE;
            }

            return MaterialListInfoResult.WRONG_STATE;
        }

        return MaterialListInfoResult.WRONG_POS;
    }

    public MaterialListInfoResult compare(BlockEntity o, boolean hasData)
    {
        if (this.pos().equals(o.getBlockPos()))
        {
            if (this.state().equals(o.getBlockState()))
            {
                BlockEntityType<?> type = DataBlockUtils.getBlockEntityType(this.data());
                BlockEntityType<?> oType = o.getType();

                if (type != null && type.equals(oType))
                {
                    RegistryAccess registry = SchematicWorldHandler.INSTANCE.getRegistryManager();

                    if (registry != null)
                    {
                        CompoundData data = DataConverterNbt.fromVanillaCompound(o.saveWithFullMetadata(registry));

                        if (this.hasData() && !data.isEmpty())
                        {
                            return this.compareData(type, oType, data);
                        }
                        else if (this.hasData() != hasData)
                        {
                            return MaterialListInfoResult.MISMATCH_DATA;
                        }
                    }

                    return MaterialListInfoResult.MATCHED_NO_DATA;
                }

                return MaterialListInfoResult.WRONG_TYPE;
            }

            return MaterialListInfoResult.WRONG_STATE;
        }

        return MaterialListInfoResult.WRONG_POS;
    }

    public MaterialListInfoResult compareData(BlockEntityType<?> type, BlockEntityType<?> oType, CompoundData o)
    {
        if (!this.compareInv(type, oType, o))
        {
            return MaterialListInfoResult.MISMATCH_INVENTORY;
        }

        // TODO - Terrible Matching method
        if (this.data().size() != o.size() ||
            this.data().sizeInBytes() != o.sizeInBytes())
        {
            return MaterialListInfoResult.WRONG_DATA;
        }

        // Potentially exact match anyway without a deeper check
        return MaterialListInfoResult.MATCHED;
    }

    // TODO -- Compare Inv
    public boolean compareInv(BlockEntityType<?> type, BlockEntityType<?> oType, CompoundData o)
    {
        return true;
    }

    @Override
    public boolean equals(Object o)
    {
        if (o == this) { return true; }
        if (!(o instanceof MaterialListBlockEntityInfo other)) { return false; }
        return this.compare(other) == MaterialListInfoResult.MATCHED;
    }

    @Override
    public int hashCode()
    {
        int hash = 7;

        hash = 31 * hash + this.pos().hashCode();
        hash = 31 * hash + this.state().hashCode();
        hash = 31 * hash + this.data().hashCode();
        hash = 31 * hash + this.pickStack().getItem().hashCode();
        hash = 31 * hash + this.pickStack().getCount();
        hash = 31 * hash + this.pickStack().getComponents().hashCode();
        hash = 31 * hash + Boolean.hashCode(this.hasData());

        return hash;
    }
}

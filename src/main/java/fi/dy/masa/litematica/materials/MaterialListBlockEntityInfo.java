package fi.dy.masa.litematica.materials;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import fi.dy.masa.malilib.util.data.tag.CompoundData;

public record MaterialListBlockEntityInfo(BlockPos pos, BlockState state, CompoundData data, ItemStack pickStack, boolean hasData)
{
}

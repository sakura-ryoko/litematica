package fi.dy.masa.litematica.materials;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import fi.dy.masa.malilib.util.data.DataBlockUtils;
import fi.dy.masa.malilib.util.data.tag.CompoundData;

public record MaterialListBlockEntityInfo(BlockPos pos, BlockState state, CompoundData data, ItemStack pickStack, boolean hasData)
{
	public Result compare(MaterialListBlockEntityInfo o)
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
                        return this.compareData(o.data());
                    }
                    else if (this.hasData() != o.hasData())
                    {
	                    return Result.MISMATCH_DATA;
                    }
					else
                    {
	                    return Result.MATCHED_NO_DATA;
                    }
				}

				return Result.WRONG_TYPE;
			}

			return Result.WRONG_STATE;
		}

		return Result.WRONG_POS;
	}

	public Result compareData(CompoundData o)
	{
		// TODO -- Compare Inv
		if (this.data().size() != o.size() ||
			this.data().sizeInBytes() != o.sizeInBytes())
		{
			return Result.WRONG_DATA;
		}

		// Potentially exact match anyway without a deeper check
		return Result.MATCHED;
	}

	public enum Result
	{
		WRONG_POS,
		WRONG_STATE,
		WRONG_TYPE,
		WRONG_DATA,
		MISMATCH_DATA,
		MATCHED_NO_DATA,
		MATCHED
	}
}

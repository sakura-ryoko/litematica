package fi.dy.masa.litematica.render.schematic.cache;

import java.util.Arrays;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.jspecify.annotations.Nullable;

/** Private copy of the block states of a chunk column and its 8 neighbors. */
public final class SectionSnapshot
{
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	public final int chunkX;
	public final int chunkZ;
	public final int minSectionY;
	// [(dx+1)*3 + (dz+1)][section index]; null means all air
	private final LevelChunkSection[][] sections;

	private SectionSnapshot(int chunkX, int chunkZ, int minSectionY, LevelChunkSection[][] sections)
	{
		this.chunkX = chunkX;
		this.chunkZ = chunkZ;
		this.minSectionY = minSectionY;
		this.sections = sections;
	}

	/** Returns null if any of the chunks has a custom lookup that can't be copied. */
	public static @Nullable SectionSnapshot capture(Level world, int chunkX, int chunkZ)
	{
		LevelChunkSection[][] sections = new LevelChunkSection[9][];

		for (int i = 0; i < 9; ++i)
		{
			LevelChunk chunk = world.getChunk(chunkX + i / 3 - 1, chunkZ + i % 3 - 1);

			if (chunk != null && chunk.getClass() != LevelChunk.class &&
			    chunk.getClass() != fi.dy.masa.litematica.world.ChunkSchematic.class &&
			    chunk.getClass() != net.minecraft.world.level.chunk.EmptyLevelChunk.class)
			{
				return null;
			}

			LevelChunkSection[] source = chunk != null ? chunk.getSections() : new LevelChunkSection[0];
			LevelChunkSection[] copy = new LevelChunkSection[world.getSectionsCount()];

			for (int y = 0; y < Math.min(copy.length, source.length); ++y)
			{
				if (!source[y].hasOnlyAir())
				{
					copy[y] = source[y].copy();
				}
			}

			sections[i] = copy;
		}

		return new SectionSnapshot(chunkX, chunkZ, world.getMinSectionY(), sections);
	}

	public int sectionCount()
	{
		return this.sections[0].length;
	}

	public @Nullable LevelChunkSection section(int column, int index)
	{
		return index >= 0 && index < this.sections[column].length ? this.sections[column][index] : null;
	}

	/** -1 when the position is outside the copied columns. */
	public int column(int x, int z)
	{
		int dx = (x >> 4) - this.chunkX + 1;
		int dz = (z >> 4) - this.chunkZ + 1;

		return dx < 0 || dx > 2 || dz < 0 || dz > 2 ? -1 : dx * 3 + dz;
	}

	public BlockState get(int column, BlockPos pos)
	{
		LevelChunkSection section = this.section(column, (pos.getY() >> 4) - this.minSectionY);

		return section != null ? section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15) : AIR;
	}

	public static boolean sameStates(@Nullable LevelChunkSection a, @Nullable LevelChunkSection b)
	{
		if (a == null || b == null)
		{
			return a == b;
		}

		PalettedContainer<BlockState> first = a.getStates();
		PalettedContainer<BlockState> second = b.getStates();

		if (first.data.palette().getSize() != second.data.palette().getSize() ||
		    !Arrays.equals(first.data.storage().getRaw(), second.data.storage().getRaw()))
		{
			return false;
		}

		for (int i = 0, size = first.data.palette().getSize(); i < size; ++i)
		{
			if (first.data.palette().valueFor(i) != second.data.palette().valueFor(i))
			{
				return false;
			}
		}

		return true;
	}
}

package fi.dy.masa.litematica.render.schematic.cache;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.jspecify.annotations.NonNull;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

import fi.dy.masa.litematica.world.ChunkSchematic;

public class ChunkCacheSchematic implements BlockAndTintGetter, LightChunkGetter
{
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    public final Level world;
    private final ClientLevel worldClient;
    private final int chunkStartX;
    private final int chunkStartZ;
    private final LevelChunk[][] chunkArray;
    private boolean empty;

    public ChunkCacheSchematic(@Nonnull Level worldIn, @Nonnull ClientLevel clientWorld, @Nonnull BlockPos pos, int expand)
    {
        this.world = worldIn;
        this.worldClient = clientWorld;
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        this.chunkStartX = (pos.getX() - expand) >> 4;
        this.chunkStartZ = (pos.getZ() - expand) >> 4;
        int chunkEndX = (pos.getX() + expand + 15) >> 4;
        int chunkEndZ = (pos.getZ() + expand + 15) >> 4;
        this.chunkArray = new LevelChunk[chunkEndX - this.chunkStartX + 1][chunkEndZ - this.chunkStartZ + 1];
        this.empty = true;

        for (int cx = this.chunkStartX; cx <= chunkEndX; ++cx)
        {
            for (int cz = this.chunkStartZ; cz <= chunkEndZ; ++cz)
            {
                LevelChunk chunk = worldIn.getChunk(cx, cz);
                this.chunkArray[cx - this.chunkStartX][cz - this.chunkStartZ] = chunk;

                if (cx == chunkX && cz == chunkZ &&
                    chunk.isYSpaceEmpty(worldIn.getMinY(), worldIn.getMaxY() - 1) == false)
                {
                    this.empty = false;
                }
            }
        }
    }

    @Override
    public @Nonnull BlockGetter getLevel()
    {
        return this.world;
    }

    @Override
    public LightChunk getChunkForLighting(int chunkX, int chunkZ)
    {
        //return null; // TODO 1.17 this shouldn't be needed since the lighting provider does nothing
        return this.worldClient.getChunk(chunkX, chunkZ);
    }

    public boolean isEmpty()
    {
        return this.empty;
    }

    private @Nullable SectionSnapshot snapshot;

    // Serve block states from a private copy, so a build reads exactly what it recorded
    public void setSnapshot(SectionSnapshot snapshot)
    {
        this.snapshot = snapshot;
    }

    // True when a chunk's blocks can be read straight from its sections. Unknown chunk
    // subclasses may override the lookup, so they take the normal path.
    public boolean canReadSections(int chunkX, int chunkZ)
    {
        LevelChunk chunk = this.getCachedChunk(chunkX, chunkZ);

        return chunk == null || chunk.getClass() == ChunkSchematic.class || chunk.getClass() == LevelChunk.class;
    }

    // Null means every position in the section reads as air. Check canReadSections() first.
    public @Nullable LevelChunkSection getNonEmptySection(int chunkX, int blockY, int chunkZ)
    {
        if (this.snapshot != null)
        {
            int column = this.snapshot.column(chunkX << 4, chunkZ << 4);

            if (column >= 0)
            {
                return this.snapshot.section(column, (blockY >> 4) - this.snapshot.minSectionY);
            }
        }

        LevelChunk chunk = this.getCachedChunk(chunkX, chunkZ);

        if (chunk == null)
        {
            return null;
        }

        LevelChunkSection[] sections = chunk.getSections();
        int index = chunk.getSectionIndex(blockY);

        return index < 0 || index >= sections.length || sections[index].hasOnlyAir() ? null : sections[index];
    }

    private @Nullable LevelChunk getCachedChunk(int chunkX, int chunkZ)
    {
        int cx = chunkX - this.chunkStartX;
        int cz = chunkZ - this.chunkStartZ;

        if (cx < 0 || cx >= this.chunkArray.length || cz < 0 || cz >= this.chunkArray[cx].length)
        {
            return null;
        }

        return this.chunkArray[cx][cz];
    }

    @Override
    public @Nonnull BlockState getBlockState(BlockPos pos)
    {
        if (this.snapshot != null)
        {
            int column = this.snapshot.column(pos.getX(), pos.getZ());

            if (column >= 0)
            {
                return this.snapshot.get(column, pos);
            }
        }

        int cx = (pos.getX() >> 4) - this.chunkStartX;
        int cz = (pos.getZ() >> 4) - this.chunkStartZ;

        if (cx >= 0 && cx < this.chunkArray.length &&
            cz >= 0 && cz < this.chunkArray[cx].length)
        {
            ChunkAccess chunk = this.chunkArray[cx][cz];

            if (chunk != null)
            {
                return chunk.getBlockState(pos);
            }
        }

        return AIR;
    }

    @Override
    @Nullable
    public BlockEntity getBlockEntity(@NonNull BlockPos pos)
    {
        return this.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
    }

    @Nullable
    public BlockEntity getBlockEntity(BlockPos pos, LevelChunk.EntityCreationType type)
    {
        int i = (pos.getX() >> 4) - this.chunkStartX;
        int j = (pos.getZ() >> 4) - this.chunkStartZ;

        return this.chunkArray[i][j].getBlockEntity(pos, type);
    }

    public void addBlockEntity(BlockPos pos, final BlockEntity te)
    {
        int i = (pos.getX() >> 4) - this.chunkStartX;
        int j = (pos.getZ() >> 4) - this.chunkStartZ;

        this.chunkArray[i][j].addAndRegisterBlockEntity(te);
    }

    @Override
    public @Nonnull FluidState getFluidState(@Nonnull BlockPos pos)
    {
        // TODO change when fluids become separate
        return this.getBlockState(pos).getFluidState();
    }

    @Override
    public @Nonnull LevelLightEngine getLightEngine()
    {
        return this.world.getLightEngine();
    }

    @Override
    public @NonNull CardinalLighting cardinalLighting()
    {
        return this.worldClient.cardinalLighting();
    }

    @Override
    public int getBlockTint(final @NonNull BlockPos pos, final @NonNull ColorResolver colorResolver)
    {
        return this.worldClient.getBlockTint(pos, colorResolver);
    }

    @Override
    public int getHeight()
    {
        return this.world.getHeight();
    }

    @Override
    public int getMinY()
    {
        return this.world.getMinY();
    }
}

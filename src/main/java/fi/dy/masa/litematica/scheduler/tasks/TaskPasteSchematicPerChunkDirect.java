package fi.dy.masa.litematica.scheduler.tasks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import com.google.common.collect.ArrayListMultimap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.position.LayerRange;
import fi.dy.masa.litematica.render.infohud.InfoHud;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.util.SchematicPlacingUtils;

public class TaskPasteSchematicPerChunkDirect extends TaskPasteSchematicPerChunkBase
{
    private final ArrayListMultimap<ChunkPos, SchematicPlacement> placementsPerChunk = ArrayListMultimap.create();

    private BlockPos lastSortPosition;

    public TaskPasteSchematicPerChunkDirect(Collection<SchematicPlacement> placements, LayerRange range, boolean changedBlocksOnly)
    {
        super(placements, range, changedBlocksOnly);
    }

    @Override
    public boolean canExecute()
    {
        return super.canExecute() &&
               this.mc.hasSingleplayerServer() &&
               this.world != null && this.world.isClientSide() == false;
    }

    @Override
    protected void onChunkAddedForHandling(ChunkPos pos, SchematicPlacement placement)
    {
        this.lastSortPosition = null;
        super.onChunkAddedForHandling(pos, placement);

        this.placementsPerChunk.put(pos, placement);
    }

    @Override
    public boolean execute(ProfilerFiller profiler)
    {
        // Nothing to do
        if (this.ignoreBlocks && this.ignoreEntities)
        {
            return true;
        }

        MinecraftServer server = this.mc.getSingleplayerServer();
        if (server == null) return true;
        try (var section = profiler.zone("per_chunk_paste"))
        {
            final long vanillaTickTime = server.getTickTimesNanos()[server.getTickCount() % 100];
            final long timeStart = Util.getNanos();

            if (vanillaTickTime < 60000000L)
            {
                if (this.mc.player != null && !this.mc.player.blockPosition().equals(this.lastSortPosition))
                {
                    this.sortChunkList();
                }

                Set<ChunkPos> completed = new HashSet<>();
                try
                {
                    for (ChunkPos pos : this.pendingChunks)
                    {
                        if (vanillaTickTime + (Util.getNanos() - timeStart) >= 60000000L) break;
                        try (var chunk = profiler.zone("process_chunk"))
                        {
                            if (this.canProcessChunk(pos) && this.processChunk(pos)) completed.add(pos);
                        }
                    }
                }
                finally
                {
                    if (!completed.isEmpty()) this.pendingChunks.removeIf(completed::contains);
                }
            }

            this.finished = this.pendingChunks.isEmpty();
            if (!this.finished) this.updateInfoHudLines();
            return this.finished;
        }
    }

    @Override
    protected void updateInfoHudLines()
    {
        this.updateInfoHudLinesSortedChunks(this.pendingChunks);
    }

    @Override
    protected void onChunkListSorted()
    {
        super.onChunkListSorted();
        this.lastSortPosition = this.mc.player == null ? null : this.mc.player.blockPosition().immutable();
    }

    @Override
    protected boolean processChunk(ChunkPos pos)
    {
        // TODO ignoreBlocks and ignoreEntities

        // New list to avoid CME
        ArrayList<SchematicPlacement> placements = new ArrayList<>(this.placementsPerChunk.get(pos));

        for (SchematicPlacement placement : placements)
        {
            if (SchematicPlacingUtils.placeToWorldWithinChunk(this.world, pos, placement, this.replace, this.layerBehavior, false))
            {
                this.placementsPerChunk.remove(pos, placement);
            }
        }

        return this.placementsPerChunk.containsKey(pos) == false;
    }

    @Override
    protected void onStop()
    {
        if (this.finished)
        {
            InfoUtils.showGuiOrActionBarMessage(MessageType.SUCCESS, "litematica.message.schematic_pasted");
        }
        else
        {
            InfoUtils.showGuiOrActionBarMessage(MessageType.ERROR, "litematica.message.error.schematic_paste_failed");
        }

        InfoHud.getInstance().removeInfoHudRenderer(this, false);

        super.onStop();
    }
}

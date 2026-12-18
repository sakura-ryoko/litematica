package fi.dy.masa.litematica.render.schematic.tasks;

import jdk.jfr.Experimental;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.malilib.interfaces.AbstractThreadTaskBase;

@Experimental
@Deprecated
public abstract class AbstractRenderSchematicTask extends AbstractThreadTaskBase
{
    private final int chunkX;
    private final int chunkZ;
    private final ChunkPos chunkPos;
    private final Long chunkLong;
    private final boolean requiresRenderThread;

    protected AbstractRenderSchematicTask(int chunkX, int chunkZ, boolean requiresRenderThread)
    {
        super();
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.chunkPos = new ChunkPos(chunkX, chunkZ);
        this.chunkLong = this.chunkPos.pack();
        this.requiresRenderThread = requiresRenderThread;
    }

    protected AbstractRenderSchematicTask(ChunkPos chunkPos, boolean requiresRenderThread)
    {
        super();
        this.chunkX = chunkPos.x();
        this.chunkZ = chunkPos.z();
        this.chunkPos = chunkPos;
        this.chunkLong = chunkPos.pack();
        this.requiresRenderThread = requiresRenderThread;
    }

    protected AbstractRenderSchematicTask(Long longPos, boolean requiresRenderThread)
    {
        super();
        this.chunkX = ChunkPos.getX(longPos);
        this.chunkZ = ChunkPos.getZ(longPos);
        this.chunkPos = new ChunkPos(this.chunkX, chunkZ);
        this.chunkLong = longPos;
        this.requiresRenderThread = requiresRenderThread;
    }

    protected int cx()
    {
        return this.chunkX;
    }

    protected int cz()
    {
        return this.chunkZ;
    }

    protected ChunkPos pos()
    {
        return this.chunkPos;
    }

    protected Long asLong()
    {
        return this.chunkLong;
    }

    public boolean requiresRenderThread()
    {
        return this.requiresRenderThread;
    }

    public boolean isRenderThread()
    {
        return RenderSystem.isOnRenderThread();
    }

    protected abstract Runnable buildTask();
}

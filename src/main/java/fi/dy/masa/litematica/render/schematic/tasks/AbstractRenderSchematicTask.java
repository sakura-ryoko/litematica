package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.function.Supplier;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.malilib.interfaces.AbstractThreadTaskBase;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public abstract class AbstractRenderSchematicTask extends AbstractThreadTaskBase
{
    private final Supplier<WorldSchematic> worldSupplier;
    private final int chunkX;
    private final int chunkZ;
    private final ChunkPos chunkPos;
    private final Long chunkLong;
    private final boolean requiresRenderThread;

    protected AbstractRenderSchematicTask(Supplier<WorldSchematic> worldSupplier, int chunkX, int chunkZ, boolean requiresRenderThread)
    {
        super();
        this.worldSupplier = worldSupplier;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.chunkPos = new ChunkPos(chunkX, chunkZ);
        this.chunkLong = this.chunkPos.pack();
        this.requiresRenderThread = requiresRenderThread;
    }

    protected AbstractRenderSchematicTask(Supplier<WorldSchematic> worldSupplier, ChunkPos chunkPos, boolean requiresRenderThread)
    {
        super();
        this.worldSupplier = worldSupplier;
        this.chunkX = chunkPos.x();
        this.chunkZ = chunkPos.z();
        this.chunkPos = chunkPos;
        this.chunkLong = chunkPos.pack();
        this.requiresRenderThread = requiresRenderThread;
    }

    protected AbstractRenderSchematicTask(Supplier<WorldSchematic> worldSupplier, Long longPos, boolean requiresRenderThread)
    {
        super();
        this.worldSupplier = worldSupplier;
        this.chunkX = ChunkPos.getX(longPos);
        this.chunkZ = ChunkPos.getZ(longPos);
        this.chunkPos = new ChunkPos(this.chunkX, chunkZ);
        this.chunkLong = longPos;
        this.requiresRenderThread = requiresRenderThread;
    }

    protected Supplier<WorldSchematic> worldSupplier()
    {
        return this.worldSupplier;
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

    protected BlockPos origin()
    {
        if (this.worldSupplier().get() == null)
        {
            throw new IllegalArgumentException("World is null");
        }

        return new BlockPos(this.cx() << 4, this.worldSupplier().get().getMinY(), this.cz() << 4);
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

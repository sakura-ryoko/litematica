package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.function.Supplier;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import fi.dy.masa.malilib.interfaces.AbstractThreadTaskBase;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRendererSettings;
import fi.dy.masa.litematica.render.schematic.layers.SchematicChunkLayers;
import fi.dy.masa.litematica.render.schematic.overlay.SchematicOverlayRendererSettings;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public abstract class AbstractSchematicRenderTask extends AbstractThreadTaskBase
{
    private final Supplier<WorldSchematic> worldSupplier;
    private final int chunkX;
    private final int chunkZ;
    private final ChunkPos chunkPos;
    private final Long chunkLong;
    private final boolean requiresRenderThread;
    private final SchematicChunkRendererSettings layerSettings;
    private final SchematicOverlayRendererSettings overlaySettings;
    protected AbstractSchematicRenderTask(Supplier<WorldSchematic> worldSupplier, int chunkX, int chunkZ, boolean requiresRenderThread)
    {
        super();
        this.worldSupplier = worldSupplier;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.chunkPos = new ChunkPos(chunkX, chunkZ);
        this.chunkLong = this.chunkPos.pack();
        this.requiresRenderThread = requiresRenderThread;
        this.layerSettings = new SchematicChunkRendererSettings();
        this.overlaySettings = new SchematicOverlayRendererSettings();
    }

    protected AbstractSchematicRenderTask(Supplier<WorldSchematic> worldSupplier, ChunkPos chunkPos, boolean requiresRenderThread)
    {
        super();
        this.worldSupplier = worldSupplier;
        this.chunkX = chunkPos.x();
        this.chunkZ = chunkPos.z();
        this.chunkPos = chunkPos;
        this.chunkLong = chunkPos.pack();
        this.requiresRenderThread = requiresRenderThread;
        this.layerSettings = new SchematicChunkRendererSettings();
        this.overlaySettings = new SchematicOverlayRendererSettings();
    }

    protected AbstractSchematicRenderTask(Supplier<WorldSchematic> worldSupplier, Long longPos, boolean requiresRenderThread)
    {
        super();
        this.worldSupplier = worldSupplier;
        this.chunkX = ChunkPos.getX(longPos);
        this.chunkZ = ChunkPos.getZ(longPos);
        this.chunkPos = new ChunkPos(this.chunkX, chunkZ);
        this.chunkLong = longPos;
        this.requiresRenderThread = requiresRenderThread;
        this.layerSettings = new SchematicChunkRendererSettings();
        this.overlaySettings = new SchematicOverlayRendererSettings();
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

    protected void initSettings()
    {
        this.layerSettings.initSettings();
        this.overlaySettings.initSettings();
    }

    protected SchematicChunkRendererSettings layerSettings()
    {
        return this.layerSettings;
    }

    protected SchematicOverlayRendererSettings overlaySettings()
    {
        return this.overlaySettings;
    }

    protected boolean shouldResort(SchematicChunkLayers layer)
    {
        return layer.isLayer() ? this.layerSettings().resorting() : this.overlaySettings().resorting();
    }

    protected abstract Runnable buildTask();
}

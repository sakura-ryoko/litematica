package fi.dy.masa.litematica.render.schematic.tasks;

import java.util.function.Supplier;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;

import fi.dy.masa.malilib.util.position.Vec3d;
import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;
import fi.dy.masa.litematica.render.schematic.cache.SchematicRendererBufferPack;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderData;
import fi.dy.masa.litematica.render.schematic.entry.SchematicRendererEntry;
import fi.dy.masa.litematica.render.schematic.layers.SchematicChunkLayers;
import fi.dy.masa.litematica.render.schematic.upload.SchematicChunkGpuUploader;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class SchematicVanillaRenderTaskUpload extends SchematicVanillaRenderTask
{
    private final Runnable task;
    private final SchematicRendererEntry entry;
    private final SchematicRendererBufferPack pack;
    private final SchematicChunkGpuUploader uploader;
    private final Vec3d cameraPos;

    public SchematicVanillaRenderTaskUpload(Supplier<WorldSchematic> worldSupplier,
                                            SchematicRendererEntry entry,
                                            SchematicChunkGpuUploader uploader,
                                            Vec3d cameraPos)
    {
        super(worldSupplier, entry.cp());
        this.task = this.buildTask();
        this.entry = entry;
        this.pack = SchematicRendererBufferPack.create();
        this.uploader = uploader;
        this.cameraPos = cameraPos;
    }

    @Override
    public void run()
    {
        this.task.run();
    }

    @Override
    protected Runnable buildTask()
    {
        return () ->
        {
            if (this.entry.isInvalid()) { return; }
            if (this.isRenderThread() &&
                this.entry.compiled() && !this.entry.isInvalid() && this.entry.hasData() &&
                (this.entry.needsUpload() || this.entry.needsImmediateUpload() || this.entry.resorting()))
            {
                SchematicChunkRenderData data = this.entry.chunkRenderData();

                this.initSettings();

                for (SchematicChunkLayers layer : SchematicChunkLayers.VALUES)
                {
                    if (data.isLayerUsed(layer))
                    {
                        boolean shouldResort = this.shouldResort(layer);

                        if (this.entry.resorting() && shouldResort)
                        {
                            MeshDataSchematic.SortState sortState = data.sortState(layer);
                            ByteBufferBuilder alloc = this.pack.getAllocator(layer);

                            if (sortState != null)
                            {
                                ByteBufferBuilder.Result result = sortState.buildSortedIndexBuffer(alloc, this.entry.vertexSorter(this.cameraPos));

                                if (result != null)
                                {
                                    this.uploader.uploadEachResortingResultOnly(data, layer, result);
                                    this.entry.markResorted();
                                }
                            }
                        }
                        else if (this.entry.needsUpload() || this.entry.needsImmediateUpload())
                        {
                            boolean resorted = this.uploader.uploadEach(data, layer, shouldResort);
                            this.entry.markUploaded();

                            if (resorted)
                            {
                                this.entry.markResorted();
                            }
                        }
                    }

                    // TODO - Store Entry in cache?
                }
            }
        };
    }
}

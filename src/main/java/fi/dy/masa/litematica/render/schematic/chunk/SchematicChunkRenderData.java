package fi.dy.masa.litematica.render.schematic.chunk;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.annotation.Nullable;
import com.google.common.collect.ImmutableList;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.world.level.block.entity.BlockEntity;

import fi.dy.masa.litematica.render.schematic.buffers.MeshDataSchematic;
import fi.dy.masa.litematica.render.schematic.layers.SchematicChunkLayers;

@Experimental
@Deprecated
public class SchematicChunkRenderData implements AutoCloseable
{
    public static final SchematicChunkRenderData EMPTY = new SchematicChunkRenderData().lock();

    private final MeshDataSchematic[] meshes;
    private final MeshData.SortState[] sortStates;
    private List<BlockEntity> blockEntities;
    private List<BlockEntity> noCullBlockEntities;

    private int started = 0;
    private int used = 0;
    private int sorted = 0;
    private int empty = 0;
    private final AtomicInteger uploaded = new AtomicInteger(0);

    private volatile long pos;
    private volatile long timeBuilt;
    private volatile boolean locked;

    private SchematicChunkRenderData()
    {
        final int count = SchematicChunkLayers.size();
        this.meshes = new MeshDataSchematic[count];
        this.sortStates = new MeshData.SortState[count];
        this.blockEntities = new ArrayList<>();
        this.noCullBlockEntities = new ArrayList<>();
        this.timeBuilt = 0L;
        this.pos = 0L;
        this.locked = false;
    }

    private SchematicChunkRenderData atPos(long pos)
    {
        this.pos = pos;
        return this;
    }

    public static SchematicChunkRenderData create(long pos)
    {
        SchematicChunkRenderData data = new SchematicChunkRenderData();

        for (SchematicChunkLayers entry : SchematicChunkLayers.VALUES)
        {
            data.empty |= entry.bitmask();
        }

        return data.atPos(pos);
    }

    // Meshing (Worker Thread) section
    private void ensureSafe()
    {
        if (this.locked)
        {
            throw new IllegalStateException("SchematicChunkRenderData is locked for writing");
        }
    }

    public SchematicChunkRenderData lock()
    {
        if (!this.locked)
        {
            this.blockEntities = this.blockEntities.isEmpty() ? List.of() : ImmutableList.copyOf(this.blockEntities);
            this.noCullBlockEntities = this.noCullBlockEntities.isEmpty() ? List.of() : ImmutableList.copyOf(this.noCullBlockEntities);
            this.locked = true;
        }

        return this;
    }

    public void setTimeBuilt(long now)
    {
        this.timeBuilt = now;
    }

    public void storeMeshData(SchematicChunkLayers layer, @Nullable MeshDataSchematic mesh, @Nullable MeshDataSchematic.SortState sortState)
    {
        this.ensureSafe();
        int index = layer.index();
        this.meshes[index] = mesh;
        this.sortStates[index] = sortState;

        if (mesh != null)
        {
            this.used |= layer.bitmask();
            this.empty &= ~(layer.bitmask());
        }
        if (sortState != null)
        {
            this.sorted |= layer.bitmask();
        }
    }

    public void addBlockEntity(BlockEntity te)
    {
        this.ensureSafe();
        this.blockEntities.add(te);
    }

    public void addNoCullBlockEntity(BlockEntity te)
    {
        this.ensureSafe();
        this.noCullBlockEntities.add(te);
    }

    // Thread Safe calls
    public boolean isEmpty()
    {
        return this.used == 0;
    }

    public void setLayerStarted(SchematicChunkLayers layer)
    {
        this.started |= layer.bitmask();
    }

    public boolean isLayerStarted(SchematicChunkLayers layer)
    {
        return (this.started & layer.bitmask()) != 0;
    }

    public boolean isLayerEmpty(SchematicChunkLayers layer)
    {
        return (this.empty & layer.bitmask()) != 0;
    }

    public boolean isLayerUsed(SchematicChunkLayers layer)
    {
        return (this.used & layer.bitmask()) != 0;
    }

    public boolean isLayerSorted(SchematicChunkLayers layer)
    {
        return (this.sorted & layer.bitmask()) != 0;
    }

    @Nullable
    public MeshDataSchematic mesh(SchematicChunkLayers layer)
    {
        return this.meshes[layer.index()];
    }

    @Nullable
    public MeshData.SortState sortState(SchematicChunkLayers layer)
    {
        return this.sortStates[layer.index()];
    }

    public ImmutableList<BlockEntity> blockEntities()
    {
        return ImmutableList.copyOf(this.blockEntities);
    }

    public ImmutableList<BlockEntity> noCullBlockEntities()
    {
        return ImmutableList.copyOf(this.noCullBlockEntities);
    }

    public long pos()
    {
        return this.pos;
    }

    public long timeBuilt()
    {
        return this.timeBuilt;
    }

    // Render Thread Only (Upload tracking)
    public void setUploaded(SchematicChunkLayers layer)
    {
        this.uploaded.getAndUpdate(v -> v | layer.bitmask());
    }

    public boolean isUploaded(SchematicChunkLayers layer)
    {
        return (this.uploaded.get() & layer.bitmask()) != 0;
    }

    public void destroy()
    {
        int result = this.used;

        while (result != 0)
        {
            int i = Integer.numberOfTrailingZeros(result);
            MeshDataSchematic mesh = this.meshes[i];

            if (mesh != null)
            {
                mesh.close();
                this.meshes[i] = null;
            }

            result &= (result - 1);
        }

        Arrays.fill(this.sortStates, null);
        this.blockEntities.clear();
        this.noCullBlockEntities.clear();
        this.timeBuilt = 0L;
        this.pos = 0L;
        this.started = 0;
        this.used = 0;
        this.uploaded.set(0);
    }

    @Override
    public void close() throws Exception
    {
        this.destroy();
    }
}

package fi.dy.masa.litematica.render.schematic.entry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.google.common.annotations.VisibleForTesting;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

import fi.dy.masa.malilib.util.position.Vec3d;
import fi.dy.masa.litematica.render.schematic.cache.ChunkCacheSchematic;
import fi.dy.masa.litematica.render.schematic.chunk.SchematicChunkRenderData;
import fi.dy.masa.litematica.world.WorldSchematic;

@Experimental
@Deprecated
public class SchematicRendererEntry implements AutoCloseable
{
    private int state;
    private final BlockPos origin;
    private final ChunkPos cp;
    private AABB boundingBox;
    private SchematicChunkRenderData chunkRenderData;

    private ChunkCacheSchematic schematicWorldView;
    private ChunkCacheSchematic clientWorldView;

    private boolean invalid;

    private SchematicRendererEntry(ChunkPos cp)
    {
        this.state = 0;
        this.addState(SchematicRenderState.EMPTY);
        this.origin = cp.getWorldPosition().immutable();
        this.cp = cp;
        this.boundingBox = null;
        this.chunkRenderData = SchematicChunkRenderData.EMPTY;
        this.schematicWorldView = null;
        this.clientWorldView = null;
    }

    public static SchematicRendererEntry create(final ChunkPos cp)
    {
        return new SchematicRendererEntry(cp);
    }

    public void addState(final SchematicRenderState state)
    {
        this.state |= state.bitmask();
    }

    public boolean hasState(final SchematicRenderState state)
    {
        return (this.state & state.bitmask()) != 0;
    }

    public void removeState(final SchematicRenderState state)
    {
        this.state &= ~(state.bitmask());
    }

    public boolean hasData()
    {
        return !this.chunkRenderData.isEmpty();
    }

    public boolean isInvalid()
    {
        return this.invalid;
    }

    public void rebuildWorldView(WorldSchematic world) throws RuntimeException
    {
        ClientLevel level = Minecraft.getInstance().level;

        if (level == null || world == null)
        {
            throw new RuntimeException("World Schematic and/or Client World is missing");
        }

        this.schematicWorldView = new ChunkCacheSchematic(world, level, this.origin(), 2);
        this.clientWorldView = new ChunkCacheSchematic(level, level, this.origin(), 2);
    }

    public boolean needsWorldView()
    {
        return this.schematicWorldView == null;
    }

    public BlockPos origin()
    {
        return this.origin;
    }

    public ChunkPos cp()
    {
        return this.cp;
    }

    public AABB bb()
    {
        if (this.boundingBox == null)
        {
            int x = this.origin.getX();
            int y = this.origin.getY();
            int z = this.origin.getZ();
            this.boundingBox = new AABB(x, y, z, x + 16, y + this.schematicWorldView.getHeight(), z + 16);
        }

        return this.boundingBox;
    }

    public ChunkCacheSchematic schematicWorldView()
    {
        return this.schematicWorldView;
    }

    public ChunkCacheSchematic clientWorldView()
    {
        return this.clientWorldView;
    }

    public SchematicChunkRenderData chunkRenderData()
    {
        return this.chunkRenderData;
    }

    public void setChunkRenderData(SchematicChunkRenderData data)
    {
        this.chunkRenderData = data;
    }

    public VertexSorting vertexSorter(Vec3d pos)
    {
        return VertexSorting.byDistance((float) (pos.x - (double) this.origin.getX()), (float) (pos.y - (double) this.origin.getY()), (float) (pos.z - (double) this.origin.getZ()));
    }

    public void setNeedsRebuild(boolean immediate)
    {
        if (!this.hasState(SchematicRenderState.REBUILD))
        {
            this.addState(SchematicRenderState.REBUILD);
        }

        if (immediate)
        {
            if (!this.hasState(SchematicRenderState.REBUILD_NOW))
            {
                this.addState(SchematicRenderState.REBUILD_NOW);
            }
        }
    }

    public boolean needsRebuild()
    {
        return this.hasState(SchematicRenderState.REBUILD);
    }

    public boolean needsImmediateRebuild()
    {
        return this.hasState(SchematicRenderState.REBUILD_NOW);
    }

    public void setNeedsUpload(boolean immediate)
    {
        if (!this.hasState(SchematicRenderState.UPLOAD))
        {
            this.addState(SchematicRenderState.UPLOAD);
        }

        if (immediate)
        {
            if (!this.hasState(SchematicRenderState.UPLOAD_NOW))
            {
                this.addState(SchematicRenderState.UPLOAD_NOW);
            }
        }
    }

    public boolean compiled()
    {
        return this.hasState(SchematicRenderState.COMPILED);
    }

    public boolean uploaded()
    {
        return this.hasState(SchematicRenderState.UPLOADED);
    }

    public boolean resorting()
    {
        return this.hasState(SchematicRenderState.RESORTING);
    }

    public boolean needsUpload()
    {
        return this.hasState(SchematicRenderState.UPLOAD);
    }

    public boolean needsImmediateUpload()
    {
        return this.hasState(SchematicRenderState.UPLOAD_NOW);
    }

    // For the situation where there are no intersecting blocks to render
    public void markEmpty()
    {
        if (this.hasState(SchematicRenderState.COMPILING))
        {
            this.removeState(SchematicRenderState.COMPILING);
        }

        if (this.hasState(SchematicRenderState.REBUILD_NOW))
        {
            this.removeState(SchematicRenderState.REBUILD_NOW);
        }

        if (this.hasState(SchematicRenderState.REBUILD))
        {
            this.removeState(SchematicRenderState.REBUILD);
        }

        if (!this.hasState(SchematicRenderState.EMPTY))
        {
            this.addState(SchematicRenderState.EMPTY);
        }
    }

    public void markCompiling()
    {
        if (this.hasState(SchematicRenderState.EMPTY))
        {
            this.removeState(SchematicRenderState.EMPTY);
        }

        if (!this.hasState(SchematicRenderState.COMPILING))
        {
            this.addState(SchematicRenderState.COMPILING);
        }
    }

    public void markCompiled()
    {
        if (this.hasState(SchematicRenderState.COMPILING))
        {
            this.removeState(SchematicRenderState.COMPILING);
        }

        if (this.hasState(SchematicRenderState.REBUILD_NOW))
        {
            this.removeState(SchematicRenderState.REBUILD_NOW);
        }

        if (this.hasState(SchematicRenderState.REBUILD))
        {
            this.removeState(SchematicRenderState.REBUILD);
        }

        if (!this.hasState(SchematicRenderState.COMPILED))
        {
            this.addState(SchematicRenderState.COMPILED);
        }
    }

    public void markUploaded()
    {
        if (this.hasState(SchematicRenderState.UPLOAD_NOW))
        {
            this.removeState(SchematicRenderState.UPLOAD_NOW);
        }

        if (this.hasState(SchematicRenderState.UPLOAD))
        {
            this.removeState(SchematicRenderState.UPLOAD);
        }

        if (!this.hasState(SchematicRenderState.UPLOADED))
        {
            this.addState(SchematicRenderState.UPLOADED);
        }
    }

    public void markResorted()
    {
        if (!this.hasState(SchematicRenderState.RESORTING))
        {
            this.addState(SchematicRenderState.RESORTING);
        }
    }

    public void markInvalid()
    {
        this.invalid = true;
        this.state = 0;
        this.addState(SchematicRenderState.EMPTY);
        this.schematicWorldView = null;
        this.clientWorldView = null;
    }

    public void destroy()
    {
        this.chunkRenderData.destroy();
        this.markInvalid();
    }

    public List<String> decodeState()
    {
        List<String> list = new ArrayList<>();

        for (SchematicRenderState entry : SchematicRenderState.VALUES)
        {
            if (this.hasState(entry))
            {
                list.add(entry.name().toUpperCase(Locale.ROOT));
            }
        }

        return list;
    }

    @VisibleForTesting
    public String getDebugString()
    {
        return String.format("[%d, %d, %d]: d: %s, s: [%s]",
                             this.origin().getX(), this.origin().getY(), this.origin().getZ(),
                             this.hasData() ? "Y" : "N",
                             this.decodeState().toString());
    }

    @Override
    public void close()
    {
        this.destroy();
    }
}

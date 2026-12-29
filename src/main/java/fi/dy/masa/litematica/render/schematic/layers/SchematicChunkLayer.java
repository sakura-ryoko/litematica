package fi.dy.masa.litematica.render.schematic.layers;

import javax.annotation.Nullable;
import jdk.jfr.Experimental;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.render.schematic.chunk.ChunkRenderLayers;
import fi.dy.masa.litematica.render.schematic.overlay.OverlayRenderType;

/**
 * This record just creates a simple "Either-or" situation; and a wrapper to get the same data.
 */
@Experimental
@Deprecated
public record SchematicChunkLayer(@Nullable ChunkSectionLayer layer, @Nullable OverlayRenderType type)
{
    public String name()
    {
        if (this.layer == null && this.type != null)
        {
            return this.type.name();
        }
        else if (this.layer != null && this.type == null)
        {
            return this.layer.label();
        }

        throw new IllegalStateException("Layer or Type must be set");
    }

    public RenderPipeline pipeline(boolean translucent, boolean offset, boolean renderThrough)
    {
        if (this.layer == null && this.type != null)
        {
            if (renderThrough)
            {
                return this.type.renderThrough();
            }

            return this.type.pipeline();
        }
        else if (this.layer != null && this.type == null)
        {
            return ChunkRenderLayers.getPipeline(this.layer, translucent, offset);
        }

        throw new IllegalStateException("Layer or Type must be set");
    }

    public RenderPipeline offsetPipeline()
    {
        if (this.layer == null && this.type != null)
        {
            return this.type.pipeline();
        }
        else if (this.layer != null && this.type == null)
        {
            return ChunkRenderLayers.getPipeline(this.layer, false, true);
        }

        throw new IllegalStateException("Layer or Type must be set");
    }

    public PrimitiveTopology topology()
    {
        if (this.layer == null && this.type != null)
        {
            return this.type.topology();
        }
        else if (this.layer != null && this.type == null)
        {
            return PrimitiveTopology.QUADS;
        }

        throw new IllegalStateException("Layer or Type must be set");
    }

    public VertexFormat vertexFormat()
    {
        if (this.layer == null && this.type != null)
        {
            return this.type.vertexFormat();
        }
        else if (this.layer != null && this.type == null)
        {
            return DefaultVertexFormat.BLOCK;
        }

        throw new IllegalStateException("Layer or Type must be set");
    }

    public boolean translucent()
    {
        if (this.layer == null && this.type != null)
        {
            return this.type.translucent();
        }
        else if (this.layer != null && this.type == null)
        {
            return this.layer.translucent();
        }

        throw new IllegalStateException("Layer or Type must be set");
    }

    public int expectedBufferSize()
    {
        if (this.layer == null && this.type != null)
        {
            return this.type.expectedBufferSize();
        }
        else if (this.layer != null && this.type == null)
        {
            return this.layer.bufferSize();
        }

        throw new IllegalStateException("Layer or Type must be set");
    }
}

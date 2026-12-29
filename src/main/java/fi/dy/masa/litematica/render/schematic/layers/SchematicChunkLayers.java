package fi.dy.masa.litematica.render.schematic.layers;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import com.google.common.collect.ImmutableList;
import jdk.jfr.Experimental;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.render.schematic.overlay.OverlayRenderType;

/**
 * This class binds each Layer with an Index and Bitmask to be able to utilize index/bitwise operations for performance.
 */
@Experimental
@Deprecated
public class SchematicChunkLayers
{
    private static final List<SchematicChunkLayers> REGISTERED = new ArrayList<>();
    private static SchematicChunkLayers[] INDEXED = new SchematicChunkLayers[0];
    private static boolean LOCKED = false;

    public static final SchematicChunkLayers SOLID  = create("solid", new SchematicChunkLayer(ChunkSectionLayer.SOLID, null));
    public static final SchematicChunkLayers CUTOUT = create("cutout", new SchematicChunkLayer(ChunkSectionLayer.CUTOUT, null));
    public static final SchematicChunkLayers TRANSLUCENT = create("translucent", new SchematicChunkLayer(ChunkSectionLayer.TRANSLUCENT, null));
    public static final SchematicChunkLayers OVERLAY_QUADS = create("overlay_quads", new SchematicChunkLayer(null, OverlayRenderType.QUAD));
    public static final SchematicChunkLayers OVERLAY_OUTLINES  = create("overlay_outlines", new SchematicChunkLayer(null, OverlayRenderType.FAKE_OUTLINE));
    public static final ImmutableList<SchematicChunkLayers> LAYERS = ImmutableList.of(SOLID, CUTOUT, TRANSLUCENT);
    public static final ImmutableList<SchematicChunkLayers> OVERLAYS = ImmutableList.of(OVERLAY_QUADS, OVERLAY_OUTLINES);
    public static final ImmutableList<SchematicChunkLayers> VALUES = ImmutableList.of(SOLID, CUTOUT, TRANSLUCENT, OVERLAY_QUADS, OVERLAY_OUTLINES);

    private final String name;
    private final SchematicChunkLayer layer;
    private final int index;
    private final int bitmask;

    // Object
    private SchematicChunkLayers(String name, SchematicChunkLayer layer, int index)
    {
        this.name = name;
        this.layer = layer;
        this.index = index;
        this.bitmask = 1 << index;
    }

    public String name()
    {
        return this.name;
    }

    public SchematicChunkLayer layer()
    {
        return this.layer;
    }

    public int index()
    {
        return this.index;
    }

    public int bitmask()
    {
        return this.bitmask;
    }

    public boolean isLayer()
    {
        return this.layer.layer() != null && this.layer.type() == null;
    }

    public boolean isOverlay()
    {
        return this.layer.layer() == null && this.layer.type() != null;
    }

    public boolean translucent()
    {
        return this.layer.translucent();
    }

    // Static
    private static synchronized SchematicChunkLayers create(String name, SchematicChunkLayer layer)
    {
        if (LOCKED)
        {
            throw new IllegalStateException("Already Locked");
        }

        int i = REGISTERED.size();

        if (i >= 32)
        {
            throw new IllegalStateException("Index too large for an Integer");
        }

        SchematicChunkLayers newLayer = new SchematicChunkLayers(name, layer, i);
        REGISTERED.add(newLayer);

        return newLayer;
    }

    // TODO - Perform at Game Init
    public static synchronized void lock()
    {
        INDEXED = REGISTERED.toArray(INDEXED);
        LOCKED = true;
    }

    public static SchematicChunkLayers indexOf(int index)
    {
        return INDEXED[index];
    }

    public static SchematicChunkLayers ofVanilla(ChunkSectionLayer layer)
    {
        for (SchematicChunkLayers entry : LAYERS)
        {
            if (entry.layer().layer() != null && Objects.equals(entry.layer().layer(), layer))
            {
                return entry;
            }
        }

        return null;
    }

    public static SchematicChunkLayers ofOverlay(OverlayRenderType type)
    {
        for (SchematicChunkLayers entry : OVERLAYS)
        {
            if (entry.layer().type() != null && Objects.equals(entry.layer().type(), type))
            {
                return entry;
            }
        }

        return null;
    }

    public static int size()
    {
        return INDEXED.length;
    }
}

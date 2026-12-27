package fi.dy.masa.litematica.render.schematic.chunk;

import java.util.HashMap;
import jdk.jfr.Experimental;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.render.schematic.ISchematicRendererState;

@Experimental
@Deprecated
public class SchematicChunkRendererState implements ISchematicRendererState<SchematicChunkRendererState.Type, ChunkSectionLayer>
{
    private final HashMap<ChunkSectionLayer, Type> types;
    private boolean renderBlocks;
    private boolean renderFluids;
    private boolean renderTileEntities;
    private boolean renderAsTranslucent;
    private boolean renderTranslucentInnerSides;
    private boolean renderThrough;
    private boolean enableResorting;
    private boolean renderCollidingBlocks;
    protected SchematicChunkRendererState()
    {
        this.types = new HashMap<>();
    }

    @Override
    public void initSettings()
    {
        this.renderBlocks = Configs.Visuals.ENABLE_SCHEMATIC_BLOCKS.getBooleanValue();
        this.renderFluids = Configs.Visuals.ENABLE_SCHEMATIC_FLUIDS.getBooleanValue();
        this.renderTileEntities = Configs.Visuals.RENDER_SCHEMATIC_TILE_ENTITIES.getBooleanValue();
        this.renderAsTranslucent = Configs.Visuals.RENDER_BLOCKS_AS_TRANSLUCENT.getBooleanValue();
        this.renderTranslucentInnerSides = Configs.Visuals.RENDER_TRANSLUCENT_INNER_SIDES.getBooleanValue();
        this.renderThrough = false;
        this.enableResorting = Configs.Visuals.RENDER_ENABLE_TRANSLUCENT_RESORTING.getBooleanValue();
        this.renderCollidingBlocks = Configs.Visuals.RENDER_COLLIDING_SCHEMATIC_BLOCKS.getBooleanValue();
        this.buildTypes();
    }

    @Override
    public void buildTypes()
    {
        this.types.clear();

        for (ChunkSectionLayer layer : ChunkSectionLayer.values())
        {
            this.types.put(layer, new Type(layer, true, layer.translucent()));
        }
    }

    @Override
    public Type getType(ChunkSectionLayer layer)
    {
        return this.types.get(layer);
    }

    @Override
    public boolean renderThrough()
    {
        return this.renderThrough;
    }

    @Override
    public boolean offset()
    {
        return this.renderCollidingBlocks;
    }

    @Override
    public boolean resorting()
    {
        return this.enableResorting;
    }

    protected boolean blocks()
    {
        return this.renderBlocks;
    }

    protected boolean fluids()
    {
        return this.renderFluids;
    }

    protected boolean tileEntities()
    {
        return this.renderTileEntities;
    }

    protected boolean asTranslucent()
    {
        return this.renderAsTranslucent;
    }

    protected boolean translucentInnerSides()
    {
        return this.renderTranslucentInnerSides;
    }

    public record Type(ChunkSectionLayer layer, boolean enabled, boolean translucent)
    {}
}

package fi.dy.masa.litematica.render.schematic.overlay;

import java.util.HashMap;
import javax.annotation.Nullable;
import jdk.jfr.Experimental;

import net.minecraft.world.level.block.state.BlockState;

import fi.dy.masa.malilib.util.data.Color4f;
import fi.dy.masa.malilib.util.game.BlockUtils;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.config.Hotkeys;
import fi.dy.masa.litematica.render.schematic.ISchematicRendererState;
import fi.dy.masa.litematica.util.IgnoreBlockRegistry;
import fi.dy.masa.litematica.util.OverlayType;

@Experimental
@Deprecated
public class SchematicOverlayRendererState implements ISchematicRendererState<SchematicOverlayRendererState.Type, OverlayType>
{
    private final HashMap<OverlayType, Type> types;
    private final IgnoreBlockRegistry ignoreBlockRegistry;
    private Type currentType;
    private boolean ignoreClientWorldFluids;
    private boolean ignoreCropAge;
    private boolean enableDiffBlocks;
    private boolean enableOverlaySides;
    private boolean enableOverlayOutlines;
    private boolean enableOverlayResorting;
    private boolean reducedInnerSides;
    private boolean modelOverlaySides;
    private boolean modelOverlayOutlines;
    private boolean renderThrough;
    private float outlinesWidth;

    protected SchematicOverlayRendererState()
    {
        this.ignoreBlockRegistry = new IgnoreBlockRegistry();
        this.types = new HashMap<>();
        this.initSettings();
    }

    @Override
    public void initSettings()
    {
        this.currentType = null;
        this.ignoreClientWorldFluids = Configs.Visuals.IGNORE_EXISTING_FLUIDS.getBooleanValue();
        this.ignoreCropAge = Configs.Visuals.IGNORE_CROP_AGE.getBooleanValue();
        this.enableDiffBlocks = Configs.Generic.ENABLE_DIFFERENT_BLOCKS.getBooleanValue();
        this.enableOverlaySides = Configs.Visuals.SCHEMATIC_OVERLAY_ENABLE_SIDES.getBooleanValue();
        this.enableOverlayOutlines = Configs.Visuals.SCHEMATIC_OVERLAY_ENABLE_OUTLINES.getBooleanValue();
        this.enableOverlayResorting = false;
        this.reducedInnerSides = Configs.Visuals.OVERLAY_REDUCED_INNER_SIDES.getBooleanValue();
        this.modelOverlaySides = Configs.Visuals.SCHEMATIC_OVERLAY_MODEL_SIDES.getBooleanValue();
        this.modelOverlayOutlines = Configs.Visuals.SCHEMATIC_OVERLAY_MODEL_OUTLINE.getBooleanValue();
        this.renderThrough = Configs.Visuals.SCHEMATIC_OVERLAY_RENDER_THROUGH.getBooleanValue() || Hotkeys.RENDER_OVERLAY_THROUGH_BLOCKS.getKeybind().isKeybindHeld();
        this.outlinesWidth = (this.renderThrough() ? Configs.Visuals.SCHEMATIC_OVERLAY_OUTLINE_WIDTH_THROUGH.getFloatValue() : Configs.Visuals.SCHEMATIC_OVERLAY_OUTLINE_WIDTH.getFloatValue());
        this.buildTypes();
    }

    @Override
    public void buildTypes()
    {
        this.types.clear();
        this.types.put(OverlayType.NONE, new Type(OverlayType.NONE, true, Color4f.ZERO));
        this.types.put(OverlayType.MISSING, new Type(OverlayType.MISSING, Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_MISSING.getBooleanValue(), Configs.Colors.SCHEMATIC_OVERLAY_COLOR_MISSING.getColor()));
        this.types.put(OverlayType.EXTRA, new Type(OverlayType.EXTRA, Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_EXTRA.getBooleanValue(), Configs.Colors.SCHEMATIC_OVERLAY_COLOR_EXTRA.getColor()));
        this.types.put(OverlayType.WRONG_STATE, new Type(OverlayType.WRONG_STATE, Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_WRONG_BLOCK.getBooleanValue(), Configs.Colors.SCHEMATIC_OVERLAY_COLOR_WRONG_BLOCK.getColor()));
        this.types.put(OverlayType.WRONG_BLOCK, new Type(OverlayType.WRONG_BLOCK, Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_WRONG_STATE.getBooleanValue(), Configs.Colors.SCHEMATIC_OVERLAY_COLOR_WRONG_STATE.getColor()));
        this.types.put(OverlayType.DIFF_BLOCK, new Type(OverlayType.DIFF_BLOCK, Configs.Visuals.SCHEMATIC_OVERLAY_TYPE_DIFF_BLOCK.getBooleanValue(), Configs.Colors.SCHEMATIC_OVERLAY_COLOR_DIFF_BLOCK.getColor()));
    }

    @Override
    public Type getType(OverlayType type)
    {
        return this.types.get(type);
    }

    protected Type setType(Type type)
    {
        this.currentType = type;
        return this.currentType;
    }

    @Nullable
    protected Type currentType()
    {
        return this.currentType;
    }

    protected Color4f currentColor()
    {
        if (this.currentType == null)
        {
            return this.types.get(OverlayType.NONE).color();
        }

        return this.currentType.color;
    }

    @Override
    public boolean renderThrough()
    {
        return this.renderThrough;
    }

    @Override
    public boolean offset()
    {
        return false;
    }

    @Override
    public boolean resorting()
    {
        return this.enableOverlayResorting;
    }

    protected IgnoreBlockRegistry ignoreBlocks()
    {
        return this.ignoreBlockRegistry;
    }

    protected boolean ignoreFluids()
    {
        return this.ignoreClientWorldFluids;
    }

    protected boolean ignoreCropAge()
    {
        return this.ignoreCropAge;
    }

    protected boolean diffBlocks()
    {
        return this.enableDiffBlocks;
    }

    protected boolean sides()
    {
        return this.enableOverlaySides;
    }

    protected boolean outlines()
    {
        return this.enableOverlayOutlines;
    }

    protected boolean reducedInnerSides()
    {
        return this.reducedInnerSides;
    }

    protected boolean modelOverlaySides()
    {
        return this.modelOverlaySides;
    }

    protected boolean modelOverlayOutlines()
    {
        return this.modelOverlayOutlines;
    }

    protected float outlinesWidth()
    {
        return this.outlinesWidth;
    }

    protected Type getAndSetTypeFor(BlockState stateSchematic, BlockState stateClient)
    {
        return this.setType(this.getTypeFor(stateSchematic, stateClient));
    }

    protected Type getTypeFor(BlockState stateSchematic, BlockState stateClient)
    {
        if (stateSchematic == stateClient)
        {
            return this.getType(OverlayType.NONE);
        }
        else
        {
            boolean clientHasAir = stateClient.isAir();
            boolean schematicHasAir = stateSchematic.isAir();

            // TODO --> Maybe someday Mojang will add something to replace isLiquid(), and isSolid()
            if (schematicHasAir)
            {
                if (clientHasAir)
                {
                    return this.getType(OverlayType.NONE);
                }
                else if (this.ignoreFluids() && !stateClient.getFluidState().isEmpty())
                {
                    return this.getType(OverlayType.NONE);
                }
                else if (this.ignoreBlocks().hasBlock(stateClient.getBlock()))
                {
                    return this.getType(OverlayType.NONE);
                }
                else
                {
                    return this.getType(OverlayType.EXTRA);
                }
            }
            else
            {
                if (clientHasAir || (this.ignoreFluids() && !stateClient.getFluidState().isEmpty()))
                {
                    return this.getType(OverlayType.MISSING);
                }
                // Wrong block
                else if (stateSchematic.getBlock() != stateClient.getBlock())
                {
                    if (this.diffBlocks() &&
                        BlockUtils.isInSameGroup(stateSchematic, stateClient))
                    {
                        if (BlockUtils.matchPropertiesOnly(stateSchematic, stateClient))
                        {
                            // Different block of a common BlockTags Group, and same state
                            return this.getType(OverlayType.DIFF_BLOCK);
                        }
                        else
                        {
                            return this.getType(OverlayType.WRONG_STATE);
                        }
                    }

                    return this.getType(OverlayType.WRONG_BLOCK);
                }
                // Same block, but states differ
                else if (this.ignoreCropAge() &&
                        fi.dy.masa.litematica.util.BlockUtils.areStatesEqualIgnoringAge(stateSchematic, stateClient))
                {
                    return this.getType(OverlayType.NONE);
                }
                // Wrong state
                else
                {
                    return this.getType(OverlayType.WRONG_STATE);
                }
            }
        }
    }

    public record Type(OverlayType type, boolean enabled, Color4f color) {}
}
